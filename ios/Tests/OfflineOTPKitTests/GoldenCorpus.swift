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

    /// Fixed parameters of the andOTP backup `otp_accounts.json.aes`.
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
    /// A vault backed by the golden `secrets.dat`.
    static func fixtureVault(secrets: Data) -> (PasswordVault, MemoryByteStore) {
        let store = MemoryByteStore(data: secrets)
        return (PasswordVault(documents: SharedEntryDocumentAdapter(), vaultFile: store, backupFile: MemoryByteStore(data: nil),
            protocolPolicy: SharedVaultProtocolAdapter(), persistence: SharedPersistenceAdapter()), store)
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
