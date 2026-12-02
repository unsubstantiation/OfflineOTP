import Foundation

/// Required framing/policy capability. The app supplies the shared Kotlin adapter; no native default.
public protocol VaultProtocolAdapter {
    func vaultHeader(_ data: Data) throws -> Data
    func makeVaultHeader(kdf: String, salt: [UInt8], memoryKiB: Int, iterations: Int, parallelism: Int) throws -> Data
    func backupHeader(_ data: Data) throws -> EncryptedBackup.Header
    func makeBackupHeader(salt: [UInt8], memoryKiB: Int, iterations: Int, parallelism: Int) throws -> Data
    func route(_ data: Data, format: String, variant: String) throws -> String
}
