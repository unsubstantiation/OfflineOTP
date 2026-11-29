import Foundation

/// Transitional export vocabulary only. Kotlin owns admission and selection consensus.
public enum PasswordCsvExport {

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

}
