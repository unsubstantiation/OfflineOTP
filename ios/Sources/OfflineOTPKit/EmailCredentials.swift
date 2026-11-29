import Foundation
import CryptoKit
import CommonCrypto
import zlib

/// FairEmail account transport metadata (`EMAIL` vault entries), `.json` / gzip / `.efb` (v0 & v1)
/// backup import & export, and Thunderbird CSV bidirectional interchange.
///
/// Mirrors `EmailMaterial.kt`, `ThunderbirdCsv.kt`, and `ThunderbirdImport.kt` in `:core`.
public enum EmailMaterial {
    public static let maxBytes = SecretLimit.email
    public static let maxCredentialChars = 16 * 1024
    public static let maxImportBytes = 8 * 1024 * 1024
    public static let secretMask = "********"

    public struct Account: Equatable, CustomStringConvertible {
        public let account: [String: JSONValue]
        public let identities: [[String: JSONValue]]

        public init(account: [String: JSONValue], identities: [[String: JSONValue]]) {
            self.account = account
            self.identities = identities
        }

        public var identity: [String: JSONValue] { identities[0] }

        public var name: String {
            let raw = account["name"]?.stringValue ?? ""
            return raw.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty ? address : raw
        }

        public var address: String {
            identities.first?["email"]?.stringValue ?? ""
        }

        public var description: String {
            "EmailAccount(redacted)"
        }
    }

    public struct Detail: Equatable {
        public let label: String
        public let value: String
        public let secret: Bool

        public init(label: String, value: String, secret: Bool = false) {
            self.label = label
            self.value = value
            self.secret = secret
        }
    }

    public static func details(account: Account, revealSecrets: Bool) -> [Detail] {
        var rows: [Detail] = []
        rows.append(Detail(label: "Account", value: account.account["name"]?.stringValue ?? ""))
        rows.append(Detail(label: "Address", value: account.address))
        let proto = (intField(account.account, "protocol") == 1) ? "POP" : "IMAP"
        rows.append(contentsOf: connectionRows(title: "Incoming (\(proto))", json: account.account, revealSecrets: revealSecrets))
        for (index, identity) in account.identities.enumerated() {
            let suffix = index == 0 ? "" : " #\(index + 1)"
            rows.append(contentsOf: connectionRows(title: "Outgoing (SMTP)\(suffix)", json: identity, revealSecrets: revealSecrets))
        }
        return rows
    }

    private static func connectionRows(title: String, json: [String: JSONValue], revealSecrets: Bool) -> [Detail] {
        let password = json["password"]?.stringValue ?? ""
        let shown: String
        if password.isEmpty {
            shown = ""
        } else if revealSecrets {
            shown = password
        } else {
            shown = secretMask
        }
        let encMode = intField(json, "encryption") ?? 0
        return [
            Detail(label: "\(title) server", value: json["host"]?.stringValue ?? ""),
            Detail(label: "\(title) port", value: String(intField(json, "port") ?? 0)),
            Detail(label: "\(title) encryption", value: encryptionName(encMode)),
            Detail(label: "\(title) authentication", value: String(intField(json, "auth_type") ?? 0)),
            Detail(label: "\(title) user name", value: json["user"]?.stringValue ?? ""),
            Detail(label: "\(title) password", value: shown, secret: true),
        ]
    }

    private static func encryptionName(_ value: Int) -> String {
        switch value {
        case 0: return "SSL"
        case 1: return "STARTTLS"
        case 2: return "None"
        default: return "Unknown (\(value))"
        }
    }

    public static func create(
        name: String,
        address: String,
        incomingHost: String,
        incomingPort: Int,
        incomingEncryption: Int,
        incomingProtocol: Int,
        incomingUser: String,
        incomingPassword: String,
        incomingAuth: Int = 1,
        outgoingHost: String,
        outgoingPort: Int,
        outgoingEncryption: Int,
        outgoingUser: String,
        outgoingPassword: String,
        outgoingAuth: Int = 1
    ) throws -> Account {
        let cleanName = try cleanText(name)
        let cleanAddr = try cleanText(address)
        let cleanInHost = try cleanText(incomingHost)
        let cleanInUser = try cleanText(incomingUser)
        let cleanOutHost = try cleanText(outgoingHost)
        let cleanOutUser = try cleanText(outgoingUser)

        let account: [String: JSONValue] = [
            "id": .int(1),
            "uuid": .string(UUID().uuidString.lowercased()),
            "order": .int(0),
            "protocol": .int(Int64(incomingProtocol)),
            "host": .string(cleanInHost),
            "encryption": .int(Int64(incomingEncryption)),
            "insecure": .bool(false),
            "port": .int(Int64(incomingPort)),
            "auth_type": .int(Int64(incomingAuth)),
            "user": .string(cleanInUser),
            "password": .string(incomingPassword),
            "name": .string(cleanName),
            "synchronize": .bool(true),
            "primary": .bool(true),
            "poll_interval": .int(15),
            "ondemand": .bool(false),
            "poll_exempted": .bool(false),
            "notify": .bool(true),
            "browse": .bool(true),
            "leave_on_server": .bool(true),
            "client_delete": .bool(false),
            "leave_deleted": .bool(true),
            "leave_on_device": .bool(true),
            "auto_seen": .bool(true),
            "keep_alive_noop": .bool(false),
            "partial_fetch": .bool(true),
            "raw_fetch": .bool(false),
            "ignore_size": .bool(false),
            "use_date": .bool(false),
            "use_received": .bool(false),
            "unicode": .bool(false),
            "folders": .array([]),
        ]
        let identity: [String: JSONValue] = [
            "id": .int(1),
            "uuid": .string(UUID().uuidString.lowercased()),
            "name": .string(cleanName),
            "email": .string(cleanAddr),
            "display": .string(""),
            "host": .string(cleanOutHost),
            "encryption": .int(Int64(outgoingEncryption)),
            "insecure": .bool(false),
            "port": .int(Int64(outgoingPort)),
            "auth_type": .int(Int64(outgoingAuth)),
            "user": .string(cleanOutUser),
            "password": .string(outgoingPassword),
            "login": .bool(true),
            "use_ip": .bool(true),
            "synchronize": .bool(true),
            "primary": .bool(true),
            "self": .bool(true),
            "sender_extra": .bool(false),
            "sender_extra_name": .bool(false),
            "reply_extra_name": .bool(false),
            "unicode": .bool(false),
            "octetmime": .bool(false),
            "sign_default": .bool(false),
            "encrypt_default": .bool(false),
            "sensitivity": .int(0),
        ]
        try validatePair(account: account, identity: identity)
        return Account(account: account, identities: [identity])
    }

    public static func encode(account: [String: JSONValue], identities: [[String: JSONValue]]) throws -> [UInt8] {
        guard (1...128).contains(identities.count) else {
            throw EmailCredentialError.invalidAccount
        }
        for identity in identities {
            try validatePair(account: account, identity: identity)
        }
        let envelope: JSONValue = .object([
            "fairmail_account": .object(account),
            "fairmail_identities": .array(identities.map { .object($0) }),
        ])
        let bytes = Array(envelope.compact().utf8)
        guard bytes.count <= maxBytes else {
            throw EmailCredentialError.tooLarge
        }
        return bytes
    }

    public static func decode(_ bytes: [UInt8]) throws -> Account {
        guard !bytes.isEmpty, bytes.count <= maxBytes,
              let text = String(bytes: bytes, encoding: .utf8),
              !text.contains("\u{0000}") else {
            throw EmailCredentialError.invalidAccount
        }
        try InputPolicy.validateJSONDepth(text)
        guard let envelope = (try JSONValue.decode(text)).objectValue,
              let account = envelope["fairmail_account"]?.objectValue else {
            throw EmailCredentialError.invalidAccount
        }
        let identities: [[String: JSONValue]]
        if let stored = envelope["fairmail_identities"]?.arrayValue {
            identities = try stored.map {
                guard let obj = $0.objectValue else { throw EmailCredentialError.invalidAccount }
                return obj
            }
        } else if let single = envelope["fairmail_identity"]?.objectValue {
            identities = [single]
        } else {
            throw EmailCredentialError.invalidAccount
        }
        guard (1...128).contains(identities.count) else {
            throw EmailCredentialError.invalidAccount
        }
        for identity in identities {
            try validatePair(account: account, identity: identity)
        }
        return Account(account: account, identities: identities)
    }

    /// True when `data` is an encrypted FairEmail `.efb` backup requiring a password.
    public static func needsPassword(_ data: Data) -> Bool {
        guard !data.isEmpty, data.count <= maxImportBytes else { return false }
        let bytes = [UInt8](data)
        if bytes.count >= 2 && bytes[0] == 0x1f && bytes[1] == 0x8b { return false }
        return !isPlainBackup(bytes)
    }

    /// Imports FairEmail plain JSON, gzipped JSON, or encrypted `.efb` (v0 & v1) backups.
    /// Temporary crypto/compression port. Shared Kotlin owns plaintext backup interpretation.
    public static func backupPlaintext(_ data: Data, password: String? = nil) throws -> [UInt8] {
        guard !data.isEmpty, data.count <= maxImportBytes else {
            throw EmailCredentialError.tooLarge
        }
        let input = [UInt8](data)
        var plain: [UInt8]
        if input.count >= 2 && input[0] == 0x1f && input[1] == 0x8b {
            plain = try gunzip(input)
        } else if isPlainBackup(input) {
            plain = input
        } else {
            var decrypted = try decryptFairEmailBackup(input, password: password)
            defer { for index in decrypted.indices { decrypted[index] = 0 } }
            if decrypted.count >= 2 && decrypted[0] == 0x1f && decrypted[1] == 0x8b {
                plain = try gunzip(decrypted)
            } else {
                plain = decrypted
            }
        }
        return plain
    }

    public static func importBackup(_ data: Data, password: String? = nil) throws -> [Account] {
        var plain = try backupPlaintext(data, password: password)
        defer {
            for i in 0..<plain.count { plain[i] = 0 }
        }
        guard let jsonText = String(bytes: plain, encoding: .utf8), !jsonText.contains("\u{0000}") else {
            throw EmailCredentialError.invalidBackup
        }
        try InputPolicy.validateJSONDepth(jsonText)
        guard let root = (try JSONValue.decode(jsonText)).objectValue else {
            throw EmailCredentialError.invalidBackup
        }
        let rows: [JSONValue]
        if let arr = root["accounts"]?.arrayValue {
            rows = arr
        } else {
            rows = [.object(root)]
        }
        guard !rows.isEmpty, rows.count <= InputPolicy.maxEntries else {
            throw EmailCredentialError.invalidBackup
        }
        var result: [Account] = []
        result.reserveCapacity(rows.count)
        for rowVal in rows {
            guard let account = rowVal.objectValue,
                  let rawIds = account["identities"]?.arrayValue,
                  (1...128).contains(rawIds.count) else {
                throw EmailCredentialError.invalidBackup
            }
            let identityList: [[String: JSONValue]] = try rawIds.map {
                guard let obj = $0.objectValue else { throw EmailCredentialError.invalidBackup }
                return obj
            }
            for identity in identityList {
                try validatePair(account: account, identity: identity)
            }
            let primaryIndex = identityList.firstIndex { $0["primary"]?.boolValue == true } ?? 0
            var ordered = [identityList[primaryIndex]]
            for (i, item) in identityList.enumerated() where i != primaryIndex {
                ordered.append(item)
            }
            result.append(Account(account: account, identities: ordered))
        }
        return result
    }

    // MARK: - Validation & Crypto Helpers

    private static func validatePair(account: [String: JSONValue], identity: [String: JSONValue]) throws {
        let proto: Int
        if let p = intField(account, "protocol") {
            proto = p
        } else if let pop = account["pop"]?.boolValue {
            proto = pop ? 1 : 0
        } else {
            proto = -1
        }
        guard (0...1).contains(proto) else { throw EmailCredentialError.invalidAccount }
        try validateConnection(account)
        try validateConnection(identity)
        let email = identity["email"]?.stringValue ?? ""
        let name = account["name"]?.stringValue ?? ""
        guard email.contains("@"),
              !name.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty ||
              !email.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty else {
            throw EmailCredentialError.invalidAccount
        }
    }

    private static func validateConnection(_ json: [String: JSONValue]) throws {
        let host = json["host"]?.stringValue ?? ""
        guard !host.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty else {
            throw EmailCredentialError.invalidAccount
        }
        let port = intField(json, "port") ?? 0
        guard (1...65_535).contains(port) else {
            throw EmailCredentialError.invalidAccount
        }
        let encMode: Int
        if let e = intField(json, "encryption") {
            encMode = e
        } else if let starttls = json["starttls"]?.boolValue {
            encMode = starttls ? 1 : 0
        } else {
            encMode = -1
        }
        guard (0...2).contains(encMode) else { throw EmailCredentialError.invalidAccount }
        guard (intField(json, "auth_type") ?? -1) >= 0 else {
            throw EmailCredentialError.invalidAccount
        }
        guard let user = json["user"]?.stringValue,
              let password = json["password"]?.stringValue,
              user.count <= maxCredentialChars,
              password.count <= maxCredentialChars else {
            throw EmailCredentialError.invalidAccount
        }
    }

    private static func intField(_ json: [String: JSONValue], _ key: String) -> Int? {
        json[key]?.intValue.map(Int.init)
    }

    private static func cleanText(_ raw: String) throws -> String {
        let trimmed = raw.trimmingCharacters(in: .whitespacesAndNewlines)
        try InputPolicy.validateText(trimmed, limit: InputPolicy.maxTextChars)
        return trimmed
    }

    private static func isPlainBackup(_ bytes: [UInt8]) -> Bool {
        guard let text = String(bytes: bytes, encoding: .utf8), !text.contains("\u{0000}") else {
            return false
        }
        guard (try? InputPolicy.validateJSONDepth(text)) != nil,
              let root = (try? JSONValue.decode(text))?.objectValue else {
            return false
        }
        return root["accounts"] != nil || root["identities"] != nil
    }

    private static func decryptFairEmailBackup(_ input: [UInt8], password: String?) throws -> [UInt8] {
        guard let password, !password.isEmpty else {
            throw EmailCredentialError.passwordRequired
        }
        var offset = 0
        var version = 0
        let magicBytes = Array("___FairEmail___".utf8)
        if input.count >= 32 && Array(input[0..<15]) == magicBytes {
            version = Int(input[15])
            guard version == 1 else { throw EmailCredentialError.invalidBackup }
            offset = 16
        }
        let ivLen = (version == 0) ? 16 : 12
        guard input.count >= offset + 16 + ivLen + 16 else {
            throw EmailCredentialError.invalidBackup
        }
        let salt = Array(input[offset..<(offset + 16)])
        let iv = Array(input[(offset + 16)..<(offset + 16 + ivLen)])
        let ciphertext = Array(input[(offset + 16 + ivLen)..<input.count])

        var key = try deriveFairEmailKey(
            password: password,
            salt: salt,
            iterations: version == 0 ? 65_536 : 120_000,
            useSha512: version == 1
        )
        defer {
            for i in 0..<key.count { key[i] = 0 }
        }

        if version == 0 {
            return try aesCbcDecrypt(ciphertext: ciphertext, key: key, iv: iv)
        } else {
            guard ciphertext.count >= 16 else { throw EmailCredentialError.decryptionFailed }
            let nonce = try AES.GCM.Nonce(data: Data(iv))
            let body = Data(ciphertext[0..<(ciphertext.count - 16)])
            let tag = Data(ciphertext[(ciphertext.count - 16)..<ciphertext.count])
            let box = try AES.GCM.SealedBox(nonce: nonce, ciphertext: body, tag: tag)
            do {
                let opened = try AES.GCM.open(box, using: SymmetricKey(data: Data(key)))
                guard opened.count <= maxImportBytes else { throw EmailCredentialError.tooLarge }
                return [UInt8](opened)
            } catch let err as EmailCredentialError {
                throw err
            } catch {
                throw EmailCredentialError.decryptionFailed
            }
        }
    }

    private static func deriveFairEmailKey(
        password: String,
        salt: [UInt8],
        iterations: UInt32,
        useSha512: Bool
    ) throws -> [UInt8] {
        var derived = [UInt8](repeating: 0, count: 32)
        let utf8 = Array(password.utf8)
        let prf = useSha512 ? CCPBKDFAlgorithm(kCCPRFHmacAlgSHA512) : CCPBKDFAlgorithm(kCCPRFHmacAlgSHA1)
        let status = derived.withUnsafeMutableBytes { outBuf in
            salt.withUnsafeBytes { saltBuf in
                utf8.withUnsafeBufferPointer { passBuf in
                    CCKeyDerivationPBKDF(
                        CCPBKDFAlgorithm(kCCPBKDF2),
                        passBuf.baseAddress?.withMemoryRebound(to: Int8.self, capacity: utf8.count) { $0 },
                        utf8.count,
                        saltBuf.bindMemory(to: UInt8.self).baseAddress,
                        salt.count,
                        prf,
                        iterations,
                        outBuf.bindMemory(to: UInt8.self).baseAddress,
                        32
                    )
                }
            }
        }
        guard status == kCCSuccess else { throw EmailCredentialError.decryptionFailed }
        return derived
    }

    private static func aesCbcDecrypt(ciphertext: [UInt8], key: [UInt8], iv: [UInt8]) throws -> [UInt8] {
        var out = [UInt8](repeating: 0, count: ciphertext.count + kCCBlockSizeAES128)
        var outMoved: Int = 0
        let status = out.withUnsafeMutableBytes { outBuf in
            ciphertext.withUnsafeBytes { inBuf in
                key.withUnsafeBytes { keyBuf in
                    iv.withUnsafeBytes { ivBuf in
                        CCCrypt(
                            CCOperation(kCCDecrypt),
                            CCAlgorithm(kCCAlgorithmAES),
                            CCOptions(kCCOptionPKCS7Padding),
                            keyBuf.baseAddress,
                            key.count,
                            ivBuf.baseAddress,
                            inBuf.baseAddress,
                            ciphertext.count,
                            outBuf.baseAddress,
                            outBuf.count,
                            &outMoved
                        )
                    }
                }
            }
        }
        guard status == kCCSuccess, outMoved <= maxImportBytes else {
            throw EmailCredentialError.decryptionFailed
        }
        return Array(out.prefix(outMoved))
    }

    private static func gunzip(_ input: [UInt8]) throws -> [UInt8] {
        var stream = z_stream()
        let initStatus = inflateInit2_(&stream, MAX_WBITS + 16, ZLIB_VERSION, Int32(MemoryLayout<z_stream>.size))
        guard initStatus == Z_OK else { throw EmailCredentialError.invalidBackup }
        defer { inflateEnd(&stream) }

        var output: [UInt8] = []
        var chunk = [UInt8](repeating: 0, count: 16 * 1024)
        return try input.withUnsafeBufferPointer { inPtr in
            stream.next_in = UnsafeMutablePointer<Bytef>(mutating: inPtr.baseAddress)
            stream.avail_in = uInt(inPtr.count)

            while true {
                let status = chunk.withUnsafeMutableBufferPointer { outPtr -> Int32 in
                    stream.next_out = outPtr.baseAddress
                    stream.avail_out = uInt(outPtr.count)
                    return inflate(&stream, Z_NO_FLUSH)
                }
                let produced = chunk.count - Int(stream.avail_out)
                if produced > 0 {
                    guard output.count + produced <= maxImportBytes else {
                        throw EmailCredentialError.tooLarge
                    }
                    output.append(contentsOf: chunk[0..<produced])
                }
                if status == Z_STREAM_END {
                    break
                }
                guard status == Z_OK else {
                    throw EmailCredentialError.invalidBackup
                }
                if stream.avail_in == 0 && produced == 0 {
                    throw EmailCredentialError.invalidBackup
                }
            }
            return output
        }
    }
}

public enum EmailCredentialError: Error, Equatable {
    case invalidAccount
    case invalidBackup
    case passwordRequired
    case decryptionFailed
    case invalidThunderbirdCsv
    case noExportableAccounts
    case tooLarge
}

/// Typed, lossless FairEmail account/identity field mirroring `EmailFieldInput.kt` in `:core`.
public struct EmailFieldInput: Equatable, CustomStringConvertible {
    public enum Kind: String, Equatable {
        case text = "TEXT"
        case number = "NUMBER"
        case boolean = "BOOLEAN"
        case object = "OBJECT"
        case array = "ARRAY"
        case null = "NULL"
    }

    public let name: String
    public var value: String
    public let kind: Kind

    public init(name: String, value: String, kind: Kind) {
        self.name = name
        self.value = value
        self.kind = kind
    }

    public var description: String { "EmailFieldInput(redacted)" }

    public func putInto(_ json: inout [String: JSONValue]) throws {
        guard value.utf8.count <= EmailMaterial.maxBytes else {
            throw EmailCredentialError.tooLarge
        }
        if kind != .text {
            try InputPolicy.validateJSONDepth(value)
        }
        let parsed: JSONValue
        switch kind {
        case .text:
            parsed = .string(value)
        case .number:
            guard let array = (try? JSONValue.decode("[\(value)]"))?.arrayValue,
                  array.count == 1 else {
                throw EmailCredentialError.invalidAccount
            }
            switch array[0] {
            case .int, .double:
                parsed = array[0]
            default:
                throw EmailCredentialError.invalidAccount
            }
        case .boolean:
            guard value == "true" || value == "false" else {
                throw EmailCredentialError.invalidAccount
            }
            parsed = .bool(value == "true")
        case .object:
            guard let obj = (try? JSONValue.decode(value))?.objectValue else {
                throw EmailCredentialError.invalidAccount
            }
            parsed = .object(obj)
        case .array:
            guard let arr = (try? JSONValue.decode(value))?.arrayValue else {
                throw EmailCredentialError.invalidAccount
            }
            parsed = .array(arr)
        case .null:
            guard value == "null" else {
                throw EmailCredentialError.invalidAccount
            }
            parsed = .null
        }
        json[name] = parsed
    }

    public static func fields(from json: [String: JSONValue]) -> [EmailFieldInput] {
        json.keys.sorted().compactMap { key in
            guard let val = json[key] else { return nil }
            switch val {
            case .null:
                return EmailFieldInput(name: key, value: "null", kind: .null)
            case .bool(let flag):
                return EmailFieldInput(name: key, value: flag ? "true" : "false", kind: .boolean)
            case .int(let number):
                return EmailFieldInput(name: key, value: String(number), kind: .number)
            case .double:
                return EmailFieldInput(name: key, value: val.compact(), kind: .number)
            case .object:
                return EmailFieldInput(name: key, value: val.compact(), kind: .object)
            case .array:
                return EmailFieldInput(name: key, value: val.compact(), kind: .array)
            case .string(let text):
                return EmailFieldInput(name: key, value: text, kind: .text)
            }
        }
    }

    public static func updated(_ fields: [EmailFieldInput], index: Int, value: String) -> [EmailFieldInput] {
        guard fields.indices.contains(index) else { return fields }
        let name = fields[index].name
        return fields.enumerated().map { idx, old in
            let linked: String
            if name == "protocol" && old.name == "pop" {
                linked = value == "1" ? "true" : "false"
            } else if name == "pop" && old.name == "protocol" {
                linked = value == "true" ? "1" : "0"
            } else if name == "encryption" && old.name == "starttls" {
                linked = value == "1" ? "true" : "false"
            } else if name == "starttls" && old.name == "encryption" {
                linked = value == "true" ? "1" : "0"
            } else {
                linked = old.value
            }
            return EmailFieldInput(name: old.name, value: idx == index ? value : linked, kind: old.kind)
        }
    }

    public static func json(from fields: [EmailFieldInput]) throws -> [String: JSONValue] {
        var out: [String: JSONValue] = [:]
        for field in fields {
            try field.putInto(&out)
        }
        return out
    }
}

/// Comprehensive multi-identity email editor model mirroring `EmailEditInput.kt` in `:core`.
public struct EmailEditInput: Equatable, CustomStringConvertible {
    public var issuer: String
    public var label: String
    public var hiddenLabel: String
    public var tags: String
    public var thumbnail: String
    public var account: [EmailFieldInput]
    public var identities: [[EmailFieldInput]]

    public init(
        issuer: String,
        label: String,
        hiddenLabel: String,
        tags: String,
        thumbnail: String,
        account: [EmailFieldInput],
        identities: [[EmailFieldInput]]
    ) {
        self.issuer = issuer
        self.label = label
        self.hiddenLabel = hiddenLabel
        self.tags = tags
        self.thumbnail = thumbnail
        self.account = account
        self.identities = identities
    }

    public var description: String { "EmailEditInput(redacted)" }

    public static func fromEntry(_ entry: Entry) throws -> EmailEditInput {
        guard entry.kind == .email else { throw EmailCredentialError.invalidAccount }
        let email = try entry.emailAccount()
        return EmailEditInput(
            issuer: entry.issuer,
            label: entry.label,
            hiddenLabel: entry.hiddenLabel,
            tags: entry.tags.joined(separator: "\n"),
            thumbnail: entry.thumbnail,
            account: EmailFieldInput.fields(from: email.account),
            identities: email.identities.map { EmailFieldInput.fields(from: $0) }
        )
    }

    public func build(existing: Entry) throws -> Entry {
        guard existing.kind == .email else { throw EmailCredentialError.invalidAccount }
        for text in [issuer, label, hiddenLabel, thumbnail] {
            try InputPolicy.validateText(text, limit: InputPolicy.maxTextChars)
        }
        let accountJson = try EmailFieldInput.json(from: account)
        let identityJson = try identities.map { try EmailFieldInput.json(from: $0) }
        let bytes = try EmailMaterial.encode(account: accountJson, identities: identityJson)
        let cleanedTags = EntryDraft.cleanedTags(
            tags.split(whereSeparator: \.isNewline).map { String($0).trimmingCharacters(in: .whitespaces) }
        )
        var fields = existing.fields
        fields["secret"] = .string(Base32.encode(bytes))
        fields["issuer"] = .string(issuer)
        fields["label"] = .string(label)
        if hiddenLabel.isEmpty {
            fields.removeValue(forKey: "hidden_label")
        } else {
            fields["hidden_label"] = .string(hiddenLabel)
        }
        fields["tags"] = .array(cleanedTags.map { .string($0) })
        fields["thumbnail"] = .string(thumbnail.isEmpty ? ThumbnailCatalog.defaultName : thumbnail)
        var result = try Entry.parse(.object(fields))
        result.preserveExtensionFields(from: existing)
        return result
    }
}

/// Masked credential-only email password/token editor model mirroring `EmailPasswordInput.kt` in `:ui-model`.
public struct EmailPasswordInput: Equatable, CustomStringConvertible {
    public var incoming: String
    public var outgoing: [String]

    public init(incoming: String = "", outgoing: [String] = []) {
        self.incoming = incoming
        self.outgoing = outgoing
    }

    public var description: String { "EmailPasswordInput(redacted)" }

    public static func fromEntry(_ entry: Entry) throws -> EmailPasswordInput {
        guard entry.kind == .email else { throw EmailCredentialError.invalidAccount }
        let email = try entry.emailAccount()
        return EmailPasswordInput(
            incoming: "",
            outgoing: Array(repeating: "", count: email.identities.count)
        )
    }

    public func build(existing: Entry) throws -> Entry {
        guard existing.kind == .email else { throw EmailCredentialError.invalidAccount }
        let email = try existing.emailAccount()
        guard outgoing.count == email.identities.count,
              incoming.utf16.count <= EmailMaterial.maxCredentialChars,
              outgoing.allSatisfy({ $0.utf16.count <= EmailMaterial.maxCredentialChars }) else {
            throw EmailCredentialError.invalidAccount
        }
        var accountJson = email.account
        if !incoming.isEmpty {
            accountJson["password"] = .string(incoming)
        }
        var identityJson = email.identities
        for (idx, password) in outgoing.enumerated() where !password.isEmpty {
            identityJson[idx]["password"] = .string(password)
        }
        let bytes = try EmailMaterial.encode(account: accountJson, identities: identityJson)
        var fields = existing.fields
        fields["secret"] = .string(Base32.encode(bytes))
        var result = try Entry.parse(.object(fields))
        result.preserveExtensionFields(from: existing)
        return result
    }
}

/// Non-secret transport settings for one incoming account or SMTP identity, mirroring `EmailConnectionInput.kt`.
public struct EmailConnectionInput: Equatable, CustomStringConvertible {
    public var host: String
    public var port: String
    public var encryption: Int
    public var username: String
    public var authentication: String?

    public init(host: String, port: String, encryption: Int, username: String, authentication: String? = nil) {
        self.host = host
        self.port = port
        self.encryption = encryption
        self.username = username
        self.authentication = authentication
    }

    public var description: String { "EmailConnectionInput(redacted)" }

    func apply(to json: inout [String: JSONValue]) throws {
        let trimmedHost = host.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !trimmedHost.isEmpty else { throw EmailCredentialError.invalidAccount }
        try InputPolicy.validateText(host, limit: InputPolicy.maxTextChars)
        try InputPolicy.validateText(username, limit: EmailMaterial.maxCredentialChars)
        guard let portNum = Int(port.trimmingCharacters(in: .whitespacesAndNewlines)),
              (1...65535).contains(portNum),
              (0...2).contains(encryption) else {
            throw EmailCredentialError.invalidAccount
        }
        if let authText = authentication {
            guard (1...10).contains(authText.count),
                  authText.allSatisfy({ $0 >= "0" && $0 <= "9" }),
                  let authType = Int64(authText), authType >= 0 else {
                throw EmailCredentialError.invalidAccount
            }
            json["auth_type"] = .int(authType)
        }
        json["host"] = .string(trimmedHost)
        json["port"] = .int(Int64(portNum))
        json["encryption"] = .int(Int64(encryption))
        json["user"] = .string(username.trimmingCharacters(in: .whitespacesAndNewlines))
    }

    static func from(_ json: [String: JSONValue]) -> EmailConnectionInput {
        let enc: Int
        if let explicit = json["encryption"]?.intValue {
            enc = Int(explicit)
        } else if json["starttls"]?.boolValue == true {
            enc = 1
        } else {
            enc = 0
        }
        return EmailConnectionInput(
            host: json["host"]?.stringValue ?? "",
            port: String(json["port"]?.intValue ?? 0),
            encryption: enc,
            username: json["user"]?.stringValue ?? "",
            authentication: String(json["auth_type"]?.intValue ?? 0)
        )
    }
}

/// Sender display name and email address for one SMTP identity, mirroring `EmailIdentityInput.kt`.
public struct EmailIdentityInput: Equatable, CustomStringConvertible {
    public var name: String
    public var address: String

    public init(name: String, address: String) {
        self.name = name
        self.address = address
    }

    public var description: String { "EmailIdentityInput(redacted)" }

    func apply(to json: inout [String: JSONValue]) throws {
        try InputPolicy.validateText(name, limit: InputPolicy.maxTextChars)
        try InputPolicy.validateText(address, limit: InputPolicy.maxTextChars)
        let email = address.trimmingCharacters(in: .whitespacesAndNewlines)
        guard email.filter({ $0 == "@" }).count == 1,
              !email.hasPrefix("@"),
              !email.hasSuffix("@"),
              email.unicodeScalars.allSatisfy({ !CharacterSet.whitespacesAndNewlines.contains($0) && !CharacterSet.controlCharacters.contains($0) }),
              name.unicodeScalars.allSatisfy({ !CharacterSet.controlCharacters.contains($0) }) else {
            throw EmailCredentialError.invalidAccount
        }
        if name != (json["name"]?.stringValue ?? "") {
            json["name"] = .string(name.trimmingCharacters(in: .whitespacesAndNewlines))
        }
        if address != (json["email"]?.stringValue ?? "") {
            json["email"] = .string(email)
        }
    }
}

/// Newly created outgoing SMTP identity staged inside `EmailSettingsInput`.
public struct AddedEmailIdentityInput: Equatable, CustomStringConvertible {
    public var identity: EmailIdentityInput
    public var connection: EmailConnectionInput
    public var password: String

    public init(
        identity: EmailIdentityInput,
        connection: EmailConnectionInput,
        password: String = ""
    ) {
        self.identity = identity
        self.connection = connection
        self.password = password
    }

    public func withoutSecret() -> AddedEmailIdentityInput {
        AddedEmailIdentityInput(identity: identity, connection: connection, password: "")
    }

    public var description: String { "AddedEmailIdentityInput(redacted)" }

    func buildJson(account: [String: JSONValue], nextId: Int64) throws -> [String: JSONValue] {
        try InputPolicy.validateText(password, limit: EmailMaterial.maxCredentialChars)
        var json: [String: JSONValue] = [
            "id": .int(nextId),
            "uuid": .string(UUID().uuidString.lowercased()),
            "name": .string(""),
            "email": .string(""),
            "display": .string(""),
            "insecure": .bool(false),
            "auth_type": .int(1),
            "password": .string(password),
            "login": .bool(true),
            "use_ip": .bool(true),
            "synchronize": .bool(true),
            "primary": .bool(false),
            "self": .bool(true),
            "sender_extra": .bool(false),
            "sender_extra_name": .bool(false),
            "reply_extra_name": .bool(false),
            "unicode": .bool(false),
            "octetmime": .bool(false),
            "sign_default": .bool(false),
            "encrypt_default": .bool(false),
            "sensitivity": .int(0),
        ]
        if let accountId = account["id"]?.intValue {
            json["account"] = .int(accountId)
        }
        try identity.apply(to: &json)
        try connection.apply(to: &json)
        return json
    }
}

/// Multi-identity connection & sender settings editor model mirroring `EmailSettingsInput.kt` in `:core`.
public struct EmailSettingsInput: Equatable, CustomStringConvertible {
    public static let maxIdentities = 16

    public var protocolMode: Int
    public var incoming: EmailConnectionInput
    public var outgoing: [EmailConnectionInput]
    public var identities: [EmailIdentityInput]?
    public var accountName: String?
    public var removedIdentities: Set<Int>
    public var removableIdentities: Set<Int>
    public var primaryIdentityIndex: Int?
    public var addedIdentities: [AddedEmailIdentityInput]

    public init(
        protocolMode: Int,
        incoming: EmailConnectionInput,
        outgoing: [EmailConnectionInput],
        identities: [EmailIdentityInput]? = nil,
        accountName: String? = nil,
        removedIdentities: Set<Int> = [],
        removableIdentities: Set<Int> = [],
        primaryIdentityIndex: Int? = nil,
        addedIdentities: [AddedEmailIdentityInput] = []
    ) {
        self.protocolMode = protocolMode
        self.incoming = incoming
        self.outgoing = outgoing
        self.identities = identities
        self.accountName = accountName
        self.removedIdentities = removedIdentities
        self.removableIdentities = removableIdentities
        self.primaryIdentityIndex = primaryIdentityIndex
        self.addedIdentities = addedIdentities
    }

    public func withoutSecrets() -> EmailSettingsInput {
        var copy = self
        copy.addedIdentities = addedIdentities.map { $0.withoutSecret() }
        return copy
    }

    public var description: String { "EmailSettingsInput(redacted)" }

    public static func fromEntry(_ entry: Entry) throws -> EmailSettingsInput {
        guard entry.kind == .email else { throw EmailCredentialError.invalidAccount }
        let email = try entry.emailAccount()
        let proto: Int
        if let explicit = email.account["protocol"]?.intValue {
            proto = Int(explicit)
        } else if email.account["pop"]?.boolValue == true {
            proto = 1
        } else {
            proto = 0
        }
        let removable = Set(
            email.identities.indices.filter { idx in
                idx > 0 && email.identities[idx]["primary"]?.boolValue != true
            }
        )
        return EmailSettingsInput(
            protocolMode: proto,
            incoming: EmailConnectionInput.from(email.account),
            outgoing: email.identities.map { EmailConnectionInput.from($0) },
            identities: email.identities.map {
                EmailIdentityInput(
                    name: $0["name"]?.stringValue ?? "",
                    address: $0["email"]?.stringValue ?? ""
                )
            },
            accountName: email.account["name"]?.stringValue ?? "",
            removedIdentities: [],
            removableIdentities: removable
        )
    }

    public func build(existing: Entry) throws -> Entry {
        guard existing.kind == .email, (0...1).contains(protocolMode) else {
            throw EmailCredentialError.invalidAccount
        }
        let email = try existing.emailAccount()
        guard outgoing.count == email.identities.count else {
            throw EmailCredentialError.invalidAccount
        }
        let totalSlots = email.identities.count + addedIdentities.count
        if let chosenPrimary = primaryIdentityIndex {
            guard (0..<totalSlots).contains(chosenPrimary),
                  !removedIdentities.contains(chosenPrimary),
                  removedIdentities.allSatisfy({ $0 >= 0 && $0 < email.identities.count && $0 != chosenPrimary }) else {
                throw EmailCredentialError.invalidAccount
            }
        } else {
            guard removedIdentities.allSatisfy({ $0 > 0 && $0 < email.identities.count && email.identities[$0]["primary"]?.boolValue != true }) else {
                throw EmailCredentialError.invalidAccount
            }
        }
        let survivingCount = (email.identities.count - removedIdentities.count) + addedIdentities.count
        guard survivingCount >= 1 else {
            throw EmailCredentialError.invalidAccount
        }
        if !addedIdentities.isEmpty && survivingCount > EmailSettingsInput.maxIdentities {
            throw EmailCredentialError.invalidAccount
        }
        var accountJson = email.account
        if let name = accountName {
            try InputPolicy.validateText(name, limit: InputPolicy.maxTextChars)
            let trimmed = name.trimmingCharacters(in: .whitespacesAndNewlines)
            guard !trimmed.isEmpty,
                  name.unicodeScalars.allSatisfy({ !CharacterSet.controlCharacters.contains($0) }) else {
                throw EmailCredentialError.invalidAccount
            }
            if name != (accountJson["name"]?.stringValue ?? "") {
                accountJson["name"] = .string(trimmed)
            }
        }
        accountJson["protocol"] = .int(Int64(protocolMode))
        if accountJson["pop"] != nil {
            accountJson["pop"] = .bool(protocolMode == 1)
        }
        try incoming.apply(to: &accountJson)
        if accountJson["starttls"] != nil {
            accountJson["starttls"] = .bool(incoming.encryption == 1)
        }
        var identityJson = email.identities
        for (idx, conn) in outgoing.enumerated() where !removedIdentities.contains(idx) {
            try conn.apply(to: &identityJson[idx])
            if identityJson[idx]["starttls"] != nil {
                identityJson[idx]["starttls"] = .bool(conn.encryption == 1)
            }
        }
        if let senderValues = identities {
            guard senderValues.count == email.identities.count else {
                throw EmailCredentialError.invalidAccount
            }
            for (idx, sender) in senderValues.enumerated() where !removedIdentities.contains(idx) {
                try sender.apply(to: &identityJson[idx])
            }
        }
        let maxExistingId = max(0, identityJson.compactMap { $0["id"]?.intValue }.max() ?? 0)
        var builtAdded: [[String: JSONValue]] = []
        builtAdded.reserveCapacity(addedIdentities.count)
        for (addedIndex, added) in addedIdentities.enumerated() {
            let nextId = maxExistingId + Int64(addedIndex) + 1
            builtAdded.append(try added.buildJson(account: accountJson, nextId: nextId))
        }
        var indexedSurviving: [(slot: Int, json: [String: JSONValue])] = []
        indexedSurviving.reserveCapacity(survivingCount)
        for (idx, item) in identityJson.enumerated() where !removedIdentities.contains(idx) {
            indexedSurviving.append((idx, item))
        }
        for (addedIndex, item) in builtAdded.enumerated() {
            indexedSurviving.append((email.identities.count + addedIndex, item))
        }
        let finalIdentities: [[String: JSONValue]]
        if let chosenPrimary = primaryIdentityIndex {
            var rewritten = indexedSurviving.map { item -> (slot: Int, json: [String: JSONValue]) in
                var updated = item.json
                updated["primary"] = .bool(item.slot == chosenPrimary)
                return (item.slot, updated)
            }
            guard let primaryPos = rewritten.firstIndex(where: { $0.slot == chosenPrimary }) else {
                throw EmailCredentialError.invalidAccount
            }
            let primaryEntry = rewritten.remove(at: primaryPos)
            finalIdentities = [primaryEntry.json] + rewritten.map(\.json)
        } else {
            finalIdentities = indexedSurviving.map(\.json)
        }
        let bytes = try EmailMaterial.encode(account: accountJson, identities: finalIdentities)
        var fields = existing.fields
        fields["secret"] = .string(Base32.encode(bytes))
        var result = try Entry.parse(.object(fields))
        result.preserveExtensionFields(from: existing)
        return result
    }
}
