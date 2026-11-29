import Foundation
import OfflineOTPKit
import OfflineOTPPresentation

/// Value conversion only; Kotlin owns record patches, usage, import stamping and HOTP counter policy.
/// VaultStore still commits the candidate before changing live state or releasing clipboard text.
enum SharedEntryMutationAdapter {
    static func recordUse(_ entry: Entry, now: Int64, advanceHotp: Bool = false) throws -> Entry {
        let documents = SharedEntryDocumentAdapter()
        let result = EntryMutationCodec().recordUse(document: try documents.encode([entry]), now: now, advanceHotp: advanceHotp)
        return try decode(result, documents: documents)
    }
    static func markImported(_ entry: Entry, now: Int64) throws -> Entry {
        let documents = SharedEntryDocumentAdapter()
        let result = EntryMutationCodec().markImported(document: try documents.encode([entry]), now: now)
        return try decode(result, documents: documents)
    }
    static func replacing(_ entry: Entry, with replacement: Entry) throws -> Entry {
        let documents = SharedEntryDocumentAdapter()
        return try decode(EntryMutationCodec().replacing(document: documents.encode([entry]),
            replacement: documents.encode([replacement])), documents: documents)
    }
    static func setTags(_ entry: Entry, tags: [String]) throws -> Entry {
        let documents = SharedEntryDocumentAdapter()
        return try decode(EntryMutationCodec().setTags(document: documents.encode([entry]), tags: tags), documents: documents)
    }
    static func setThumbnail(_ entry: Entry, name: String) throws -> Entry {
        guard name.isEmpty || ThumbnailCatalog.names.contains(name) else { throw EntryError.invalidParameters }
        let resolved = name.isEmpty ? ThumbnailCatalog.resolveName(entry.issuer) : name
        let documents = SharedEntryDocumentAdapter()
        return try decode(EntryMutationCodec().setThumbnail(document: documents.encode([entry]), resolvedName: resolved), documents: documents)
    }
    static func setDetailsVisible(_ entry: Entry, visible: Bool) throws -> Entry {
        let documents = SharedEntryDocumentAdapter()
        return try decode(EntryMutationCodec().setDetailsVisible(document: documents.encode([entry]), visible: visible), documents: documents)
    }
    private static func decode(_ result: EntryMutationResult, documents: SharedEntryDocumentAdapter) throws -> Entry {
        guard result.error == nil, let json = result.json, let entry = try documents.decode(json).first else {
            throw EntryError.invalidParameters
        }
        return entry
    }
}
