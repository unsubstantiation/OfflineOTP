import Foundation
import OfflineOTPKit
import OfflineOTPPresentation

/// Complete-document conversion and presentation error mapping only; no LinSCP policy/crypto.
enum SharedLinScp {
    enum Failure: Error { case invalidFormat, missingMasterKey, invalidMasterKey, emptyCredentials }
    private static func bytes(_ data: Data) -> KotlinByteArray {
        let output = KotlinByteArray(size: Int32(data.count))
        for (index, byte) in data.enumerated() { output.set(index: Int32(index), value: Int8(bitPattern: byte)) }
        return output
    }
    private static func clear(_ bytes: KotlinByteArray) { for index in 0..<bytes.size { bytes.set(index: index, value: 0) } }
    static func isEncryptedVault(_ data: Data) -> Bool {
        guard data.count >= 8 else { return false }
        let input = bytes(Data(data.prefix(8))); defer { clear(input) }
        return LinScpInterchangeCodec().isEncrypted(bytes: input)
    }
    static func needsSessionMasterKey(_ data: Data) -> Bool {
        guard !data.isEmpty, data.count <= InputPolicy.maxDocumentBytes else { return false }
        let input = bytes(data); defer { clear(input) }
        return LinScpInterchangeCodec().needsMasterKey(bytes: input)
    }
    static func importDocument(_ data: Data, password: String? = nil, masterKeyData: Data? = nil) throws -> String {
        guard !data.isEmpty, data.count <= InputPolicy.maxDocumentBytes,
              masterKeyData.map({ $0.count <= 4096 }) ?? true else { throw Failure.invalidFormat }
        let input = bytes(data); let master = masterKeyData.map(bytes)
        defer { clear(input); if let master { clear(master) } }
        let result = IosLinScpEngine().importFile(bytes: input, password: password, masterKey: master)
        try check(result.error)
        guard let json = result.json else { throw Failure.invalidFormat }
        return json
    }
    static func openDocument(_ password: String, _ data: Data) throws -> String { try importDocument(data, password: password) }
    static func importData(_ data: Data, password: String? = nil, masterKeyData: Data? = nil) throws -> [Entry] {
        try SharedEntryDocumentAdapter().decode(importDocument(data, password: password, masterKeyData: masterKeyData))
    }
    static func export(_ entries: [Entry], password: String?) throws -> Data {
        guard entries.contains(where: { $0.kind == .sshKey || $0.kind == .password }) else { throw Failure.emptyCredentials }
        let result = IosLinScpEngine().exportFile(document: try SharedEntryDocumentAdapter().encode(entries), password: password)
        defer { result.destroy() }
        try check(result.error)
        guard let output = result.bytes else { throw Failure.invalidFormat }
        return Data((0..<output.size).map { UInt8(bitPattern: output.get(index: $0)) })
    }
    static func exportFilename(_ date: Date, plainText: Bool) -> String {
        LinScpInterchangeCodec().filename(epochMillis: EntryUsage.nowMillis(date), plainText: plainText)
    }
    private static func check(_ code: String?) throws {
        switch code {
        case nil: return
        case "MISSING_MASTER_KEY": throw Failure.missingMasterKey
        case "INVALID_MASTER_KEY": throw Failure.invalidMasterKey
        case "AUTHENTICATION": throw VaultCryptoError.authenticationFailed
        case "INVALID_PASSWORD": throw EncryptedBackupError.invalidPassword
        default: throw Failure.invalidFormat
        }
    }
}
