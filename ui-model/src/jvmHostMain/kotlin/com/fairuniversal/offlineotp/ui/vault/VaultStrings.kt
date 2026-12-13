package com.fairuniversal.offlineotp.ui.vault

import com.fairuniversal.offlineotp.Utilities.Constants
import com.fairuniversal.offlineotp.ui.portable.PortableCardText
import com.fairuniversal.offlineotp.ui.portable.PortableVaultWording
import com.fairuniversal.offlineotp.ui.portable.VaultCountLabel
import com.fairuniversal.offlineotp.View.EntryListPresentation

/**
 * User-facing wording for the shared vault screen.
 *
 * The Compose UI owns no resource bundle of its own: Android already ships thirty translated
 * `values-*` lists and the desktop client is English-only. Hosts therefore pass this value in
 * (Android from its string resources, the desktop preview from [English]), and the module keeps a
 * single English default so previews and tests still render complete sentences.
 */
data class VaultStrings(
    val appTitle: String = "OfflineOTP",
    val tools: String = "Tools",
    val importTools: String = "Import accounts",
    val backupTools: String = "Encrypted backups",
    val settingsTools: String = "Display and security",
    val closeTools: String = "Close",
    val addEntry: String = "Add entry",
    val addEmailEntry: String = "Add email account",
    val addPasswordEntry: String = "Add password",
    /** The language row / picker title: the one setting every build shares with the store. */
    val language: String = "Language",
    val cardLayout: String = "Card layout",
    val searchFields: String = "Search fields",
    val hideIssuer: String = "Hide issuer",
    val autoLock: String = "Auto-lock",
    val automaticBackup: String = "Automatic encrypted backups…",
    val backupTimestamp: String = "Timestamp backup filenames",
    val settingsAction: String = "Settings",
    val appearance: String = "Appearance",
    val backupsPage: String = "Backups",
    val aboutApp: String = "About OfflineOTP",
    val emailDetails: String = "Connection details",
    val importPreferences: String = "Import preferences",
    val enrollHardwareUnlock: String = "Enroll hardware unlock",
    val removeHardwareUnlock: String = "Remove local hardware unlock",
    val hardwareCopy: String = "Copy OTP to security key",
    val hardwareOath: String = "OATH security key",
    val storageLocation: String = "Portable storage location",
    val changePassword: String = "Change vault password",
    val exportArchives: String = "Export password archive (plaintext)",
    val exportPasswords: String = "Export browser passwords (plaintext)",
    val exportEmail: String = "Export FairEmail accounts (plaintext)",
    val exportThunderbird: String = "Export Thunderbird CSV (plaintext)",
    val exportPreferences: String = "Export preferences",
    val exportSshBoss: String = "Export SSHBoss Key/Sessions",
    val importSshBoss: String = "Import SSHBoss Key/Sessions",
    val importEmail: String = "Import FairEmail backup",
    val importThunderbird: String = "Import Thunderbird CSV",
    val importPasswords: String = "Import password file",
    val importUri: String = "Import OTP URI / QR image",
    val restoreEncrypted: String = "Restore encrypted backup",
    val exportEncrypted: String = "Export encrypted backup",
    val editEntry: String = "Edit",
    val searchHint: String = "Search vault",
    val lockAction: String = "Lock",
    val sortAction: String = "Sort",
    val clearFilters: String = "Clear",
    val allTags: String = "All tags",
    // The page's three sentences, from the one statement the phone, the desktop and the iPhone read.
    val tagRuleAny: String = PortableVaultWording.TAG_RULE_ANY,
    val tagRuleAll: String = PortableVaultWording.TAG_RULE_ALL,
    val tagRuleSingle: String = PortableVaultWording.TAG_RULE_SINGLE,

    /** Screen-reader text for the tag-rule button; the label above is what sighted users read. */
    val tagRuleDescription: String = "How selected tags combine",

    /** Screen-reader text for the clear-filters button, which shows only an icon. */
    val clearFiltersDescription: String = "Clear the search and tag filters",
    val privacyReveal: String = "Reveal entry details",
    val privacyHide: String = "Hide entry details",
    val moveUp: String = "Move up",
    val moveDown: String = "Move down",
    val copyContent: String = "Copy",
    val copyAction: String = "Copy Token",
    val copyAccount: String = "Copy Account",
    val copyPassword: String = "Copy Password",
    val revealAction: String = "Reveal",
    val hideAction: String = "Hide",
    val entryActions: String = "Account actions",
    val deleteAction: String = "Delete",
    val enterPin: String = "Enter PIN",
    val pinRequired: String = PortableCardText.PIN_REQUIRED,
    val expiringLabel: String = "Expiring",
    val counterLabel: String = PortableCardText.COUNTER,
    val nextCode: String = "Next code",
    val noCode: String = PortableCardText.NO_CODE,
    /** Spoken-out code digits, e.g. "Code 1 2 3 4 5 6"; the digits arrive already spaced. */
    val codeDescription: (String) -> String = { spaced -> "Code $spaced" },
    /** Spoken-out previous code digits. */
    val previousCodeDescription: (String) -> String = { spaced -> "Previous token $spaced" },
    /** The countdown's unit suffix, which is not `seconds.toString() + "s"` in every language. */
    val secondsRemaining: (Int) -> String = { seconds -> "${seconds}s" },

    val unlockTitle: String = "Unlock OfflineOTP",
    val passwordLabel: String = "Vault password",
    val unlockAction: String = "Unlock",
    val unlocking: String = "Unlocking…",
    val emptyTitle: String = "No entries yet",
    val emptyDescription: String = "Add an account and it will appear in this tab.",
    val noMatchesTitle: String = "No matches",
    val noMatchesDescription: String = "No entry matches the current search and tag filter.",
    val emptyTabTitle: String = "Nothing in this tab",
    val emptyTabDescription: String = "Entries of this kind appear here.",
    val tagChipUntagged: String = PortableVaultWording.UNTAGGED,
    /** Noun after the entry count in the app bar. */
    val entriesSuffix: String = "entries",
    // Tab and sort labels travel with the rest: the Android resources own the wording
    // (`tab_*`, `menu_sort_*`), and a host that maps them translates the bar and the menu too.
    val categoryOtp: String = "OTP",
    val categoryNotes: String = "Notes",
    val categoryKeys: String = "Keys",
    val categoryPasswords: String = "Passwords",
    val categoryEmail: String = "Email",
    val sortUnsorted: String = "Unsorted",
    val sortIssuer: String = "Issuer",
    val sortLabel: String = "Account",
    val sortLastUsed: String = "Last used",
    val sortMostUsed: String = "Most used",

    /** Host formatting preserves localized units and number formatting (Android's existing resource). */
    val customPeriod: (Int) -> String = { seconds -> "$seconds s" }
) {
    /** The counter line: the same label, space and value the Apple adapter builds. */
    fun counterText(value: String): String = PortableCardText.counter(counterLabel, value)

    /**
     * Tab label for one category, in `EntryListPresentation.Category` order.
     *
     * The wording is the Android resources' own (`tab_otp`…`tab_email`), which the desktop client
     * also shows, so the three renderers cannot label the same tab differently. `scripts/tests/
     * test_compose_ui_module.py` fails if these defaults drift from `strings_main.xml`.
     */
    fun categoryTitle(category: EntryListPresentation.Category): String = when (category) {
        EntryListPresentation.Category.OTP -> categoryOtp
        EntryListPresentation.Category.NOTES -> categoryNotes
        EntryListPresentation.Category.SSH_KEYS -> categoryKeys
        EntryListPresentation.Category.PASSWORDS -> categoryPasswords
        EntryListPresentation.Category.EMAILS -> categoryEmail
    }

    /** Label for one list order, matching the Android sort menu. */
    fun sortTitle(mode: Constants.SortMode): String = when (mode) {
        Constants.SortMode.UNSORTED -> sortUnsorted
        Constants.SortMode.ISSUER -> sortIssuer
        Constants.SortMode.LABEL -> sortLabel
        Constants.SortMode.LAST_USED -> sortLastUsed
        Constants.SortMode.MOST_USED -> sortMostUsed
    }

    /** Label for the active tag combination mode (`OR`, `AND`, `SINGLE`). */
    fun tagRuleTitle(functionality: Constants.TagFunctionality): String = when (functionality) {
        Constants.TagFunctionality.OR -> tagRuleAny
        Constants.TagFunctionality.AND -> tagRuleAll
        Constants.TagFunctionality.SINGLE -> tagRuleSingle
    }

    /** `Tag (3)` as the tag panel shows it; a zero count is not a count. */
    fun tagCount(name: String, count: Int): String = PortableVaultWording.counted(name, count)

    /** `Codes (12)` in a tab label. */
    fun categoryCount(category: EntryListPresentation.Category, count: Int): String =
        PortableVaultWording.counted(categoryTitle(category), count)

    /** Category-specific primary creation CTA label shown in empty tabs across Android, Desktop and iOS. */
    fun addEntryTitle(category: EntryListPresentation.Category?): String = when (category) {
        EntryListPresentation.Category.EMAILS -> addEmailEntry
        EntryListPresentation.Category.PASSWORDS -> addPasswordEntry
        else -> addEntry
    }

    companion object {
        /** The default wording, used by the desktop preview, previews and unit tests. */
        val English: VaultStrings = VaultStrings()
    }
}

/**
 * `12 entries` / `3 of 12` in the vault's top bar, with this build's noun.
 *
 * The sentence itself is `VaultCountLabel.of` in `ui-contract`, because the iPhone builds the same
 * label and this module is not in its framework: the Swift host called the contract rule directly
 * instead of keeping a second copy of the three branches. The noun stays here — it is
 * [entriesSuffix], a translated word, not part of the rule.
 */
fun VaultStrings.countLabel(shown: Int, total: Int): String =
    VaultCountLabel.of(shown, total, entriesSuffix)
