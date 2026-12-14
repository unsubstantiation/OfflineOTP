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

/// The list order, with the same five choices and the same stored values as `Constants.SortMode`.
///
/// The stored value is the enum name (`"LAST_USED"`), because the desktop client writes
/// `ui_sort_mode` as `SortMode.name` into its client settings file and this client reads and writes
/// the same key in its own settings file.
public enum SortMode: String, CaseIterable, Equatable {
    case unsorted = "UNSORTED"
    case issuer = "ISSUER"
    case label = "LABEL"
    case lastUsed = "LAST_USED"
    case mostUsed = "MOST_USED"

    /// The settings key, matching `VaultController.SORT_MODE_KEY`. Never written into `secrets.dat`.
    public static let settingsKey = "ui_sort_mode"

    public var title: String {
        switch self {
        case .unsorted: return "Unsorted"
        case .issuer: return "Issuer"
        case .label: return "Account"
        case .lastUsed: return "Last used"
        case .mostUsed: return "Most used"
        }
    }

    /// A missing or unknown stored value falls back to the vault order instead of failing a read,
    /// exactly as the desktop client's `savedSortMode` does.
    public static func stored(_ value: String?) -> SortMode {
        guard let value, let mode = SortMode(rawValue: value) else { return .unsorted }
        return mode
    }
}

/// The entry fields a search looks at, spelled as `Constants.SearchIncludes` spells them.
public enum SearchInclude: String, CaseIterable, Equatable {
    case label = "LABEL"
    case issuer = "ISSUER"
}

/// Everything that decides which entries a tab shows and in what order.
///
/// One value instead of separate parameters threaded through the view, so the store can hand the same
/// query to the projection on every render and a test can build one directly.
public struct EntryListQuery: Equatable {
    /// The selected tab; nil means every category (used by tests, not by the tab strip).
    public var category: EntryCategory?
    public var text: String
    public var includes: Set<SearchInclude>
    public var sortMode: SortMode

    public init(category: EntryCategory? = nil, text: String = "",
                includes: Set<SearchInclude> = Set(SearchInclude.allCases),
                sortMode: SortMode = .unsorted) {
        self.category = category
        self.text = text
        self.includes = includes
        self.sortMode = sortMode
    }

    /// Manual drag/move reordering is only valid in the unsorted, unfiltered view (`EntryListPresentation.canDrag`).
    public var canReorder: Bool {
        sortMode == .unsorted && text.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty
    }
}
