import Foundation
import OfflineOTPKit
import OfflineOTPPresentation

/// Local record only: folder grants and backup password are encrypted together under the vault key.
struct AutomaticBackupConfiguration: CustomStringConvertible {
    private let record: AutomaticBackupConfigurationRecord
    var password: String { record.password }
    var minutes: Int { Int(record.minutes) }
    var keep: Int { Int(record.keep) }
    var vaultCopy: Bool { record.vaultCopy }
    var description: String { "AutomaticBackupConfiguration(redacted)" }
    var document: String { record.document() }
    init(folder: URL, password: String, minutes: Int, keep: Int, vaultCopy: Bool = false) throws {
        guard let minutes = Int32(exactly: minutes), let keep = Int32(exactly: keep),
              let value = AutomaticBackupConfigurationCodec().create(folder: folder.path, password: password,
                minutes: minutes, keep: keep, vaultCopy: vaultCopy,
                bookmarkBase64: try SharedBackupLocation.bookmark(folder)?.base64EncodedString()) else {
            throw VaultCryptoError.invalidParameters
        }
        record = value
    }
    init(document: String) throws {
        guard let value = AutomaticBackupConfigurationCodec().decode(text: document) else { throw VaultCryptoError.invalidParameters }
        record = value
    }
    func destination() throws -> URL {
        let bookmark = record.bookmarkBytes()
        defer { if let bookmark { for index in 0..<bookmark.size { bookmark.set(index: index, value: 0) } } }
        return try IosBackupLocation().destination(path: record.folder, bookmark: bookmark)
    }
}

struct AutomaticBackupCredentialStore {
    static let filename = "automatic-backup.credentials"
    let directory: URL
    private let engine = IosAutomaticBackupCredentials()
    var exists: Bool { (try? engine.exists(directory: directory.path)) ?? true }
    private func withKey<T>(_ key: [UInt8], _ action: (KotlinByteArray) throws -> T) throws -> T {
        guard [16, 24, 32].contains(key.count) else { throw VaultCryptoError.invalidKey }
        let bytes = KotlinByteArray(size: Int32(key.count))
        for (index, value) in key.enumerated() { bytes.set(index: Int32(index), value: Int8(bitPattern: value)) }
        defer { for index in 0..<bytes.size { bytes.set(index: index, value: 0) } }
        return try action(bytes)
    }
    func save(_ config: AutomaticBackupConfiguration, key: [UInt8]) throws {
        _ = try config.destination()
        try withKey(key) { try engine.save(directory: directory.path, key: $0, document: config.document) }
    }
    func load(key: [UInt8]) throws -> AutomaticBackupConfiguration? {
        guard let text = try withKey(key, { try engine.load(directory: directory.path, key: $0) }) else { return nil }
        let config = try AutomaticBackupConfiguration(document: text)
        _ = try config.destination()
        return config
    }
    func forget() throws { try engine.forget(directory: directory.path) }
}
