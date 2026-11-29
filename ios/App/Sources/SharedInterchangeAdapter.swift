import Foundation
import OfflineOTPKit
import OfflineOTPPresentation

struct SharedInterchangeAdapter: InterchangeAdapter {
    private let codec = InterchangeCodec()
    static func classify(_ text: String?) -> QrPayload {
        let adapter = SharedInterchangeAdapter()
        let result = adapter.codec.qr(input: text)
        defer { result.value?.destroy() }
        switch result.kind {
        case "migration": return .migration
        case "unrecognized": return .unrecognized
        case "otp":
            guard let value = result.value, let uri = try? adapter.adopt(value) else { return .invalid("INVALID_PARAMETERS") }
            return .otp(uri)
        default: return .invalid(result.error ?? "INVALID_URI")
        }
    }
    static func entry(_ value: OtpUri, now: Int64) throws -> Entry {
        try record(kind: value.kind, secret: value.secret, period: value.period, digits: value.digits,
            counter: value.counter, issuer: value.issuer, label: value.label, algorithm: value.algorithm, tags: value.tags, now: now)
    }
    private static func record(kind: EntryKind, secret: [UInt8], period: Int, digits: Int, counter: Int64,
        issuer: String, label: String, algorithm: OtpHashAlgorithm, tags: [String], now: Int64) throws -> Entry {
        let bytes = KotlinByteArray(size: Int32(secret.count))
        for (index, byte) in secret.enumerated() { bytes.set(index: Int32(index), value: Int8(bitPattern: byte)) }
        defer { for index in 0..<bytes.size { bytes.set(index: index, value: 0) } }
        let result = ProvisioningEntryCodec().assemble(kind: kind.rawValue, seed: bytes, period: Int32(period), digits: Int32(digits),
            counter: counter, issuer: issuer, label: label, algorithm: algorithm.rawValue, tags: tags,
            thumbnail: ThumbnailCatalog.resolveName(issuer), newEntry: true, now: now)
        guard result.error == nil, let json = result.json,
              let entry = try SharedEntryDocumentAdapter().decode(json).first else { throw OtpParseError.invalidParameters }
        return entry
    }
    func browserDialect(_ columns: [String]) -> String? { BrowserCsvPolicy().dialect(columns: columns) }
    func browserHeader(_ dialect: String) -> [String] { BrowserCsvPolicy().header(dialect: dialect) }
    func browserCommonEdit(_ columns: [String]) -> Bool { BrowserCsvPolicy().commonEdit(columns: columns) }
    private func bytes(_ data: Data) -> KotlinByteArray {
        let out = KotlinByteArray(size: Int32(data.count))
        for (i, byte) in data.enumerated() { out.set(index: Int32(i), value: Int8(bitPattern: byte)) }
        return out
    }
    private func array(_ data: KotlinByteArray) -> [UInt8] {
        (0..<Int(data.size)).map { UInt8(bitPattern: data.get(index: Int32($0))) }
    }
    private func clear(_ data: KotlinByteArray) {
        for i in 0..<data.size { data.set(index: i, value: 0) }
    }
    private func adopt(_ value: PortableOtp) throws -> OtpUri {
        guard let kind = EntryKind(rawValue: value.kind.name),
              let algorithm = OtpHashAlgorithm(rawValue: value.algorithm.name) else { throw OtpParseError.invalidParameters }
        let seed = value.secretBytesSnapshot(); defer { clear(seed) }
        return OtpUri(kind: kind, secret: array(seed), period: Int(value.period), digits: Int(value.digits),
                      counter: value.counter, issuer: value.issuer, label: value.label, algorithm: algorithm, tags: value.tags)
    }
    func otpUri(_ entry: Entry) -> String? {
        guard let kind = entry.kind, kind.isOtp, let secret = entry.secretBytes else { return nil }
        let seed = bytes(Data(secret)); defer { clear(seed) }
        return ProvisioningCodec.shared.encode(kind: kind.rawValue, seed: seed, period: Int32(entry.period), digits: Int32(entry.digits),
            counter: entry.counter, issuer: entry.issuer, label: entry.label, algorithm: entry.algorithm.rawValue, tags: entry.tags)
    }
    func otp(_ input: String) throws -> OtpUri {
        let result = codec.otp(input: input)
        guard let value = result.value else { throw OtpParseError(rawValue: result.error ?? "INVALID_URI") ?? .invalidUri }
        defer { value.destroy() }
        return try adopt(value)
    }
    func csv(_ data: Data, thunderbird: Bool) throws -> InterchangeCsvTable {
        guard data.count <= 4 * 1024 * 1024 else { throw PasswordCredentialError.tooLarge }
        let input = bytes(data); defer { clear(input) }
        let result = codec.csv(bytes: input, thunderbird: thunderbird)
        guard result.error == nil else {
            if thunderbird { throw EmailCredentialError.invalidThunderbirdCsv }
            throw PasswordCredentialError.invalidCsv
        }
        return InterchangeCsvTable(columns: result.columns, rows: result.rows.map { $0.fields })
    }
    func exportCsv(columns: [String], rows: [[String]]) throws -> Data {
        guard let encoded = codec.exportCsv(columns: columns, rows: rows.map { CsvRecord(fields: $0) }) else {
            throw PasswordCredentialError.tooLarge
        }
        defer { clear(encoded) }
        return Data(array(encoded))
    }
}
