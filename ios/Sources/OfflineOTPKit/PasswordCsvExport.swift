import Foundation

/// Transitional browser export type vocabulary and admission helpers only.
/// Kotlin owns complete entry creation/editing and CSV serialization.
///
/// Mirrors `PasswordCsvExport.kt` in `:core`, so the three clients agree on which entries may leave
/// as a browser CSV and what an edit may change. The browser import keeps every source column
/// precisely so an entry can be written back out in the file's own dialect; anything whose columns
/// no browser writes (a LinSCP session, a legacy Thunderbird row) is refused rather than flattened.
public enum PasswordCsvExport {

    /// Same common-form contract as the JVM core; unusual aliases must not be overwritten.
    public static func supportsCommonEdit(_ entry: Entry, interchange: InterchangeAdapter) -> Bool {
        guard entry.kind == .password, let fields = try? entry.passwordFields() else { return false }
        return interchange.browserCommonEdit(fields.items.map { $0.name })
    }

    /// The browser whose header a stored column set belongs to.
    public enum Dialect: String, CaseIterable {
        case chrome = "CHROME"
        case firefox = "FIREFOX"
        case safari = "SAFARI"

        public var browserName: String {
            switch self {
            case .chrome: return "Chrome"
            case .firefox: return "Firefox"
            case .safari: return "Safari"
            }
        }
    }

    /// Whether an entry can be written as a browser CSV at all.
    public enum Support: Equatable {
        case exportable(Dialect)
        case foreign
        case notPassword
    }

    /// The editable fields, in the vocabulary every browser shares.
    public static let fieldURL = "url"
    public static let fieldUsername = "username"
    public static let fieldPassword = "password"

    public static func support(_ entry: Entry, interchange: InterchangeAdapter) -> Support {
        guard entry.kind == .password else { return .notPassword }
        guard let fields = try? entry.passwordFields() else { return .foreign }
        return support(fields, interchange: interchange)
    }

    public static func support(_ fields: PasswordMaterial.Fields, interchange: InterchangeAdapter) -> Support {
        guard let name = interchange.browserDialect(fields.items.map { $0.name }),
              let dialect = Dialect(rawValue: name) else { return .foreign }
        return .exportable(dialect)
    }

    /// The dialect the whole selection agrees on, else `fallback` — the rule the desktop client uses
    /// so one selection always produces one file.
    public static func agreedDialect(_ entries: [Entry], fallback: Dialect = .firefox, interchange: InterchangeAdapter) -> Dialect {
        let dialects = entries.compactMap { entry -> Dialect? in
            if case let .exportable(dialect) = support(entry, interchange: interchange) { return dialect }
            return nil
        }
        guard let only = dialects.first, dialects.allSatisfy({ $0 == only }) else { return fallback }
        return only
    }

}
