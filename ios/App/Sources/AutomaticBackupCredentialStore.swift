import Foundation
import OfflineOTPKit
import OfflineOTPPresentation

/// Local record only: folder grants and backup password are encrypted together under the vault key.
struct AutomaticBackupConfiguration: Codable, CustomStringConvertible {
    let mode: String?
    let version: Int
    let folder: String
    let bookmark: Data?
    let password: String
    let minutes: Int
    let keep: Int
    init(folder: URL, password: String, minutes: Int, keep: Int, vaultCopy: Bool = false) throws {
        guard !vaultCopy || password.isEmpty else { throw VaultCryptoError.invalidParameters }
        version = vaultCopy ? 3 : 1
        mode = vaultCopy ? "vault-copy" : nil
        self.folder = folder.path; self.password = password; self.minutes = minutes; self.keep = keep
        bookmark = try SharedBackupLocation.bookmark(folder)
    }
    var vaultCopy: Bool { version == 3 && mode == "vault-copy" }
    var description: String { "AutomaticBackupConfiguration(redacted)" }
    func destination() throws -> URL {
        var encoded = try JSONEncoder().encode(self)
        defer { encoded.resetBytes(in: 0..<encoded.count) }
        guard let text = String(data: encoded, encoding: .utf8),
              AutomaticBackupConfigurationCodec().canonical(text: text) != nil,
              !folder.isEmpty else { throw VaultCryptoError.invalidParameters }
        return try SharedBackupLocation.destination(path: folder, bookmark: bookmark)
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
        var document = try JSONEncoder().encode(config)
        defer { document.resetBytes(in: 0..<document.count) }
        guard let text = String(data: document, encoding: .utf8) else { throw VaultCryptoError.invalidParameters }
        try withKey(key) { try engine.save(directory: directory.path, key: $0, document: text) }
    }
    func load(key: [UInt8]) throws -> AutomaticBackupConfiguration? {
        guard let text = try withKey(key, { try engine.load(directory: directory.path, key: $0) }) else { return nil }
        var document = Data(text.utf8)
        defer { document.resetBytes(in: 0..<document.count) }
        let config = try JSONDecoder().decode(AutomaticBackupConfiguration.self, from: document)
        _ = try config.destination()
        return config
    }
    func forget() throws { try engine.forget(directory: directory.path) }
}
