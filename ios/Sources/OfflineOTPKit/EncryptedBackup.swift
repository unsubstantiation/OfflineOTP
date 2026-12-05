import Foundation

/// Password-encrypted backups, byte-compatible with `EncryptedBackupCodec` and
/// `EncryptedBackupHeader` in `:core`.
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
    public static let formatVersionArgon2id: UInt8 = 1

    public static let iterationBytes = 4
    public static let saltBytes = 12
    public static let argon2SaltBytes = 16
    public static let argon2HeaderBytes = 4 + 1 + 4 + 4 + 1 + argon2SaltBytes // 30 bytes
    public static let nonceBytes = VaultCrypto.nonceBytes
    public static let tagBytes = VaultCrypto.tagBytes
    public static let minBytes = iterationBytes + saltBytes + nonceBytes + tagBytes
    public static let minArgon2Bytes = argon2HeaderBytes + nonceBytes + tagBytes
    /// Legacy PBKDF2 reading ceiling: a header asking for more work than this is refused first.
    public static let maxReadIterations = 1_000_000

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

    /// Decrypts an Argon2id or legacy PBKDF2 backup (or a LinSCP `LSCPVLT2` vault), or fails.
    public static func open(crypto: VaultCrypto, documents: EntryDocumentAdapter, password: String, data: Data, protocolPolicy: VaultProtocolAdapter,
                            interchange: InterchangeAdapter? = nil,
                            linScpOpen: ((String, Data) throws -> String)? = nil) throws -> String {
        let route = try protocolPolicy.route(data, format: "auto", variant: "")
        if route == "vault-copy" {
            var plaintext = try VaultContainer.open(crypto: crypto, password: password, data: data)
            defer { plaintext.resetBytes(in: 0..<plaintext.count) }
            guard let text = String(data: plaintext, encoding: .utf8) else { throw EncryptedBackupError.invalidUTF8 }
            return text
        }
        if route == "linscp" {
            guard let linScpOpen else { throw EncryptedBackupError.invalidParameters }
            return try linScpOpen(password, data)
        }
        var plain = try crypto.openBackupPassword(password: password, bytes: data)
        defer { plain.resetBytes(in: 0..<plain.count) }
        guard let text = String(data: plain, encoding: .utf8) else {
            throw EncryptedBackupError.invalidUTF8
        }
        return text
    }

    /// Explicit source selection; no authentication-failure fallback to another format/KDF.
    public static func openSelected(crypto: VaultCrypto, documents: EntryDocumentAdapter, password: String, data: Data, format: String, andOtpVariant: String = "encrypted",
                                    protocolPolicy: VaultProtocolAdapter,
                                    interchange: InterchangeAdapter? = nil,
                                    linScpOpen: ((String, Data) throws -> String)? = nil) throws -> String {
        let route = try protocolPolicy.route(data, format: format, variant: andOtpVariant)
        var plain: Data
        switch route {
        case "vault-copy":
            plain = try VaultContainer.open(crypto: crypto, password: password, data: data)
        case "linscp":
            guard let linScpOpen else { throw EncryptedBackupError.invalidParameters }
            plain = Data(try linScpOpen(password, data).utf8)
        case "portable", "andotp-pbkdf2":
            plain = Data(try open(crypto: crypto, documents: documents, password: password, data: data, protocolPolicy: protocolPolicy, interchange: interchange).utf8)
        case "plain": plain = data
        case "pre063":
            plain = try crypto.openPre063Backup(password: password, bytes: data)
        default: throw EncryptedBackupError.invalidParameters
        }
        defer { plain.resetBytes(in: 0..<plain.count) }
        guard var text = String(data: plain, encoding: .utf8) else { throw EncryptedBackupError.invalidUTF8 }
        if text.first == "\u{feff}" { text.removeFirst() }
        let entries = try documents.decode(text)
        guard Set(entries).count == entries.count else { throw EncryptedBackupError.invalidParameters }
        return text
    }

    /// Opens a backup and decodes its entries, so a restore cannot half-succeed.
    public static func openEntries(crypto: VaultCrypto, documents: EntryDocumentAdapter, password: String, data: Data, protocolPolicy: VaultProtocolAdapter) throws -> [Entry] {
        try documents.decode(try open(crypto: crypto, documents: documents, password: password, data: data, protocolPolicy: protocolPolicy))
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
