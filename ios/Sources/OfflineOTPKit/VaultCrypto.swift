import Foundation

public struct VaultPasswordOpened {
    public let key: [UInt8]
    public let plaintext: Data
    public init(key: [UInt8], plaintext: Data) { self.key = key; self.plaintext = plaintext }
}

public protocol VaultCryptoProvider {
    func sealFreshBackup(password: String, document: String) throws -> Data
    func openContainer(_ bytes: Data, key: [UInt8]) throws -> Data
    func sealContainer(_ plaintext: Data, key: [UInt8], header: Data) throws -> Data
    func openContainerPassword(password: String, bytes: Data) throws -> Data

    func argon2id(password: String, salt: [UInt8], memoryKiB: Int, iterations: Int, parallelism: Int, tagLength: Int) throws -> [UInt8]
    func pbkdf2(password: String, salt: [UInt8], iterations: Int) throws -> [UInt8]
    func seal(_ plaintext: Data, key: [UInt8], nonce: [UInt8], authenticating aad: Data) throws -> Data
    func open(_ sealed: Data, key: [UInt8], authenticating aad: Data) throws -> Data
    func randomBytes(_ count: Int) throws -> [UInt8]
    func sha256(_ data: Data) throws -> [UInt8]
    func constantTimeEquals(_ left: [UInt8], _ right: [UInt8]) -> Bool
}

/// Vocabulary and explicit forwarding handle. No Swift cryptographic implementation.
public struct VaultCrypto {
    public static let derivedKeyBytes = 32
    public static let saltBytes = 16
    public static let nonceBytes = 12
    public static let tagBytes = 16

    /// Argon2id v1.3 production parameters (matching `Constants.ARGON2_*` in `:jvm-adapters`).
    public static let argon2MemoryKiB = 65536
    public static let argon2Iterations = 3
    public static let argon2Parallelism = 4
    public static let argon2SaltBytes = 16

    private let provider: VaultCryptoProvider
    public init(provider: VaultCryptoProvider) { self.provider = provider }
    public func sealFreshBackup(password: String, document: String) throws -> Data {
        try provider.sealFreshBackup(password: password, document: document)
    }
    public func openContainer(_ bytes: Data, key: [UInt8]) throws -> Data { try provider.openContainer(bytes, key: key) }
    public func sealContainer(_ plaintext: Data, key: [UInt8], header: Data) throws -> Data {
        try provider.sealContainer(plaintext, key: key, header: header)
    }
    public func openContainerPassword(password: String, bytes: Data) throws -> Data {
        try provider.openContainerPassword(password: password, bytes: bytes)
    }
    public func argon2id(password: String, salt: [UInt8], memoryKiB: Int = VaultCrypto.argon2MemoryKiB, iterations: Int = VaultCrypto.argon2Iterations, parallelism: Int = VaultCrypto.argon2Parallelism, tagLength: Int = VaultCrypto.derivedKeyBytes) throws -> [UInt8] { try provider.argon2id(password: password, salt: salt, memoryKiB: memoryKiB, iterations: iterations, parallelism: parallelism, tagLength: tagLength) }
    public func pbkdf2(password: String, salt: [UInt8], iterations: Int) throws -> [UInt8] { try provider.pbkdf2(password: password, salt: salt, iterations: iterations) }
    public func seal(_ plaintext: Data, key: [UInt8], nonce: [UInt8], authenticating aad: Data = Data()) throws -> Data { try provider.seal(plaintext, key: key, nonce: nonce, authenticating: aad) }
    public func open(_ sealed: Data, key: [UInt8], authenticating aad: Data = Data()) throws -> Data { try provider.open(sealed, key: key, authenticating: aad) }
    public func randomBytes(_ count: Int) throws -> [UInt8] { try provider.randomBytes(count) }
    public func sha256(_ data: Data) throws -> [UInt8] { try provider.sha256(data) }
    public func constantTimeEquals(_ left: [UInt8], _ right: [UInt8]) -> Bool { provider.constantTimeEquals(left, right) }
    public static func base64URLEncode(_ bytes: [UInt8]) -> String {
        Data(bytes).base64EncodedString()
            .replacingOccurrences(of: "+", with: "-")
            .replacingOccurrences(of: "/", with: "_")
    }
}

public enum VaultCryptoError: Error, Equatable {
    case invalidParameters
    case derivationFailed
    case invalidKey
    case invalidNonce
    case authenticationFailed
}
