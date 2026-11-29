import Foundation
import OfflineOTPKit
import OfflineOTPPresentation

/// Temporary binary bridge only. Kotlin/Native owns grant acquisition, bookmark APIs and validation.
enum SharedBackupLocation {
    static func bookmark(_ url: URL) throws -> Data? {
        guard let bytes = try IosBackupLocation().bookmark(url: url) else { return nil }
        defer { for index in 0..<bytes.size { bytes.set(index: index, value: 0) } }
        return Data((0..<Int(bytes.size)).map { UInt8(bitPattern: bytes.get(index: Int32($0))) })
    }
    static func destination(path: String, bookmark: Data?) throws -> URL {
        guard let bookmark else { return try IosBackupLocation().destination(path: path, bookmark: nil) }
        guard bookmark.count <= 32768 else { throw VaultCryptoError.invalidParameters }
        let bytes = KotlinByteArray(size: Int32(bookmark.count))
        for (index, value) in bookmark.enumerated() { bytes.set(index: Int32(index), value: Int8(bitPattern: value)) }
        defer { for index in 0..<bytes.size { bytes.set(index: index, value: 0) } }
        return try IosBackupLocation().destination(path: path, bookmark: bytes)
    }
}
