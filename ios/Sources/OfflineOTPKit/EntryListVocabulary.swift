import Foundation

/// Vocabulary and immutable query values for the shared list projection.
public enum EntryCategory: String, CaseIterable, Equatable {
    case otp = "OTP"
    case notes = "NOTES"
    case sshKeys = "SSH_KEYS"
    case passwords = "PASSWORDS"
    case emails = "EMAILS"

    /// The tab that shows `entry`. A kind this build does not know falls under OTP rather than
    /// disappearing: the tab strip must never be a filter that hides vault data.
    public static func of(_ entry: Entry) -> EntryCategory {
        guard let kind = entry.kind else { return .otp }
        switch kind {
        case .email: return .emails
        case .password, .passwordArchive: return .passwords
        case .note: return .notes
        case .sshKey: return .sshKeys
        case .totp, .hotp, .motp, .steam: return .otp
        }
    }

    /// The tab title the other clients show (Android's `tab_*` strings, desktop's `categoryTitle`).
    public var title: String {
        switch self {
        case .otp: return "OTP"
        case .notes: return "Notes"
        case .sshKeys: return "Keys"
        case .passwords: return "Passwords"
        case .emails: return "Email"
        }
    }
}

/// The entry fields a search looks at, spelled as `Constants.SearchIncludes` spells them.
public enum SearchInclude: String, CaseIterable, Equatable {
    case label = "LABEL"
    case issuer = "ISSUER"
}

/// Everything that decides which entries a tab shows.
///
/// It deliberately answers nothing about *moving* a row: that rule is Kotlin's
/// (`EntryMovePolicy.canMove` / `EntryMovePolicy.answer` in `:shared-domain`, reached through
/// `SharedEntryListAdapter`), so this library carries no second copy of the gate that could drift
/// from the desktop's and the phone's.
///
/// One value instead of separate parameters threaded through the view, so the store can hand the same
/// query to the projection on every render and a test can build one directly.
public struct EntryListQuery: Equatable {
    /// The selected tab; nil means every category (used by tests, not by the tab strip).
    public var category: EntryCategory?
    public var text: String
    public var includes: Set<SearchInclude>

    public init(category: EntryCategory? = nil, text: String = "",
                includes: Set<SearchInclude> = Set(SearchInclude.allCases)) {
        self.category = category
        self.text = text
        self.includes = includes
    }
}
