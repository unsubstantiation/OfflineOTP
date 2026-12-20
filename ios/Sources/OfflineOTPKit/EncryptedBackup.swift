import Foundation

/// Password-encrypted backups, byte-compatible with `EncryptedBackupCodec` and
/// `EncryptedBackupHeader` in `:jvm-adapters`.
///
/// The reader moved to shared Kotlin: `BackupDocumentOpen` (`:shared-domain`) routes,
/// frames and opens on every host, and `SharedBackupDocumentOpen` is the app's bridge to it.
/// This enum keeps the header vocabulary, the writer seam, and the error sentences.
///
/// Current writer layout (Argon2id v1.3 + AES-256-GCM):
/// `"OOTP" ‖ 0x01 ‖ 4-byte BE memoryKiB ‖ 4-byte BE iterations ‖ 1-byte parallelism ‖ 16-byte salt
///  ‖ 12-byte nonce ‖ ciphertext ‖ 16-byte tag`.
///
/// The legacy PBKDF2-HMAC-SHA1 layout (`4-byte BE iterations ‖ 12-byte salt ‖ 12-byte nonce ‖
/// ciphertext ‖ 16-byte tag`) is still readable, but only as the andOTP 0.6.3+ backup it is identical to:
/// the old OfflineOTP export that wrote it is retired, and selecting `offlineotp` refuses that header.
public enum EncryptedBackup {
    public static let magic: [UInt8] = [0x4F, 0x4F, 0x54, 0x50] // "OOTP"

    public static let iterationBytes = 4
    public static let saltBytes = 12
    public static let argon2SaltBytes = 16
    public static let argon2HeaderBytes = 4 + 1 + 4 + 4 + 1 + argon2SaltBytes // 30 bytes
    public static let nonceBytes = VaultCrypto.nonceBytes
    public static let tagBytes = VaultCrypto.tagBytes
    public static let minBytes = iterationBytes + saltBytes + nonceBytes + tagBytes

    public enum Kdf: Equatable {
        case argon2id
        case pbkdf2
    }

    public struct Header: Equatable {
        public let kdf: Kdf
        public let iterations: Int
        public let memoryKiB: Int
        public let parallelism: Int
        public let salt: [UInt8]
        public let encrypted: Data
        public init(kdf: Kdf, iterations: Int, memoryKiB: Int, parallelism: Int, salt: [UInt8], encrypted: Data) {
            self.kdf = kdf; self.iterations = iterations; self.memoryKiB = memoryKiB
            self.parallelism = parallelism; self.salt = salt; self.encrypted = encrypted
        }
    }

    /// Validates the framing of an untrusted blob before any key derivation happens.
    public static func parse(_ data: Data, protocolPolicy: VaultProtocolAdapter) throws -> Header {
        try protocolPolicy.backupHeader(data)
    }
    /// Encrypts with Argon2id (`64 MiB, t=3, p=4`), a fresh 16-byte salt, and a fresh 12-byte GCM nonce.
    public static func sealWithFreshParameters(crypto: VaultCrypto, password: String, plain: String) throws -> Data {
        try crypto.sealFreshBackup(password: password, document: plain)
    }

}

public enum EncryptedBackupError: Error, Equatable {
    case truncated
    case tooLarge
    case unsupportedVersion
    case unsupportedIterations
    case invalidPassword
    case invalidParameters
    case invalidUTF8
}
