package com.fairuniversal.offlineotp.ui.vault

import com.fairuniversal.offlineotp.ui.portable.ComposeLocales
import java.util.Locale

/**
 * The one code path that builds a host's [VaultStrings] — the shared Compose screens' words — from
 * the shared [ComposeLocales] catalogue.
 *
 * A key a locale does not carry falls back to the English default on the [VaultStrings] value, the
 * same fallback an untranslated Android resource falls back to on the phone; the catalogue is a copy
 * of the Android faces, so the words are byte-for-byte the app's own translations. Nothing here is
 * translated. Format sentences keep their `%` handles, substituted with the locale's own number
 * rules on the JVM hosts — exactly what `Context.getString` does for the phone.
 *
 * [locale] is the effective BCP-47 tag (the stored per-app override folded over the OS language,
 * via `PortableLocale.effective`); `null` gives English.
 */
object SharedVaultStrings {

    private fun t(locale: String?, key: String): String? = ComposeLocales.of(locale, key)

    private fun localizedNumber(locale: String?, raw: String): Locale =
        locale?.let { tag -> runCatching { Locale.forLanguageTag(tag) }.getOrNull() } ?: Locale.ROOT

    /** One format sentence, with the pattern carried on the catalogue value. */
    private fun format(locale: String?, key: String, value: Int): String? =
        t(locale, key)?.let { pattern -> runCatching { String.format(localizedNumber(locale, pattern), pattern, value) }.getOrNull() }

    /** One format sentence with a string argument. */
    private fun format(locale: String?, key: String, arg: String): String? =
        t(locale, key)?.let { pattern -> runCatching { String.format(localizedNumber(locale, pattern), pattern, arg) }.getOrNull() }

    /** The full wording in [locale]'s face. */
    fun of(locale: String?): VaultStrings = VaultStrings(
        appTitle = t(locale, "app_name") ?: "OfflineOTP",
        tools = t(locale, "menu_main_tools") ?: "Tools",
        importTools = t(locale, "google_import_button") ?: "Import accounts",
        backupTools = t(locale, "compose_backup_tools") ?: "Encrypted backups",
        settingsTools = t(locale, "compose_settings_tools") ?: "Display and security",
        closeTools = t(locale, "compose_close_tools") ?: "Close",
        addEntry = t(locale, "button_add") ?: "Add entry",
        addEmailEntry = t(locale, "email_add_title") ?: "Add email account",
        addPasswordEntry = t(locale, "compose_add_password_entry") ?: "Add password",
        language = t(locale, "settings_title_lang") ?: "Language",
        cardLayout = t(locale, "settings_title_card_layout") ?: "Card layout",
        searchFields = t(locale, "menu_main_search_fields") ?: "Search fields",
        hideIssuer = t(locale, "settings_title_hide_issuer") ?: "Hide issuer",
        autoLock = t(locale, "menu_main_auto_lock") ?: "Auto-lock",
        automaticBackup = t(locale, "compose_automatic_backup") ?: "Automatic encrypted backups…",
        backupTimestamp = t(locale, "compose_backup_timestamp") ?: "Timestamp backup filenames",
        settingsAction = t(locale, "menu_main_settings") ?: "Settings",
        appearance = t(locale, "settings_title_appearance") ?: "Appearance",
        backupsPage = t(locale, "backup_activity_title") ?: "Backups",
        aboutApp = t(locale, "compose_about_app") ?: "About OfflineOTP",
        emailDetails = t(locale, "compose_email_details") ?: "Connection details",
        importPreferences = t(locale, "compose_import_preferences") ?: "Import preferences",
        enrollHardwareUnlock = t(locale, "compose_enroll_hardware_unlock") ?: "Enroll hardware unlock",
        removeHardwareUnlock = t(locale, "compose_remove_hardware_unlock") ?: "Remove local hardware unlock",
        hardwareCopy = t(locale, "compose_hardware_copy") ?: "Copy OTP to security key",
        hardwareOath = t(locale, "compose_hardware_oath") ?: "OATH security key",
        storageLocation = t(locale, "compose_storage_location") ?: "Portable storage location",
        changePassword = t(locale, "menu_main_change_password") ?: "Change vault password",
        exportArchives = t(locale, "compose_export_archives") ?: "Export password archive (plaintext)",
        exportPasswords = t(locale, "compose_export_passwords") ?: "Export browser passwords (plaintext)",
        exportEmail = t(locale, "compose_export_email") ?: "Export FairEmail accounts (plaintext)",
        exportThunderbird = t(locale, "compose_export_thunderbird") ?: "Export Thunderbird CSV (plaintext)",
        exportPreferences = t(locale, "compose_export_preferences") ?: "Export preferences",
        exportSshBoss = t(locale, "sshboss_export") ?: "Export SSHBoss Key/Sessions",
        importSshBoss = t(locale, "sshboss_import") ?: "Import SSHBoss Key/Sessions",
        importEmail = t(locale, "email_import") ?: "Import FairEmail backup",
        importThunderbird = t(locale, "compose_import_thunderbird") ?: "Import Thunderbird CSV",
        importPasswords = t(locale, "compose_import_passwords") ?: "Import password file",
        importUri = t(locale, "compose_import_uri") ?: "Import OTP URI / QR image",
        restoreEncrypted = t(locale, "compose_restore_encrypted") ?: "Restore encrypted backup",
        exportEncrypted = t(locale, "compose_export_encrypted") ?: "Export encrypted backup",
        editEntry = t(locale, "menu_popup_edit") ?: "Edit",
        searchHint = t(locale, "compose_search_hint") ?: "Search vault",
        lockAction = t(locale, "compose_lock_action") ?: "Lock",
        sortAction = t(locale, "menu_main_sort") ?: "Sort",
        clearFilters = t(locale, "compose_clear_filters") ?: "Clear",
        allTags = t(locale, "button_all_tags") ?: "All tags",
        tagRuleAny = t(locale, "compose_tag_rule_any") ?: com.fairuniversal.offlineotp.ui.portable.PortableVaultWording.TAG_RULE_ANY,
        tagRuleAll = t(locale, "compose_tag_rule_all") ?: com.fairuniversal.offlineotp.ui.portable.PortableVaultWording.TAG_RULE_ALL,
        tagRuleSingle = t(locale, "compose_tag_rule_single") ?: com.fairuniversal.offlineotp.ui.portable.PortableVaultWording.TAG_RULE_SINGLE,
        tagRuleDescription = t(locale, "compose_tag_rule_description") ?: "How selected tags combine",
        clearFiltersDescription = t(locale, "compose_clear_filters_description") ?: "Clear the search and tag filters",
        privacyReveal = t(locale, "privacy_reveal") ?: "Reveal entry details",
        privacyHide = t(locale, "privacy_hide") ?: "Hide entry details",
        moveUp = t(locale, "compose_move_up") ?: "Move up",
        moveDown = t(locale, "compose_move_down") ?: "Move down",
        copyContent = t(locale, "compose_copy_content") ?: "Copy",
        copyAction = t(locale, "button_card_copy") ?: "Copy Token",
        copyAccount = t(locale, "compose_copy_account") ?: "Copy Account",
        copyPassword = t(locale, "compose_copy_password") ?: "Copy Password",
        revealAction = t(locale, "compose_reveal_token") ?: "Reveal",
        hideAction = t(locale, "compose_hide_token") ?: "Hide",
        entryActions = t(locale, "compose_account_actions") ?: "Account actions",
        deleteAction = t(locale, "compose_delete_action") ?: "Delete",
        enterPin = t(locale, "menu_popup_establish_pin") ?: "Enter PIN",
        pinRequired = t(locale, "compose_pin_required") ?: com.fairuniversal.offlineotp.ui.portable.PortableCardText.PIN_REQUIRED,
        expiringLabel = t(locale, "compose_expiring_label") ?: "Expiring",
        counterLabel = t(locale, "compose_counter_label") ?: com.fairuniversal.offlineotp.ui.portable.PortableCardText.COUNTER,
        nextCode = t(locale, "compose_next_code") ?: "Next code",
        noCode = t(locale, "compose_no_code") ?: com.fairuniversal.offlineotp.ui.portable.PortableCardText.NO_CODE,
        unlockTitle = t(locale, "compose_unlock_title") ?: "Unlock OfflineOTP",
        passwordLabel = t(locale, "compose_password_label") ?: "Vault password",
        unlockAction = t(locale, "auth_button_unlock") ?: "Unlock",
        unlocking = t(locale, "compose_unlocking") ?: "Unlocking…",
        emptyTitle = t(locale, "compose_empty_title") ?: "No entries yet",
        emptyDescription = t(locale, "compose_empty_description") ?: "Add an account and it will appear in this tab.",
        noMatchesTitle = t(locale, "compose_no_matches_title") ?: "No matches",
        noMatchesDescription = t(locale, "compose_no_matches_description") ?: "No entry matches the current search and tag filter.",
        emptyTabTitle = t(locale, "compose_empty_tab_title") ?: "Nothing in this tab",
        emptyTabDescription = t(locale, "compose_empty_tab_description") ?: "Entries of this kind appear here.",
        tagChipUntagged = t(locale, "compose_tag_chip_untagged") ?: com.fairuniversal.offlineotp.ui.portable.PortableVaultWording.UNTAGGED,
        entriesSuffix = t(locale, "compose_entries_suffix") ?: "entries",
        categoryOtp = t(locale, "tab_otp") ?: "OTP",
        categoryNotes = t(locale, "tab_notes") ?: "Notes",
        categoryKeys = t(locale, "tab_ssh_keys") ?: "Keys",
        categoryPasswords = t(locale, "tab_passwords") ?: "Passwords",
        categoryEmail = t(locale, "tab_email") ?: "Email",
        sortUnsorted = t(locale, "menu_sort_none") ?: "Unsorted",
        sortIssuer = t(locale, "label_issuer") ?: "Issuer",
        sortLabel = t(locale, "label_label") ?: "Account",
        sortLastUsed = t(locale, "menu_sort_last_used") ?: "Last used",
        sortMostUsed = t(locale, "menu_sort_most_used") ?: "Most used",
        codeDescription = { spaced -> format(locale, "compose_code_description", spaced) ?: "Code $spaced" },
        previousCodeDescription = { spaced -> format(locale, "compose_code_previous_description", spaced) ?: "Previous token $spaced" },
        secondsRemaining = { seconds -> format(locale, "compose_code_seconds", seconds) ?: "${seconds}s" },
        customPeriod = { seconds -> format(locale, "format_custom_period", seconds) ?: "$seconds s" }
    )

    /**
     * The timestamp row's label, which carries its stored state — the same sentence the tools bar
     * and the backups page have always shown on the phone, in the locale's face.
     */
    fun backupTimestamp(locale: String?, enabled: Boolean): String =
        t(locale, if (enabled) "compose_backup_timestamp_on" else "compose_backup_timestamp_off")
            ?: ("Timestamp backup filenames: " + if (enabled) "On" else "Off")
}
