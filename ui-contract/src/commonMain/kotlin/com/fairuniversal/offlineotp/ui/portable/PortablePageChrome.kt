package com.fairuniversal.offlineotp.ui.portable

/**
 * The shared words the secondary pages draw around the rows: the page heading, the section
 * headings and the back action — resolved from the same [ComposeLocales] catalogue the vault
 * screen's words come from.
 *
 * Android resolves these from the same keys its resources carry (`settings_activity_title`,
 * `settings_category_title_*`, …); every other host reads the copied faces here. A key a locale
 * does not carry falls back to the English default on the [VaultSettingsStrings] value — which is
 * the same fallback an untranslated Android resource falls back to on the phone. The two sentences
 * no build translates today (the page descriptions) stay the roster's English default on every host.
 */
object PortablePageChrome {
    private fun t(locale: String?, key: String): String? = ComposeLocales.of(locale, key)

    // The English defaults of the rows this file added beside the original page chrome; they live
    // on VaultSettingsStrings, so a locale without a face falls back to the one copy of the words.
    private val english = VaultSettingsStrings()

    /** The page chrome, in [locale]'s face (or the English default). */
    fun of(locale: String?): VaultSettingsStrings = VaultSettingsStrings(
        title = t(locale, "settings_activity_title") ?: "Settings",
        backupsTitle = t(locale, "backup_activity_title") ?: "Backups",
        securitySection = t(locale, "settings_category_title_security") ?: "Security",
        vaultSection = t(locale, "settings_category_title_vault") ?: "Vault",
        hardwareSection = t(locale, "hardware_title") ?: "Hardware keys",
        preferencesSection = t(locale, "settings_category_title_preferences") ?: "Preferences",
        backupPolicySection = t(locale, "settings_category_title_backup") ?: "Backup",
        encryptedBackupSection = t(locale, "settings_category_title_backup") ?: "Backup",
        otherFormatsSection = t(locale, "backups_section_other_formats") ?: "Other formats",
        emailClientsSection = t(locale, "backups_section_email_clients") ?: "Email clients",
        linksSection = t(locale, "backups_section_links") ?: "OfflineOTP links",
        language = t(locale, "settings_title_lang") ?: "Language",
        autoLock = t(locale, "menu_main_auto_lock") ?: english.autoLock,
        changePassword = t(locale, "menu_main_change_password") ?: english.changePassword,
        cardLayout = t(locale, "settings_title_card_layout") ?: english.cardLayout,
        searchFields = t(locale, "settings_title_search_includes") ?: english.searchFields,
        hideIssuer = t(locale, "settings_title_hide_issuer") ?: english.hideIssuer,
        entries = t(locale, "settings_info_entries") ?: english.entries,
        storageLocation = t(locale, "settings_title_storage_location") ?: english.storageLocation,
        hardwareOath = t(locale, "hardware_list") ?: english.hardwareOath,
        hardwareSeedCopy = t(locale, "hardware_copy") ?: english.hardwareSeedCopy,
        hardwareEnroll = t(locale, "hardware_enroll") ?: english.hardwareEnroll,
        hardwareRemove = t(locale, "hardware_remove") ?: english.hardwareRemove,
        prefsExport = t(locale, "settings_title_preferences_export") ?: english.prefsExport,
        prefsImport = t(locale, "settings_title_preferences_import") ?: english.prefsImport,
        about = t(locale, "about_tab_about") ?: english.about,
        appearance = t(locale, "settings_title_appearance") ?: english.appearance,
        authentication = t(locale, "settings_title_auth") ?: english.authentication,
        encryption = t(locale, "settings_title_encryption") ?: english.encryption,
        biometric = t(locale, "biometric_disable_setting") ?: english.biometric,
        panic = t(locale, "settings_title_panic") ?: english.panic,
        screenPrivacy = t(locale, "settings_title_screen_privacy") ?: english.screenPrivacy,
        inputProtection = t(locale, "settings_title_input_protection") ?: english.inputProtection,
        tapToRevealTimeout = t(locale, "settings_title_tap_to_reveal_timeout") ?: english.tapToRevealTimeout,
        themeMode = t(locale, "settings_title_theme_mode") ?: english.themeMode,
        themeBlackAuto = t(locale, "settings_title_theme_black_auto") ?: english.themeBlackAuto,
        theme = t(locale, "settings_title_theme") ?: english.theme,
        vaultBehavior = t(locale, "settings_title_vault_behavior") ?: english.vaultBehavior,
        tapSingle = t(locale, "settings_title_tap_single") ?: english.tapSingle,
        tapDouble = t(locale, "settings_title_tap_double") ?: english.tapDouble,
        backupBroadcasts = t(locale, "settings_title_backup_broadcasts") ?: english.backupBroadcasts,
        backupPassword = t(locale, "settings_title_backup_password") ?: english.backupPassword,
        backupPasswordSource = t(locale, "settings_title_backup_password_source") ?: english.backupPasswordSource,
        autoBackupMode = t(locale, "settings_title_auto_backup_password_enc") ?: english.autoBackupMode,
        backupFiles = t(locale, "settings_title_backup_files") ?: english.backupFiles,
        backupRetention = t(locale, "settings_title_auto_backup_keep") ?: english.backupRetention,
        backupLocation = t(locale, "settings_title_backup_location") ?: english.backupLocation,
        specialFeatures = t(locale, "settings_title_special_features") ?: english.specialFeatures,
        clearKeystore = t(locale, "settings_title_clear_keystore") ?: english.clearKeystore
    )

    /** The heading above one section of a page; a section no build shows a heading for resolves to "". */
    fun sectionTitle(section: String, locale: String?): String = when (section) {
        VaultSurfaceCatalogue.QUICK_UNLOCK -> of(locale).quickUnlockSection
        VaultSurfaceCatalogue.SECURITY -> t(locale, "settings_category_title_security") ?: "Security"
        VaultSurfaceCatalogue.VAULT -> t(locale, "settings_category_title_vault") ?: "Vault"
        VaultSurfaceCatalogue.HARDWARE -> t(locale, "hardware_title") ?: "Hardware keys"
        VaultSurfaceCatalogue.APPEARANCE -> t(locale, "settings_category_title_ui") ?: "User interface"
        VaultSurfaceCatalogue.BACKUP_POLICY -> t(locale, "settings_category_title_backup") ?: "Backup"
        VaultSurfaceCatalogue.SPECIAL -> t(locale, "about_title_special_features") ?: "Special features"
        VaultSurfaceCatalogue.PREFERENCES -> t(locale, "settings_category_title_preferences") ?: "Preferences"
        VaultSurfaceCatalogue.ABOUT -> t(locale, "about_tab_about") ?: "About"
        VaultSurfaceCatalogue.BACKUP -> t(locale, "settings_category_title_backup") ?: "Backup"
        VaultSurfaceCatalogue.IMPORT_EXPORT -> of(locale).importExportSection
        VaultSurfaceCatalogue.TRANSFER -> t(locale, "backups_section_other_formats") ?: "Other formats"
        VaultSurfaceCatalogue.EMAIL_CLIENTS -> t(locale, "backups_section_email_clients") ?: "Email clients"
        VaultSurfaceCatalogue.LINKS -> t(locale, "backups_section_links") ?: "OfflineOTP links"
        else -> ""
    }

    /** The back action every secondary page draws; `compose_navigation_back` on the phone. */
    fun navigationBack(locale: String?): String = t(locale, "compose_navigation_back") ?: "Back"

    /** The language picker's system row ("System default"). */
    fun systemDefaultLanguage(locale: String?): String = t(locale, "settings_lang_sys_default") ?: "System default"
}
