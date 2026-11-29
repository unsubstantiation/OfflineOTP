import XCTest
import OfflineOTPKit
import OfflineOTPPresentation
@testable import OfflineOTP

final class AutomaticBackupCredentialStoreTests: XCTestCase {
    func testRetiredOpenPgpConfigurationsFailSharedValidationWithoutMigration() {
        let old = #"{"version":2,"mode":"openpgp","folder":"/synthetic","password":"","minutes":15,"keep":3,"recipientKeys":["AQ=="]}"#
        XCTAssertNil(AutomaticBackupConfigurationCodec().canonical(text: old))
        XCTAssertNil(AutomaticBackupConfigurationCodec().canonical(text: String(old.dropLast()) + #","requiresSigning":true}"#))
    }

    func testSharedValidationRejectsDuplicateFieldsAndPersistentSigningMaterial() throws {
        let codec = AutomaticBackupConfigurationCodec()
        let good = #"{"version":1,"folder":"/synthetic","password":"secret","minutes":15,"keep":10}"#
        XCTAssertNotNil(codec.canonical(text: good))
        XCTAssertNil(codec.canonical(text: good.replacingOccurrences(of: "\"version\":1", with: "\"version\":1,\"version\":1")))
        XCTAssertNil(codec.canonical(text: String(good.dropLast()) + #","signingKey":"private"}"#))
        let root = FileManager.default.temporaryDirectory.appendingPathComponent(UUID().uuidString, isDirectory: true)
        try FileManager.default.createDirectory(at: root, withIntermediateDirectories: true)
        defer { try? FileManager.default.removeItem(at: root) }
        let key = [UInt8](repeating: 3, count: 32)
        let malformed = String(good.dropLast()) + #","requiresSigning":true}"#
        let record = try SharedAutomaticBackupCredentials.seal( key: key, plaintext: Data(malformed.utf8))
        try record.write(to: root.appendingPathComponent(AutomaticBackupCredentialStore.filename))
        let store = AutomaticBackupCredentialStore(directory: root)
        XCTAssertThrowsError(try store.load(key: key)); XCTAssertTrue(store.exists)
    }


    func testRecordIsEncryptedBoundToVaultKeyAndNotDeletedOnWrongKey() throws {
        let root = FileManager.default.temporaryDirectory.appendingPathComponent(UUID().uuidString, isDirectory: true)
        try FileManager.default.createDirectory(at: root, withIntermediateDirectories: true)
        defer { try? FileManager.default.removeItem(at: root) }
        let store = AutomaticBackupCredentialStore(directory: root)
        let key = [UInt8](repeating: 7, count: 32)
        let config = try AutomaticBackupConfiguration(folder: root, password: "backup-test-secret", minutes: 15, keep: 10)
        try store.save(config, key: key)
        let raw = try Data(contentsOf: root.appendingPathComponent(AutomaticBackupCredentialStore.filename))
        XCTAssertNil(raw.range(of: Data("backup-test-secret".utf8)))
        let loaded = try XCTUnwrap(AutomaticBackupCredentialStore(directory: root).load(key: key))
        XCTAssertEqual("backup-test-secret", loaded.password); XCTAssertEqual(15, loaded.minutes)
        XCTAssertEqual("AutomaticBackupConfiguration(redacted)", loaded.description)
        XCTAssertThrowsError(try store.load(key: [UInt8](repeating: 8, count: 32)))
        XCTAssertTrue(store.exists)
        try store.forget(); XCTAssertFalse(store.exists)
    }


}

/// Byte-only bridge used by codec integration tests. Production persistence calls the service.
enum SharedAutomaticBackupCredentials {
    private static func using(_ input: [[UInt8]], _ action: ([KotlinByteArray]) throws -> KotlinByteArray) throws -> Data {
        guard input.allSatisfy({ $0.count <= 65568 }) else { throw VaultCryptoError.invalidParameters }
        let arrays = input.map { value in
            let bytes = KotlinByteArray(size: Int32(value.count))
            for (index, byte) in value.enumerated() { bytes.set(index: Int32(index), value: Int8(bitPattern: byte)) }
            return bytes
        }
        defer { for bytes in arrays { for index in 0..<bytes.size { bytes.set(index: index, value: 0) } } }
        let output = try action(arrays)
        defer { for index in 0..<output.size { output.set(index: index, value: 0) } }
        return Data((0..<Int(output.size)).map { UInt8(bitPattern: output.get(index: Int32($0))) })
    }
    static func seal(key: [UInt8], plaintext: Data, nonce: [UInt8]? = nil) throws -> Data {
        try using([key, Array(plaintext), nonce ?? []]) { arrays in
            if nonce != nil { return try IosAutomaticBackupCredentials().seal(key: arrays[0], plaintext: arrays[1], nonce: arrays[2]) }
            return try IosAutomaticBackupCredentials().sealRandom(key: arrays[0], plaintext: arrays[1])
        }
    }
    static func open(key: [UInt8], encrypted: Data) throws -> Data {
        try using([key, Array(encrypted)]) { try IosAutomaticBackupCredentials().open(key: $0[0], encrypted: $0[1]) }
    }
}

final class BackupLocationBridgeTests: XCTestCase {
    func testLocalUrlAndInvalidBookmarkUseProductionKotlinBridge() throws {
        let url = FileManager.default.temporaryDirectory
        let resolved = try SharedBackupLocation.destination(path: url.path, bookmark: nil)
        XCTAssertTrue(resolved.isFileURL)
        XCTAssertEqual(url.standardizedFileURL.path, resolved.standardizedFileURL.path)
        XCTAssertThrowsError(try SharedBackupLocation.destination(path: url.path, bookmark: Data([1, 2, 3])))
        XCTAssertThrowsError(try SharedBackupLocation.destination(path: url.path, bookmark: Data()))
        XCTAssertThrowsError(try SharedBackupLocation.destination(path: "relative", bookmark: nil))
    }
}
