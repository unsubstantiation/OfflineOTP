import XCTest
import OfflineOTPKit
import OfflineOTPPresentation
@testable import OfflineOTP

/// Byte-only bridge used by codec integration tests. Production persistence calls the service.
enum SharedAutomaticBackupCredentials {
    private static func using(_ input: [[UInt8]], _ action: ([KotlinByteArray]) throws -> KotlinByteArray) throws -> Data {
        guard input.allSatisfy({ $0.count <= 65568 }) else { throw VaultCryptoError.invalidParameters }
        let arrays = input.map { value in
            let bytes = KotlinByteArray(size: Int32(value.count))
            for (index, byte) in value.enumerated() { bytes.set(index: Int32(index), value: Int8(bitPattern: byte)) }
            return bytes
        }
        defer { for bytes in arrays { for index in 0..<bytes.size { bytes.set(index: index, value: 0) } } }
        let output = try action(arrays)
        defer { for index in 0..<output.size { output.set(index: index, value: 0) } }
        return Data((0..<Int(output.size)).map { UInt8(bitPattern: output.get(index: Int32($0))) })
    }
    static func seal(key: [UInt8], plaintext: Data, nonce: [UInt8]? = nil) throws -> Data {
        try using([key, Array(plaintext), nonce ?? []]) { arrays in
            if nonce != nil { return try IosAutomaticBackupCredentials().seal(key: arrays[0], plaintext: arrays[1], nonce: arrays[2]) }
            return try IosAutomaticBackupCredentials().sealRandom(key: arrays[0], plaintext: arrays[1])
        }
    }
    static func open(key: [UInt8], encrypted: Data) throws -> Data {
        try using([key, Array(encrypted)]) { try IosAutomaticBackupCredentials().open(key: $0[0], encrypted: $0[1]) }
    }
}

