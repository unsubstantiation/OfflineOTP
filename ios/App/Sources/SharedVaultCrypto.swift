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
    func sealFreshBackup(password: String, document: String) throws -> Data {
        let result = engine.sealFreshBackup(password: password, document: document)
        defer { result.destroy() }
        if let output = result.bytes() { return Data(take(output)) }
        switch result.failure {
        case .password: throw EncryptedBackupError.invalidPassword
        case .size: throw EncryptedBackupError.tooLarge
        default: throw VaultCryptoError.derivationFailed
        }
    }
    func openPre063Backup(password: String, bytes: Data) throws -> Data {
        try using([Array(bytes)]) { buffers in
            let result = engine.openPre063Backup(password: password, bytes: buffers[0])
            defer { result.destroy() }
            if let output = result.bytes() { return Data(take(output)) }
            switch result.failure {
            case .password: throw EncryptedBackupError.invalidPassword
            case .tooLarge: throw EncryptedBackupError.tooLarge
            case .parameters: throw EncryptedBackupError.invalidParameters
            default: throw VaultCryptoError.authenticationFailed
            }
        }
    }
    func openBackupPassword(password: String, bytes: Data) throws -> Data {
        try using([Array(bytes)]) { buffers in
            let result = engine.openBackupPassword(password: password, bytes: buffers[0])
            defer { result.destroy() }
            if let output = result.bytes() { return Data(take(output)) }
            switch result.failure {
            case .password: throw EncryptedBackupError.invalidPassword
            case .tooLarge: throw EncryptedBackupError.tooLarge
            case .truncated: throw EncryptedBackupError.truncated
            case .version: throw EncryptedBackupError.unsupportedVersion
            case .iterations: throw EncryptedBackupError.unsupportedIterations
            case .parameters: throw EncryptedBackupError.invalidParameters
            default: throw VaultCryptoError.authenticationFailed
            }
        }
    }
    func openPassword(password: String, bytes: Data, strings: [String: String], integers: [String: Int]) throws -> VaultPasswordOpened {
        let numbers = integers.mapValues { KotlinLong(longLong: Int64($0)) }
        return try using([Array(bytes)]) { buffers in
            let result = engine.openPassword(password: password, bytes: buffers[0], strings: strings, integers: numbers)
            defer { result.destroy() }
            guard let key = result.keyBytes(), let plaintext = result.plaintextBytes() else {
                if result.failure == .authenticationFailed { throw VaultOpenError.authenticationFailed }
                throw VaultOpenError.corrupt
            }
            return VaultPasswordOpened(key: take(key), plaintext: Data(take(plaintext)))
        }
    }
    func openContainer(_ bytes: Data, key: [UInt8]) throws -> Data {
        try using([Array(bytes), key]) { buffers in
            let result = engine.openContainer(bytes: buffers[0], key: buffers[1])
            defer { result.destroy() }
            if let output = result.bytes() { return Data(take(output)) }
            switch result.failure {
            case .format: throw VaultOpenError.corrupt
            case .key: throw VaultOpenError.authenticationFailed
            default: throw VaultCryptoError.authenticationFailed
            }
        }
    }
    func sealContainer(_ plaintext: Data, key: [UInt8], header: Data) throws -> Data {
        try using([Array(plaintext), key, Array(header)]) { buffers in
            let result = engine.sealContainer(plaintext: buffers[0], key: buffers[1], header: buffers[2])
            defer { result.destroy() }
            if let output = result.bytes() { return Data(take(output)) }
            if result.failure == .input { throw VaultWriteError.invalidInput }
            throw VaultCryptoError.authenticationFailed
        }
    }
    func headerFromSettings(strings: [String: String], integers: [String: Int]) throws -> Data {
        let numbers = try integers.mapValues { KotlinInt(int: try i32($0)) }
        return Data(take(try engine.headerFromSettings(strings: strings, integers: numbers)))
    }
    func openContainerPassword(password: String, bytes: Data) throws -> Data {
        try using([Array(bytes)]) { buffers in
            let result = engine.openContainerPassword(password: password, bytes: buffers[0])
            defer { result.destroy() }
            if let output = result.bytes() { return Data(take(output)) }
            if result.failure == .key { throw VaultOpenError.authenticationFailed }
            throw VaultOpenError.corrupt
        }
    }
    func provisionCredentials(password: String) throws -> OfflineOTPKit.VaultPasswordProvision {
        let result = try engine.provisionCredentials(password: password)
        defer { result.destroy() }
        return OfflineOTPKit.VaultPasswordProvision(key: take(result.keyBytes()), strings: result.strings,
            integers: result.integers.mapValues { Int($0.intValue) })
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
