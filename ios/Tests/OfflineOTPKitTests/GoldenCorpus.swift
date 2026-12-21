#if canImport(OfflineOTP)
@testable import OfflineOTP
#endif
import Foundation
import XCTest
@testable import OfflineOTPKit

/// Access to the fixed-vector corpus that already pins the on-disk format for the JVM clients.
///
/// The Xcode test bundle contains a folder reference to `corpus/golden`; standalone SwiftPM tests
/// use the source tree. Both paths originate from the same fixtures without checked-in copies.
#if canImport(OfflineOTP)
private final class GoldenCorpusBundleAnchor: NSObject {}
#endif

enum GoldenCorpus {
    /// The throwaway password every fixture uses. Test data only; it protects nothing.
    static let password = "golden-interop-password"

    /// Fixed parameters of the legacy PBKDF2 vault fixture (`golden/secrets.dat` + `golden/vault.properties`).
    static let vaultSalt: [UInt8] = Array(0x00...0x0F)
    static let vaultIterations = 4096
    static let vaultVerifierBase64URL = "TJU9JVeBdEaFFFYX0KW4XA=="

    /// Fixed parameters of the Argon2id vault fixture (`golden/argon2id-secrets.dat` + `golden/argon2id-vault.properties`).
    static let argon2VaultSalt: [UInt8] = Array(0x00...0x0F)
    static let argon2VaultMemoryKiB = 65_536
    static let argon2VaultIterations = 3
    static let argon2VaultParallelism = 4
    static let argon2VaultVerifierBase64URL = "VSf8r3Yzwk4Ho1i1AQA6HstSMmmDSf7kFEcU-T0xw5k="

    /// Fixed parameters of legacy `otp_accounts.json.aes`.
    static let backupIterations = 140_000
    static let backupSalt: [UInt8] = Array(0x20...0x2B)
    static let backupNonce: [UInt8] = Array(0x30...0x3B)

    /// Fixed parameters of `argon2id-otp_accounts.json.aes`.
    static let argon2BackupSalt: [UInt8] = Array(0x40...0x4F)
    static let argon2BackupNonce: [UInt8] = Array(0x50...0x5B)

    #if !canImport(OfflineOTP)
    /// Standalone SwiftPM tests run outside the app sandbox and read the source checkout.
    static var repositoryRoot: URL {
        URL(fileURLWithPath: #filePath)
            .deletingLastPathComponent()
            .deletingLastPathComponent()
            .deletingLastPathComponent()
            .deletingLastPathComponent()
    }

    static var goldenDirectory: URL {
        repositoryRoot.appendingPathComponent("corpus/golden")
    }
    #endif

    #if canImport(OfflineOTP)
    private static func bundleDirectory(_ name: String) throws -> URL {
        guard let root = Bundle(for: GoldenCorpusBundleAnchor.self).resourceURL else {
            throw GoldenCorpusError.missingFixture("test bundle resources/\(name)")
        }
        return root.appendingPathComponent(name, isDirectory: true)
    }
    #endif

    static func golden(_ name: String) throws -> Data {
        #if canImport(OfflineOTP)
        let url = try bundleDirectory("golden").appendingPathComponent(name)
        #else
        let url = goldenDirectory.appendingPathComponent(name)
        #endif
        guard FileManager.default.fileExists(atPath: url.path) else {
            throw GoldenCorpusError.missingFixture(url.path)
        }
        return try Data(contentsOf: url)
    }

    static func goldenText(_ name: String) throws -> String {
        guard let text = String(data: try golden(name), encoding: .utf8) else {
            throw GoldenCorpusError.missingFixture(name)
        }
        return text
    }

    static func fixture(_ name: String) throws -> Data {
        #if canImport(OfflineOTP)
        let url = try bundleDirectory("Fixtures").appendingPathComponent(name)
        #else
        let url = URL(fileURLWithPath: #filePath)
            .deletingLastPathComponent()
            .appendingPathComponent("Fixtures")
            .appendingPathComponent(name)
        #endif
        return try Data(contentsOf: url)
    }

    #if canImport(OfflineOTP)
    /// A vault backed by the legacy PBKDF2 golden `secrets.dat`.
    static func fixtureVault(secrets: Data) -> (PasswordVault, MemoryByteStore) {
        let store = MemoryByteStore(data: secrets)
        let settings = MemorySettings(values: [
            VaultSettingsKeys.authMethod: .string("password"),
            VaultSettingsKeys.encryption: .string("password"),
            VaultSettingsKeys.authSalt: .string(VaultCrypto.base64URLEncode(vaultSalt)),
            VaultSettingsKeys.authIterations: .int(vaultIterations),
            VaultSettingsKeys.authCredentials: .string(vaultVerifierBase64URL),
        ])
        let backup = MemoryByteStore(data: nil)
        return (PasswordVault(crypto: SharedVaultCrypto.make(), documents: SharedEntryDocumentAdapter(), vaultFile: store, backupFile: backup, settings: settings, protocolPolicy: SharedVaultProtocolAdapter(), persistence: SharedPersistenceAdapter()), store)
    }

    /// A vault backed by the Argon2id golden `argon2id-secrets.dat`.
    static func argon2FixtureVault(secrets: Data) -> (PasswordVault, MemoryByteStore) {
        let store = MemoryByteStore(data: secrets)
        let settings = MemorySettings(values: [
            VaultSettingsKeys.authMethod: .string("password"),
            VaultSettingsKeys.encryption: .string("password"),
            VaultSettingsKeys.authKdf: .string(VaultCrypto.kdfArgon2id),
            VaultSettingsKeys.authSalt: .string(VaultCrypto.base64URLEncode(argon2VaultSalt)),
            VaultSettingsKeys.authMemoryKiB: .int(argon2VaultMemoryKiB),
            VaultSettingsKeys.authIterations: .int(argon2VaultIterations),
            VaultSettingsKeys.authParallelism: .int(argon2VaultParallelism),
            VaultSettingsKeys.authCredentials: .string(argon2VaultVerifierBase64URL),
        ])
        let backup = MemoryByteStore(data: nil)
        return (PasswordVault(crypto: SharedVaultCrypto.make(), documents: SharedEntryDocumentAdapter(), vaultFile: store, backupFile: backup, settings: settings, protocolPolicy: SharedVaultProtocolAdapter(), persistence: SharedPersistenceAdapter()), store)
    }
    #endif
}

enum GoldenCorpusError: Error {
    case missingFixture(String)
}

/// In-memory `AtomicByteStore`, standing in for `secrets.dat` and its `.bck` copy.
final class MemoryByteStore: AtomicByteStore {
    private(set) var data: Data?

    init(data: Data?) {
        self.data = data
    }

    func exists() -> Bool { data != nil }

    func read() throws -> Data {
        guard let data else { throw MemoryByteStoreError.missing }
        return data
    }

    func writeAtomic(_ data: Data) throws {
        self.data = data
    }

    func delete() {
        data = nil
    }
}

enum MemoryByteStoreError: Error {
    case missing
}

/// One settings value, so a test can build a fixture-backed settings store in one expression.
enum SettingsValue {
    case string(String)
    case int(Int)
}

/// In-memory `KeyValueSettings`, standing in for `vault.properties`.
final class MemorySettings: KeyValueSettings {
    private var strings: [String: String] = [:]
    private var integers: [String: Int] = [:]

    init(values: [String: SettingsValue] = [:]) {
        for (key, value) in values {
            switch value {
            case .string(let text): strings[key] = text
            case .int(let number): integers[key] = number
            }
        }
    }

    func publish(strings: [String: String], integers: [String: Int]) throws {
        self.strings.merge(strings) { _, new in new }
        self.integers.merge(integers) { _, new in new }
    }

    func string(_ key: String) -> String? { strings[key] }

    func setString(_ key: String, _ value: String) { strings[key] = value }

    func integer(_ key: String) -> Int? { integers[key] }

    func setInteger(_ key: String, _ value: Int) { integers[key] = value }
}
