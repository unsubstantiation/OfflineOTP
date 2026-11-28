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
        let record = try AutomaticBackupCredentialCodec.seal(key: key, plaintext: Data(malformed.utf8))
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
