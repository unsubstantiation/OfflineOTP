import Foundation

/// Why a Google Authenticator export was refused. The names are `MigrationError`'s in `:core`, so the
/// same code is rejected for the same reason on every client.
public enum MigrationError: String, Error, Equatable {
    case invalidURI = "INVALID_URI"
    case tooLarge = "TOO_LARGE"
    case invalidData = "INVALID_DATA"
    case unsupported = "UNSUPPORTED"

    /// A sentence for the screen. Like the URI parser's, it never repeats the payload back: a
    /// migration code carries seeds for every account in the export.
    public var message: String {
        // Android shows the "unsupported" sentence for `UNSUPPORTED` and the plain invalid one for
        // every other refusal, oversized payloads included; the ceiling itself is never shown.
        switch self {
        case .unsupported:
            return MigrationWording.unsupported
        case .invalidURI, .tooLarge, .invalidData:
            return MigrationWording.invalid
        }
    }
}

/// One account inside a Google Authenticator export — the metadata `ValidatedOtp` carries on the JVM.
///
/// Seeds are value types here rather than owned buffers. The JVM clients zero a seed as soon as an
/// entry has copied it, because the same array can be freed while the process lives on; Swift arrays
/// are copied on write and released deterministically, so the copy that reaches `Entry` is the only
/// one that outlives the parse.
public struct MigrationAccount: Equatable {
    public init(kind: EntryKind, secret: [UInt8], digits: Int, algorithm: OtpHashAlgorithm,
                counter: Int64, issuer: String, label: String) {
        self.kind = kind; self.secret = secret; self.digits = digits; self.algorithm = algorithm
        self.counter = counter; self.issuer = issuer; self.label = label
    }

    public let kind: EntryKind
    public let secret: [UInt8]
    public let digits: Int
    public let algorithm: OtpHashAlgorithm
    public let counter: Int64
    public let issuer: String
    public let label: String

}

/// One QR code of a Google Authenticator export: the batch it belongs to and the accounts it carries.
public struct MigrationPayload: Equatable {
    public init(version: Int, batchSize: Int, batchIndex: Int, batchId: Int, accounts: [MigrationAccount]) {
        self.version = version; self.batchSize = batchSize; self.batchIndex = batchIndex
        self.batchId = batchId; self.accounts = accounts
    }

    public let version: Int
    public let batchSize: Int
    public let batchIndex: Int
    public let batchId: Int
    public let accounts: [MigrationAccount]

    public var count: Int { accounts.count }

}

/// What happened to one code of a multi-code export.
public enum MigrationBatchStatus: Equatable {
    case added
    case complete
    case duplicate
    case differentExport
    case tooMany
    /// The vault locked, or the sheet closed, while the export was open; nothing was kept.
    case stale
}

/// Holds the codes of one export until every one has been scanned, so a half-scanned export can never
/// be half-imported — the rule `MigrationBatchCollector` enforces on the JVM.
///
/// Kotlin admits batches; this temporary owner only holds native account DTOs in code order.
/// A collector belongs to one unlocked session: `generation` is the vault's unlock counter, so a code
/// that arrives after the vault locked and was reopened is refused rather than completing an export
/// whose other half was scanned against a vault the user no longer has open.
public struct MigrationBatchCollector {
    public let generation: Int
    private var parts: [Int: MigrationPayload] = [:]
    private let authority: MigrationBatchAuthority
    public init(generation: Int, authority: MigrationBatchAuthority) {
        self.generation = generation
        self.authority = authority
    }

    public var received: Int { authority.received }
    public var expected: Int { authority.expected }
    public var isOpen: Bool { authority.isOpen }

    /// Adds one code. The payload is consumed either way: a rejection ends the import rather than
    /// leaving a partly-collected export behind.
    public mutating func add(_ payload: MigrationPayload, generation current: Int,
                             sessionReady: Bool) -> MigrationBatchStatus {
        let status = authority.add(payload, generation: current, sessionReady: sessionReady)
        switch status {
        case .added, .complete: parts[payload.batchIndex] = payload
        case .stale, .tooMany: cancel()
        default: break
        }
        return status
    }

    /// Every account, in code order, exactly once — or nil when the export is not complete yet.
    public mutating func takeAccounts(generation current: Int, sessionReady: Bool)
        -> [MigrationAccount]? {
        guard authority.take(generation: current, sessionReady: sessionReady) else { cancel(); return nil }
        let ordered = parts.keys.sorted().compactMap { parts[$0] }.flatMap { $0.accounts }
        cancel()
        return ordered
    }

    public mutating func cancel() {
        authority.cancel()
        parts.removeAll()
    }
}

/// The sentences the import uses, kept together so the wording can be compared with Android's
/// strings instead of being retyped in a view.
public enum MigrationWording {
    public static let title = "Google Authenticator import"
    public static let duplicateNotice =
        "Only import an export you trust. Accounts with matching OTP settings, names, and issuers "
        + "will be skipped. Other accounts with an existing issuer will be added if you continue."
    public static let invalid =
        "Invalid Google Authenticator export. No accounts from this code were imported."
    public static let unsupported =
        "This export contains an unsupported version, field, account type, algorithm, or digit "
        + "count. No accounts from this code were imported."
    public static let expectedQR = "Choose another QR code from the same Google Authenticator export."
    public static let alreadyScanned = "This export QR code was already scanned."
    public static let wrongBatch = "This code belongs to a different export. Choose a code from the "
        + "original export."
    public static let tooMany = "This export has more accounts than the vault can import."
    public static let unnamed = "Unnamed account"
    public static let saveFailed = "Could not save the imported accounts. Check the vault and try "
        + "again."

    public static func progress(received: Int, expected: Int) -> String {
        "Scanned \(received) of \(expected) QR codes. Scan or choose the next code from the same "
            + "export."
    }

    public static func confirm(count: Int) -> String {
        "Import \(count) accounts from this export?"
    }

    public static func finished(added: Int, skipped: Int) -> String {
        "Imported \(added) accounts; skipped \(skipped) identical accounts."
    }

    public static func more(_ count: Int) -> String {
        "and \(count) more"
    }

    /// The confirmation body: how many accounts, what they are called, and the warning Android shows
    /// before any of them is written. Names are only ever the issuer and the label — a seed is never
    /// rendered — and they are stripped of control and format characters first, so a crafted export
    /// cannot use the preview to rewrite the text around it.
    public static func preview(_ entries: [Entry]) -> String {
        var names: [String] = entries.prefix(previewNames).map { entry in
            let parts = [clean(entry.issuer), clean(entry.label)].filter { !$0.isEmpty }
            return parts.isEmpty ? unnamed : parts.joined(separator: " — ")
        }
        if entries.count > names.count { names.append(more(entries.count - names.count)) }
        return confirm(count: entries.count) + "\n\n" + names.joined(separator: "\n") + "\n\n"
            + duplicateNotice
    }

    /// How many names the confirmation lists before it counts the rest.
    public static let previewNames = 12
    /// The longest name the confirmation shows; Android's `take(100)`.
    public static let previewNameChars = 100

    private static func clean(_ value: String) -> String {
        let kept = value.unicodeScalars.filter { scalar in
            !CharacterSet.controlCharacters.contains(scalar)
                && scalar.properties.generalCategory != .format
        }
        return String(String.UnicodeScalarView(kept)).trimmingCharacters(in: .whitespacesAndNewlines)
            .prefix(previewNameChars).description
    }

    /// The sentence a rejected code shows, from the status the collector returned. A stale code is
    /// dismissed without a message, as Android does: the import is over either way.
    public static func message(for status: MigrationBatchStatus) -> String {
        switch status {
        case .duplicate: return alreadyScanned
        case .differentExport: return wrongBatch
        case .tooMany: return tooMany
        case .added, .complete, .stale: return ""
        }
    }
}
