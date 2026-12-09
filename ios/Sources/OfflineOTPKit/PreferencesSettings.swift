import Foundation

/// Temporary settings-port vocabulary and key names. Interchange policy lives in Kotlin.
public enum PreferencesExport {

    public static let format = "offlineotp.preferences"
    public static let version = 1

    public static let platformAndroid = "android"
    public static let platformDesktop = "desktop"
    public static let platformIos = "ios"

    public static let maxBytes = 512 * 1024
    public static let maxKeys = 512
    public static let maxStringChars = 64 * 1024
    public static let maxSetValues = 256

    public enum Kind: String {
        case boolean = "BOOLEAN"
        case integer = "INTEGER"
        case string = "STRING"
        case stringSet = "STRING_SET"
        case secret = "SECRET"
        case deviceBound = "DEVICE_BOUND"
    }

    public struct Setting: Equatable {
        public let key: String
        public let kind: Kind

        public init(key: String, kind: Kind) {
            self.key = key
            self.kind = kind
        }
    }

    /// Mirrors `SortMode.settingsKey` and the desktop client's `PreferencesExport.UI_SORT_MODE`.
    public static let sortModeKey = "ui_sort_mode"
    /// Mirrors `VaultStore.inactivitySettingKey`.
    public static let inactivityLockKey = "ui_inactivity_lock_seconds"
    /// Mirrors `VaultStore.cardLayoutSettingKey` and `PreferencesExport.UI_CARD_LAYOUT`.
    public static let cardLayoutKey = "ui_card_layout"
    /// Mirrors `VaultStore.labelDisplaySettingKey` and `PreferencesExport.UI_LABEL_DISPLAY`.
    public static let labelDisplayKey = "ui_label_display"
    /// Mirrors `VaultStore.labelSizeSpSettingKey` and `PreferencesExport.UI_LABEL_SIZE_SP`.
    public static let labelSizeSpKey = "ui_label_size_sp"
    /// Mirrors `VaultStore.tagFunctionalitySettingKey` and `PreferencesExport.UI_TAG_FUNCTIONALITY`.
    public static let tagFunctionalityKey = "ui_tag_functionality"
    /// Mirrors `VaultStore.hideIssuerSettingKey`.
    public static let hideIssuerKey = "ui_hide_issuer"
    /// Mirrors `VaultStore.showPrevTokenSettingKey` and `PreferencesExport.UI_SHOW_PREV_TOKEN`.
    public static let showPrevTokenKey = "ui_show_prev_token"
    /// Mirrors `VaultStore.showIndividualTimeoutsSettingKey` and `PreferencesExport.UI_SHOW_INDIVIDUAL_TIMEOUTS`.
    public static let showIndividualTimeoutsKey = "ui_show_individual_timeouts"
    /// Mirrors `VaultStore.hideGlobalTimeoutSettingKey` and `PreferencesExport.UI_HIDE_GLOBAL_TIMEOUT`.
    public static let hideGlobalTimeoutKey = "ui_hide_global_timeout"
    /// Mirrors `VaultStore.showThumbnailsSettingKey` and `PreferencesExport.UI_SHOW_THUMBNAILS`.
    public static let showThumbnailsKey = "ui_show_thumbnails"
    /// Mirrors `VaultStore.thumbnailSizeDpSettingKey` and `PreferencesExport.UI_THUMBNAIL_SIZE_DP`.
    public static let thumbnailSizeDpKey = "ui_thumbnail_size_dp"
    /// Mirrors `VaultStore.highlightTokenSettingKey` and `PreferencesExport.UI_HIGHLIGHT_TOKEN`.
    public static let highlightTokenKey = "ui_highlight_token"
    /// Mirrors `VaultStore.tapSingleSettingKey` and `PreferencesExport.UI_TAP_SINGLE`.
    public static let tapSingleKey = "ui_tap_single"
    /// Mirrors `VaultStore.tapDoubleSettingKey` and `PreferencesExport.UI_TAP_DOUBLE`.
    public static let tapDoubleKey = "ui_tap_double"
    /// Mirrors `VaultStore.tapToRevealTimeoutSettingKey` and `PreferencesExport.UI_TAP_TO_REVEAL_TIMEOUT`.
    public static let tapToRevealTimeoutKey = "ui_tap_to_reveal_timeout"
    /// Mirrors `VaultStore.focusSearchOnStartSettingKey` and `PreferencesExport.UI_FOCUS_SEARCH_ON_START`.
    public static let focusSearchOnStartKey = "ui_focus_search_on_start"
    /// Mirrors `VaultStore.relockBackgroundSettingKey` and `PreferencesExport.UI_RELOCK_BACKGROUND`.
    public static let relockBackgroundKey = "ui_relock_background"
    /// Mirrors `VaultStore.backupAppendDateTimeSettingKey` and `PreferencesExport.UI_BACKUP_APPEND_DATE_TIME`.
    public static let backupAppendDateTimeKey = "ui_backup_append_date_time"
    /// Mirrors `VaultStore.splitGroupSizeSettingKey` and `PreferencesExport.UI_SPLIT_GROUP_SIZE`.
    public static let splitGroupSizeKey = "ui_split_group_size"
    /// Mirrors `VaultStore.searchIncludesSettingKey` and `PreferencesExport.UI_SEARCH_INCLUDES`.
    public static let searchIncludesKey = "ui_search_includes"
    /// Mirrors `VaultStore.selectedTagsSettingKey` and `PreferencesExport.UI_SELECTED_TAGS`.
    public static let selectedTagsKey = "ui_selected_tags"
    /// Mirrors `VaultStore.untaggedSelectedSettingKey` and `PreferencesExport.UI_UNTAGGED_SELECTED`.
    public static let untaggedSelectedKey = "ui_untagged_selected"
    /// Mirrors `VaultStore.biometricSettingKey`; device-bound, listed so the reason is visible.
    public static let quickUnlockKey = "biometric_unlock"
    /// Mirrors `VaultStore.usedTokensShownSettingKey`; one-install dialog acknowledgement.
    public static let usedTokensShownKey = "ui_used_tokens_shown"
    /// Mirrors `VaultStore.themeSettingKey` and the desktop client's `PreferencesExport.UI_THEME`;
    /// the shared Compose theme's appearance (`system`, `light`, `dark`, `black`).
    public static let themeKey = "ui_theme"

    /// One typed preference value. `customStringConvertible` never prints a value.
    public enum Value: Equatable, CustomStringConvertible {
        case boolean(Bool)
        case integer(Int)
        case text(String)
        case textSet([String])

        public var description: String {
            switch self {
            case .boolean(let value): return "boolean(\(value))"
            case .integer(let value): return "integer(\(value))"
            case .text(let value): return "text(\(value.count) chars)"
            case .textSet(let values): return "textSet(\(values.count) values)"
            }
        }
    }

    /// The platform side of the exchange: a flat key/value store, plus how to store the two kinds.
    public protocol SettingsPort {
        func storedKeys() -> Set<String>
        func read(_ key: String) -> Value?
        func write(_ key: String, _ value: Value)
    }

    /// Native persistent stores commit a validated import in one operation and report IO failure.
    public protocol AtomicSettingsPort: SettingsPort {
        func writeBatch(_ values: [String: Value]) throws
    }

    public struct Export {
        public init(bytes: Data, keysWritten: Int, skipped: [String], includesSecrets: Bool) { self.bytes = bytes; self.keysWritten = keysWritten; self.skipped = skipped; self.includesSecrets = includesSecrets }
        public let bytes: Data
        public let keysWritten: Int
        public let skipped: [String]
        /// Always false on this client: it stores no backup password to carry.
        public let includesSecrets: Bool
    }

    public struct Import {
        public init(applied: Int, unknownKeys: [String], refusedKeys: [String], includesSecrets: Bool) { self.applied = applied; self.unknownKeys = unknownKeys; self.refusedKeys = refusedKeys; self.includesSecrets = includesSecrets }
        public let applied: Int
        public let unknownKeys: [String]
        public let refusedKeys: [String]
        public let includesSecrets: Bool
    }

    public enum PreferencesError: Error, Equatable, CustomStringConvertible {
        case invalidSize
        case invalidEncoding
        case invalidDocument
        case unsupportedVersion
        case missingSettings
        case tooManyKeys
        case typeMismatch(String)
        case wrongPlatform(source: String, target: String)

        public var description: String {
            switch self {
            case .invalidSize: return "the file is empty or too large"
            case .invalidEncoding: return "the file is not UTF-8"
            case .invalidDocument: return "the file is not a preferences document"
            case .unsupportedVersion: return "the file was written by an unsupported version"
            case .missingSettings: return "the file has no settings"
            case .tooManyKeys: return "the file has too many settings"
            case .typeMismatch(let key): return "\(key) has the wrong type"
            case .wrongPlatform(let source, let target):
                return "preferences for \(source) cannot be applied to \(target)"
            }
        }
    }

}
