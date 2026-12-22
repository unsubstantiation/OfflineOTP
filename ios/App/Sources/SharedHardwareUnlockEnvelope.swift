import Foundation
import OfflineOTPKit
import OfflineOTPPresentation

/// Marshalling bridge to the one shared envelope format in `:shared-domain`.
///
/// The bytes — magic, bounds, header layout, the HMAC wrapping-key derivation and the
/// authenticated open — belong to `HardwareUnlockEnvelopeCodec`, the same implementation the
/// Android and desktop clients run through `:jvm-adapters`. This file converts buffers and projects the
/// failure vocabulary the host already catches; it holds no format logic and no cryptography.
enum SharedHardwareUnlockEnvelope {
    /// Public request parameters. The credential ID and PRF salt are not secret.
    struct Request: CustomStringConvertible {
        let credentialID: Data
        let salt: Data
        var description: String { "HardwareUnlockRequest(redacted)" }
    }

    private static let engine = IosHardwareUnlockEnvelope()

    private static func bytes(_ source: Data) -> KotlinByteArray {
        let out = KotlinByteArray(size: Int32(source.count))
        for (index, value) in source.enumerated() { out.set(index: Int32(index), value: Int8(bitPattern: value)) }
        return out
    }

    private static func bytes(_ source: [UInt8]) -> KotlinByteArray {
        let out = KotlinByteArray(size: Int32(source.count))
        for (index, value) in source.enumerated() { out.set(index: Int32(index), value: Int8(bitPattern: value)) }
        return out
    }

    /// Copies out and zeroes the Kotlin buffer: callers own the returned bytes and clear them.
    private static func take(_ source: KotlinByteArray) -> Data {
        defer { for index in 0..<source.size { source.set(index: index, value: 0) } }
        return Data((0..<Int(source.size)).map { UInt8(bitPattern: source.get(index: Int32($0))) })
    }

    private static func data(_ source: KotlinByteArray) -> Data {
        Data((0..<Int(source.size)).map { UInt8(bitPattern: source.get(index: Int32($0))) })
    }

    static func request(_ envelope: Data) -> Request? {
        guard let result = engine.request(envelope: bytes(envelope)) else { return nil }
        return Request(credentialID: data(result.credentialId), salt: data(result.salt))
    }

    static func seal(credentialID: Data, salt: Data, prf: Data, vaultKey: Data) throws -> Data {
        do {
            return take(try engine.seal(credentialId: bytes(credentialID), salt: bytes(salt),
                                        prf: bytes(prf), vaultKey: bytes(vaultKey)))
        } catch {
            // The shared codec refuses every bound with an exception; the host keeps its
            // established invalid-parameters answer either way.
            throw VaultCryptoError.invalidParameters
        }
    }

    /// Explicit nonce is for byte-identical golden tests, never a production UI option.
    static func seal(credentialID: Data, salt: Data, prf: Data, vaultKey: Data, nonce: [UInt8]) throws -> Data {
        do {
            return take(try engine.sealWithNonce(credentialId: bytes(credentialID), salt: bytes(salt),
                                                 prf: bytes(prf), vaultKey: bytes(vaultKey), nonce: bytes(nonce)))
        } catch {
            throw VaultCryptoError.invalidParameters
        }
    }

    /// Owned vault-key bytes only on authenticated decryption, or nil for any failure.
    static func open(_ envelope: Data, prf: Data) -> Data? {
        guard let key = engine.open(envelope: bytes(envelope), prf: bytes(prf)) else { return nil }
        return take(key)
    }
}
