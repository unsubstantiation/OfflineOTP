import Foundation
import OfflineOTPKit
import OfflineOTPPresentation

/// Temporary legacy-model conversion and artwork lookup. Kotlin owns complete record assembly.
enum SharedPasswordEntryAdapter {
    static func create(issuer: String = "", url: String = "", username: String = "", password: String,
                       note: String = "", thumbnail: String = "", now: Int64) throws -> Entry {
        guard thumbnail.isEmpty || ThumbnailCatalog.shared.names.contains(thumbnail) else { throw EntryError.invalidParameters }
        let seed = CredentialPresentationCodec().passwordArtworkSeed(issuer: issuer, url: url, username: username)
        return try entry(PasswordEntryCodec().create(issuer: issuer, url: url, username: username,
            password: password, note: note,
            thumbnail: thumbnail.isEmpty ? ThumbnailCatalog.shared.resolveName(issuer: seed) : thumbnail, now: now))
    }
    static func edit(_ source: Entry, draft: [String: String], thumbnail: String) throws -> Entry {
        let selected = thumbnail.isEmpty ? source.thumbnail : thumbnail
        let resolved = ThumbnailCatalog.shared.names.contains(selected) ? selected : nil
        let candidate = try entry(PasswordEntryCodec().edit(document: SharedEntryDocumentAdapter().encode([source]),
            draft: draft, thumbnail: resolved))
        // Reset uses the edited issuer, not the original issuer's artwork.
        if selected.isEmpty { return try SharedEntryMutationAdapter.setThumbnail(candidate, name: "") }
        return candidate
    }
    static func importFile(filename: String, data: Data, mode: PasswordImport.Mode,
                           now: Int64 = EntryUsage.nowMillis()) throws -> [Entry] {
        guard !data.isEmpty, data.count <= 4 * 1024 * 1024 else { throw EntryError.invalidParameters }
        let bytes = KotlinByteArray(size: Int32(data.count))
        for (index, byte) in data.enumerated() { bytes.set(index: Int32(index), value: Int8(bitPattern: byte)) }
        defer { for index in 0..<bytes.size { bytes.set(index: index, value: 0) } }
        let result = PasswordEntryCodec().importFile(filename: filename, bytes: bytes, archive: mode == .archive, now: now)
        guard result.error == nil, let json = result.json else { throw EntryError.invalidParameters }
        let entries = try SharedEntryDocumentAdapter().decode(json)
        if mode == .archive { return entries }
        return try entries.map { try SharedEntryMutationAdapter.setThumbnail($0, name: "") }
    }
    static func exportCsv(entries: [Entry], dialect: PasswordCsvExport.Dialect) throws -> Data {
        guard let bytes = PasswordEntryCodec().exportCsv(document: try SharedEntryDocumentAdapter().encode(entries),
            dialect: dialect.rawValue) else { throw EntryError.invalidParameters }
        defer { for index in 0..<bytes.size { bytes.set(index: index, value: 0) } }
        return Data((0..<Int(bytes.size)).map { UInt8(bitPattern: bytes.get(index: Int32($0))) })
    }
    private static func entry(_ result: PasswordEntryResult) throws -> Entry {
        guard result.error == nil, let json = result.json,
              let entry = try SharedEntryDocumentAdapter().decode(json).first else { throw EntryError.invalidParameters }
        return entry
    }
}

extension SharedPasswordEntryAdapter {
    static func supportsCommonEdit(_ entry: Entry) -> Bool {
        guard let json = try? SharedEntryDocumentAdapter().encode([entry]) else { return false }
        return CredentialPresentationCodec().browserCommonEdit(document: json)
    }
    static func browserClassification(_ entry: Entry) -> String {
        guard let json = try? SharedEntryDocumentAdapter().encode([entry]) else { return "FOREIGN" }
        return CredentialPresentationCodec().browserSupport(document: json)
    }
    static func support(_ entry: Entry) -> PasswordCsvExport.Support {
        let value = browserClassification(entry)
        if value == "NOT_PASSWORD" { return .notPassword }
        return PasswordCsvExport.Dialect(rawValue: value).map { .exportable($0) } ?? .foreign
    }
    static func agreedDialect(_ entries: [Entry]) -> PasswordCsvExport.Dialect {
        guard let json = try? SharedEntryDocumentAdapter().encode(entries) else { return .firefox }
        return PasswordCsvExport.Dialect(rawValue: CredentialPresentationCodec().agreedDialect(document: json, fallback: "FIREFOX")) ?? .firefox
    }
}
