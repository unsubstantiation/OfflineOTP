import Foundation

/// Byte-compatible with :core VaultContainer. A copied file carries all password recovery metadata.
/// The complete 40-byte header is authenticated as AES-GCM associated data. No device keys/verifier.
public enum VaultContainer {
    private static let magic: [UInt8] = [79, 84, 80, 86, 76, 84, 13, 10]
    public static let headerBytes = 40
    public static let overheadBytes = 68
    public static let maxPlaintextBytes = InputPolicy.maxDocumentBytes - overheadBytes
    public struct Header {
        fileprivate let bytes: Data
        public var salt: [UInt8] { Array(bytes.dropFirst(24).prefix(16)) }
        public var kdf: String { bytes[10] == 1 ? VaultCrypto.kdfArgon2id : VaultCrypto.kdfPbkdf2 }
        public var memoryKiB: Int { VaultContainer.intAt(bytes, 12) }
        public var iterations: Int { VaultContainer.intAt(bytes, 16) }
        public var parallelism: Int { VaultContainer.intAt(bytes, 20) }
    }
    public static func isContainer(_ data: Data) -> Bool { data.starts(with: magic) }
    public static func header(_ data: Data, protocolPolicy: VaultProtocolAdapter) throws -> Header {
        Header(bytes: try protocolPolicy.vaultHeader(data))
    }
    public static func fromSettings(_ settings: KeyValueSettings, crypto: VaultCrypto) throws -> Header {
        var strings: [String: String] = [:]
        var integers: [String: Int] = [:]
        for key in [VaultSettingsKeys.authSalt, VaultSettingsKeys.authKdf] {
            strings[key] = settings.string(key)
        }
        for key in [VaultSettingsKeys.authMemoryKiB, VaultSettingsKeys.authIterations, VaultSettingsKeys.authParallelism] {
            integers[key] = settings.integer(key)
        }
        do { return Header(bytes: try crypto.headerFromSettings(strings: strings, integers: integers)) }
        catch { throw VaultOpenError.corrupt }
    }

    public static func open(crypto: VaultCrypto, password: String, data: Data) throws -> Data {
        try crypto.openContainerPassword(password: password, bytes: data)
    }
    public static func openWithKey(crypto: VaultCrypto, _ key: [UInt8], data: Data) throws -> Data {
        try crypto.openContainer(data, key: key)
    }
    public static func seal(crypto: VaultCrypto, key: [UInt8], header: Header, plaintext: Data) throws -> Data {
        try crypto.sealContainer(plaintext, key: key, header: header.bytes)
    }
    private static func intAt(_ data: Data, _ offset: Int) -> Int {
        (0..<4).reduce(0) { ($0 << 8) | Int(data[offset + $1]) }
    }
}
