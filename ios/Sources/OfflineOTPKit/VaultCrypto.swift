import Foundation

public struct VaultPasswordProvision {
    public let key: [UInt8]
    public let strings: [String: String]
    public let integers: [String: Int]
    public init(key: [UInt8], strings: [String: String], integers: [String: Int]) {
        self.key = key; self.strings = strings; self.integers = integers
    }
}

public struct VaultPasswordOpened {
    public let key: [UInt8]
    public let plaintext: Data
    public init(key: [UInt8], plaintext: Data) { self.key = key; self.plaintext = plaintext }
}

public protocol VaultCryptoProvider {
    func openPre063Backup(password: String, bytes: Data) throws -> Data
    func sealFreshBackup(password: String, document: String) throws -> Data
    func openBackupPassword(password: String, bytes: Data) throws -> Data
    func openPassword(password: String, bytes: Data, strings: [String: String], integers: [String: Int]) throws -> VaultPasswordOpened
    func openContainer(_ bytes: Data, key: [UInt8]) throws -> Data
    func sealContainer(_ plaintext: Data, key: [UInt8], header: Data) throws -> Data
    func headerFromSettings(strings: [String: String], integers: [String: Int]) throws -> Data
    func openContainerPassword(password: String, bytes: Data) throws -> Data
    func provisionCredentials(password: String) throws -> VaultPasswordProvision

    func argon2id(password: String, salt: [UInt8], memoryKiB: Int, iterations: Int, parallelism: Int, tagLength: Int) throws -> [UInt8]
    func argon2idCredentials(password: String, salt: [UInt8], memoryKiB: Int, iterations: Int, parallelism: Int) throws -> VaultCrypto.Credentials
    func pbkdf2(password: String, salt: [UInt8], iterations: Int) throws -> [UInt8]
    func credentials(password: String, salt: [UInt8], iterations: Int) throws -> VaultCrypto.Credentials
    func seal(_ plaintext: Data, key: [UInt8], nonce: [UInt8], authenticating aad: Data) throws -> Data
    func open(_ sealed: Data, key: [UInt8], authenticating aad: Data) throws -> Data
    func sealWithRandomNonce(_ plaintext: Data, key: [UInt8]) throws -> Data
    func randomBytes(_ count: Int) throws -> [UInt8]
    func sha256(_ data: Data) throws -> [UInt8]
    func hmacSha256(key: [UInt8], data: Data) throws -> [UInt8]
    func constantTimeEquals(_ left: [UInt8], _ right: [UInt8]) -> Bool
}

/// Transitional vocabulary and explicit forwarding handle. No Swift cryptographic implementation.
public struct VaultCrypto {
    public static let derivedKeyBytes = 32
    public static let vaultKeyBytes = 32
    public static let halfBytes = 16
    public static let saltBytes = 16
    public static let nonceBytes = 12
    public static let tagBytes = 16

    /// Argon2id v1.3 production parameters (matching `Constants.ARGON2_*` in `:core`).
    public static let kdfArgon2id = "argon2id"
    public static let kdfPbkdf2 = "pbkdf2"
    public static let argon2MemoryKiB = 65536
    public static let argon2Iterations = 3
    public static let argon2Parallelism = 4
    public static let argon2SaltBytes = 16
    public static let argon2AuthDerivedBytes = 64

    /// Legacy PBKDF2 constants retained for reading/restoring existing vaults and backups.
    public static let minAuthIterations = 30000
    public static let minBackupIterations = 140000
    public static let maxBackupIterations = 160000
    public static let maxIterations = 20_000_000

    public struct Credentials: Equatable, CustomStringConvertible, CustomDebugStringConvertible {
        public let key: [UInt8]
        public let verifier: [UInt8]
        public init(key: [UInt8], verifier: [UInt8]) { self.key = key; self.verifier = verifier }
        public var description: String { "VaultCredentials(redacted)" }
        public var debugDescription: String { description }
    }
    private let provider: VaultCryptoProvider
    public init(provider: VaultCryptoProvider) { self.provider = provider }
    public func sealFreshBackup(password: String, document: String) throws -> Data {
        try provider.sealFreshBackup(password: password, document: document)
    }
    public func openPre063Backup(password: String, bytes: Data) throws -> Data {
        try provider.openPre063Backup(password: password, bytes: bytes)
    }
    public func openBackupPassword(password: String, bytes: Data) throws -> Data {
        try provider.openBackupPassword(password: password, bytes: bytes)
    }
    public func openPassword(password: String, bytes: Data, strings: [String: String], integers: [String: Int]) throws -> VaultPasswordOpened {
        try provider.openPassword(password: password, bytes: bytes, strings: strings, integers: integers)
    }
    public func openContainer(_ bytes: Data, key: [UInt8]) throws -> Data { try provider.openContainer(bytes, key: key) }
    public func sealContainer(_ plaintext: Data, key: [UInt8], header: Data) throws -> Data {
        try provider.sealContainer(plaintext, key: key, header: header)
    }
    public func headerFromSettings(strings: [String: String], integers: [String: Int]) throws -> Data {
        try provider.headerFromSettings(strings: strings, integers: integers)
    }
    public func openContainerPassword(password: String, bytes: Data) throws -> Data {
        try provider.openContainerPassword(password: password, bytes: bytes)
    }
    public func provisionCredentials(password: String) throws -> VaultPasswordProvision {
        try provider.provisionCredentials(password: password)
    }
    public func argon2id(password: String, salt: [UInt8], memoryKiB: Int = VaultCrypto.argon2MemoryKiB, iterations: Int = VaultCrypto.argon2Iterations, parallelism: Int = VaultCrypto.argon2Parallelism, tagLength: Int = VaultCrypto.derivedKeyBytes) throws -> [UInt8] { try provider.argon2id(password: password, salt: salt, memoryKiB: memoryKiB, iterations: iterations, parallelism: parallelism, tagLength: tagLength) }
    public func argon2idCredentials(password: String, salt: [UInt8], memoryKiB: Int = VaultCrypto.argon2MemoryKiB, iterations: Int = VaultCrypto.argon2Iterations, parallelism: Int = VaultCrypto.argon2Parallelism) throws -> VaultCrypto.Credentials { try provider.argon2idCredentials(password: password, salt: salt, memoryKiB: memoryKiB, iterations: iterations, parallelism: parallelism) }
    public func pbkdf2(password: String, salt: [UInt8], iterations: Int) throws -> [UInt8] { try provider.pbkdf2(password: password, salt: salt, iterations: iterations) }
    public func credentials(password: String, salt: [UInt8], iterations: Int) throws -> VaultCrypto.Credentials { try provider.credentials(password: password, salt: salt, iterations: iterations) }
    public func seal(_ plaintext: Data, key: [UInt8], nonce: [UInt8], authenticating aad: Data = Data()) throws -> Data { try provider.seal(plaintext, key: key, nonce: nonce, authenticating: aad) }
    public func open(_ sealed: Data, key: [UInt8], authenticating aad: Data = Data()) throws -> Data { try provider.open(sealed, key: key, authenticating: aad) }
    public func randomBytes(_ count: Int) throws -> [UInt8] { try provider.randomBytes(count) }
    public func sha256(_ data: Data) throws -> [UInt8] { try provider.sha256(data) }
    public func hmacSha256(key: [UInt8], data: Data) throws -> [UInt8] { try provider.hmacSha256(key: key, data: data) }
    public func sealWithRandomNonce(_ plaintext: Data, key: [UInt8]) throws -> Data {
        try provider.sealWithRandomNonce(plaintext, key: key)
    }
    public func constantTimeEquals(_ left: [UInt8], _ right: [UInt8]) -> Bool { provider.constantTimeEquals(left, right) }
    public static func base64URLEncode(_ bytes: [UInt8]) -> String {
        Data(bytes).base64EncodedString()
            .replacingOccurrences(of: "+", with: "-")
            .replacingOccurrences(of: "/", with: "_")
    }

    public static func base64URLDecode(_ text: String) -> [UInt8]? {
        guard !text.isEmpty else { return [] }
        var normalized = text.replacingOccurrences(of: "-", with: "+")
            .replacingOccurrences(of: "_", with: "/")
        while normalized.count % 4 != 0 { normalized += "=" }
        guard let data = Data(base64Encoded: normalized) else { return nil }
        return [UInt8](data)
    }

}

public enum VaultCryptoError: Error, Equatable {
    case invalidParameters
    case derivationFailed
    case invalidKey
    case invalidNonce
    case authenticationFailed
}
