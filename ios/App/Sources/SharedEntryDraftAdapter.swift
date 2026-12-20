import Foundation
import OfflineOTPKit
import OfflineOTPPresentation

/// Temporary model conversion and artwork lookup only. Kotlin owns form interpretation,
/// validation, payload framing, field assembly and metadata preservation. Never fall back to
/// the legacy Swift builder when the shared engine refuses an operation.
enum SharedEntryDraftAdapter {
    static var offerableKinds: [EntryKind] { EntryDraftCodec().offerableKinds().compactMap(EntryKind.init(rawValue:)) }

    static func email(account: EmailMaterial.Account,
                      now: Int64 = EntryUsage.nowMillis()) throws -> Entry {
        try entry(EntryDraftCodec().email(accountJson: JSONValue.object(account.account).compact(),
            identitiesJson: JSONValue.array(account.identities.map { .object($0) }).compact(), thumbnail: ThumbnailCatalog.shared.resolveName(issuer: account.address), now: now))
    }

    static func submit(existing: Entry?, kind: String, fields: [String: String], thumbnail: String,
                       now: Int64 = EntryUsage.nowMillis()) throws -> Entry {
        let resolved: String
        if ThumbnailCatalog.shared.names.contains(thumbnail) {
            resolved = thumbnail
        } else if kind == "SSH_KEY" {
            resolved = ThumbnailCatalog.shared.resolveName(issuer: (fields["issuer"] ?? "").isEmpty ? (fields["label"] ?? "") : (fields["issuer"] ?? ""))
        } else {
            resolved = ThumbnailCatalog.shared.resolveName(issuer: fields["issuer"] ?? "")
        }
        return try entry(EntryDraftCodec().submit(existingDocument: existing.map { try SharedEntryDocumentAdapter().encode([$0]) },
            kind: kind, fields: fields, thumbnail: resolved,
            existingDefaultThumbnail: existing.map { ThumbnailCatalog.shared.resolveName(issuer: $0.issuer) } ?? "",
            validThumbnailOverride: ThumbnailCatalog.shared.names.contains(thumbnail) ? thumbnail : nil,
            preserveCustomThumbnail: existing.map { ThumbnailCatalog.shared.names.contains($0.thumbnail) } ?? false, now: now))
    }

    static func create(kind: EntryKind, issuer: String, label: String, hiddenLabel: String = "", secret: String = "",
                       digits: String = "6", timing: String = "30", algorithm: EntryRecordAlgorithm = .sha1,
                       pin: String = "", publicKey: String = "", privateKey: String = "",
                       sshHost: String = "", sshPortText: String = "", sshUsername: String = "", sshPassword: String = "",
                       thumbnailName: String? = nil, newEntry: Bool = false,
                       now: Int64 = EntryUsage.nowMillis()) throws -> Entry {
        let thumbnail: String
        if let name = thumbnailName, !name.isEmpty, ThumbnailCatalog.shared.names.contains(name) {
            thumbnail = name
        } else if kind == .sshKey {
            thumbnail = ThumbnailCatalog.shared.resolveName(issuer: issuer.isEmpty ? label : issuer)
        } else {
            thumbnail = ThumbnailCatalog.shared.resolveName(issuer: issuer)
        }
        let result = EntryDraftCodec().create(kind: kind.rawValue, fields: [
            "issuer": issuer, "label": label, "hiddenLabel": hiddenLabel, "secret": secret,
            "digits": digits, "timing": timing, "algorithm": algorithm.rawValue, "pin": pin,
            "publicKey": publicKey, "privateKey": privateKey, "sshHost": sshHost, "sshPort": sshPortText,
            "sshUsername": sshUsername, "sshPassword": sshPassword
        ], thumbnail: thumbnail, newEntry: newEntry, now: now)
        return try entry(result)
    }

    static func preservingMetadata(of existing: Entry, in replacement: Entry,
                                   overrideThumbnail: String? = nil) throws -> Entry {
        let documents = SharedEntryDocumentAdapter()
        let validOverride = overrideThumbnail.flatMap { ThumbnailCatalog.shared.names.contains($0) ? $0 : nil }
        return try entry(EntryDraftCodec().preservingMetadata(
            existing: documents.encode([existing]), replacement: documents.encode([replacement]),
            existingDefaultThumbnail: ThumbnailCatalog.shared.resolveName(issuer: existing.issuer),
            overrideThumbnail: validOverride,
            preserveCustomThumbnail: (overrideThumbnail == nil || overrideThumbnail?.isEmpty == true)
                && ThumbnailCatalog.shared.names.contains(existing.thumbnail)))
    }

    private static func entry(_ result: EntryDraftResult) throws -> Entry {
        if let error = result.error {
            switch error.name {
            case "KIND_NOT_OFFERABLE": throw EntryDraftError.kindNotOfferable
            case "INVALID_SECRET": throw EntryDraftError.invalidSecret
            case "DIGITS_NOT_A_NUMBER": throw EntryDraftError.digitsNotANumber
            case "PERIOD_NOT_A_NUMBER": throw EntryDraftError.periodNotANumber
            case "COUNTER_NOT_A_NUMBER": throw EntryDraftError.counterNotANumber
            case "TITLE_REQUIRED": throw EntryDraftError.titleRequired
            case "SSH_KEY_REQUIRED": throw EntryDraftError.sshKeyRequired
            case "INVALID_SSH_PORT": throw EntryDraftError.invalidSshPort
            case "INVALID_SSH_CONNECTION": throw EntryDraftError.invalidSshConnection
            default: throw EntryError.invalidParameters
            }
        }
        guard let json = result.json, let decoded = try SharedEntryDocumentAdapter().decode(json).first else {
            throw EntryError.invalidParameters
        }
        return decoded
    }
}
