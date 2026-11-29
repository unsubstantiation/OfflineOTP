import Foundation
import OfflineOTPKit
import OfflineOTPPresentation

/// Explicit, stateless conversion boundary. No native crypto or fallback provider.
struct SharedVaultCrypto: VaultCryptoProvider {
    static func make() -> VaultCrypto { VaultCrypto(provider: SharedVaultCrypto()) }
    private let engine = IosVaultCrypto()
    private func i32(_ value: Int) throws -> Int32 {
        guard let result = Int32(exactly: value) else { throw VaultCryptoError.invalidParameters }; return result
    }
    private func clear(_ value: KotlinByteArray) { for index in 0..<value.size { value.set(index: index, value: 0) } }
    private func using<T>(_ arrays: [[UInt8]], _ block: ([KotlinByteArray]) throws -> T) throws -> T {
        guard arrays.allSatisfy({ $0.count <= 16 * 1024 * 1024 + 128 }) else { throw VaultCryptoError.invalidParameters }
        let buffers = arrays.map { input in
            let bytes = KotlinByteArray(size: Int32(input.count))
            for (index, value) in input.enumerated() { bytes.set(index: Int32(index), value: Int8(bitPattern: value)) }
            return bytes
        }
        defer { buffers.forEach(clear) }
        return try block(buffers)
    }
    private func take(_ bytes: KotlinByteArray) -> [UInt8] {
        defer { clear(bytes) }
        return (0..<Int(bytes.size)).map { UInt8(bitPattern: bytes.get(index: Int32($0))) }
    }
    private func credentials(_ value: VaultCredentials) -> VaultCrypto.Credentials {
        defer { value.destroy() }
        return VaultCrypto.Credentials(key: take(value.keyBytes()), verifier: take(value.verifierBytes()))
    }
    func argon2id(password: String, salt: [UInt8], memoryKiB: Int, iterations: Int, parallelism: Int, tagLength: Int) throws -> [UInt8] {
        do { return try using([salt]) { take(try engine.argon2id(password: password, salt: $0[0], memoryKiB: i32(memoryKiB), iterations: i32(iterations), parallelism: i32(parallelism), tagLength: i32(tagLength))) } }
        catch { throw VaultCryptoError.derivationFailed }
    }
    func argon2idCredentials(password: String, salt: [UInt8], memoryKiB: Int, iterations: Int, parallelism: Int) throws -> VaultCrypto.Credentials {
        do { return try using([salt]) { credentials(try engine.argon2idCredentials(password: password, salt: $0[0], memoryKiB: i32(memoryKiB), iterations: i32(iterations), parallelism: i32(parallelism))) } }
        catch { throw VaultCryptoError.derivationFailed }
    }
    func pbkdf2(password: String, salt: [UInt8], iterations: Int) throws -> [UInt8] {
        do { return try using([salt]) { take(try engine.pbkdf2(password: password, salt: $0[0], iterations: i32(iterations))) } }
        catch { throw VaultCryptoError.derivationFailed }
    }
    func credentials(password: String, salt: [UInt8], iterations: Int) throws -> VaultCrypto.Credentials {
        do { return try using([salt]) { credentials(try engine.credentials(password: password, salt: $0[0], iterations: i32(iterations))) } }
        catch { throw VaultCryptoError.derivationFailed }
    }
    func seal(_ plaintext: Data, key: [UInt8], nonce: [UInt8], authenticating aad: Data) throws -> Data {
        do { return try using([Array(plaintext), key, nonce, Array(aad)]) { Data(take(try engine.seal(plaintext: $0[0], key: $0[1], nonce: $0[2], aad: $0[3]))) } }
        catch { throw VaultCryptoError.authenticationFailed }
    }
    func open(_ sealed: Data, key: [UInt8], authenticating aad: Data) throws -> Data {
        do { return try using([Array(sealed), key, Array(aad)]) { Data(take(try engine.open(sealed: $0[0], key: $0[1], aad: $0[2]))) } }
        catch { throw VaultCryptoError.authenticationFailed }
    }
    func sealWithRandomNonce(_ plaintext: Data, key: [UInt8]) throws -> Data {
        do { return try using([Array(plaintext), key]) { Data(take(try engine.sealRandom(plaintext: $0[0], key: $0[1]))) } }
        catch { throw VaultCryptoError.authenticationFailed }
    }
    func randomBytes(_ count: Int) throws -> [UInt8] {
        do { return take(try engine.random(count: i32(count))) } catch { throw VaultCryptoError.derivationFailed }
    }
    func sha256(_ data: Data) throws -> [UInt8] {
        try using([Array(data)]) { take(try engine.sha256(input: $0[0])) }
    }
    func hmacSha256(key: [UInt8], data: Data) throws -> [UInt8] {
        try using([key, Array(data)]) { take(try engine.hmacSha256(key: $0[0], input: $0[1])) }
    }
    func constantTimeEquals(_ left: [UInt8], _ right: [UInt8]) -> Bool {
        (try? using([left, right]) { engine.constantTimeEquals(left: $0[0], right: $0[1]) }) ?? false
    }
}
