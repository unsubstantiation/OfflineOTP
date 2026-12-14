package com.fairuniversal.offlineotp.ui.portable

/** Localized resource identities; hosts supply words, never row ordering or enablement. */
enum class SettingsOverviewWord {
    AUTO_LOCK, AUTH, ENCRYPTION, BIOMETRIC, PANIC, SCREEN_PRIVACY, INPUT_PROTECTION, TAP_TO_REVEAL_TIMEOUT, LANG, THEME_MODE, THEME_BLACK_AUTO, THEME, CARD_LAYOUT, VAULT_BEHAVIOR, TAP_SINGLE, TAP_DOUBLE, SEARCH_INCLUDES, BACKUP_BROADCASTS, BACKUP_PASSWORD, BACKUP_PASSWORD_SOURCE, AUTO_BACKUP_PASSWORD_ENC, BACKUP_FILES, AUTO_BACKUP_KEEP, BACKUP_LOCATION, STORAGE_LOCATION, PREFERENCES_EXPORT, PREFERENCES_IMPORT, LIST, COPY, ENROLL, REMOVE, SPECIAL_FEATURES, CLEAR_KEYSTORE
}

/** Nonsecret engine/capability values. No Activity, resource identifiers or effect callbacks. */
class SettingsOverviewSnapshot(
    val authenticationRequired: Boolean,
    val passwordEncryption: Boolean,
    val passwordAuthentication: Boolean,
    val automaticThemeSupported: Boolean,
    val themeMode: String,
    val specialFeaturesEnabled: Boolean,
    val autoLockLabel: String,
    val revealTimeoutSeconds: Int,
    val cardLayout: String,
    val searchFieldsLabel: String,
    val biometricEnabled: Boolean = false
)

/** Expanded settings uses the same common page catalogue/grouping as every other page variant. */
object SettingsOverviewProjection {
    fun groups(state: SettingsOverviewSnapshot, locale: String?,
               words: (SettingsOverviewWord) -> String): List<PortableToolGroup> {
        val items = linkedMapOf<String, PortableToolItem>()
        if (state.authenticationRequired) items["autoLock"] = PortableToolItem(
            key = "autoLock", label = words(SettingsOverviewWord.AUTO_LOCK),
            value = state.autoLockLabel
        )
        items["authentication"] = PortableToolItem("authentication", words(SettingsOverviewWord.AUTH))
        items["encryption"] = PortableToolItem("encryption", words(SettingsOverviewWord.ENCRYPTION))
        if (state.biometricEnabled) items["biometricUnlock"] = PortableToolItem("biometricUnlock", words(SettingsOverviewWord.BIOMETRIC),
            enabled = state.passwordEncryption && state.passwordAuthentication)
        items["panicActions"] = PortableToolItem("panicActions", words(SettingsOverviewWord.PANIC))
        items["screenPrivacy"] = PortableToolItem("screenPrivacy", words(SettingsOverviewWord.SCREEN_PRIVACY))
        items["inputProtection"] = PortableToolItem("inputProtection", words(SettingsOverviewWord.INPUT_PROTECTION))
        items["revealTimeout"] = PortableToolItem("revealTimeout", words(SettingsOverviewWord.TAP_TO_REVEAL_TIMEOUT),
            value = "${state.revealTimeoutSeconds} s")
        items["language"] = PortableToolItem("language", words(SettingsOverviewWord.LANG))
        items["themeMode"] = PortableToolItem("themeMode", words(SettingsOverviewWord.THEME_MODE),
            enabled = ChoiceSettingsKind.THEME_MODE.enabled(state.automaticThemeSupported, state.themeMode))
        items["blackAuto"] = PortableToolItem("blackAuto", words(SettingsOverviewWord.THEME_BLACK_AUTO),
            enabled = ChoiceSettingsKind.BLACK_AUTO.enabled(state.automaticThemeSupported, state.themeMode))
        items["theme"] = PortableToolItem("theme", words(SettingsOverviewWord.THEME),
            enabled = ChoiceSettingsKind.THEME.enabled(state.automaticThemeSupported, state.themeMode))
        items["cardLayout"] = PortableToolItem("cardLayout", words(SettingsOverviewWord.CARD_LAYOUT),
            value = state.cardLayout)
        items["vaultBehavior"] = PortableToolItem("vaultBehavior", words(SettingsOverviewWord.VAULT_BEHAVIOR))
        items["singleTap"] = PortableToolItem("singleTap", words(SettingsOverviewWord.TAP_SINGLE))
        items["doubleTap"] = PortableToolItem("doubleTap", words(SettingsOverviewWord.TAP_DOUBLE))
        items["searchIncludes"] = PortableToolItem("searchIncludes",
            words(SettingsOverviewWord.SEARCH_INCLUDES),
            value = state.searchFieldsLabel)
        items["backupBroadcasts"] = PortableToolItem("backupBroadcasts", words(SettingsOverviewWord.BACKUP_BROADCASTS))
        items["separateBackupPassword"] = PortableToolItem("separateBackupPassword",
            words(SettingsOverviewWord.BACKUP_PASSWORD))
        items["backupPasswordSource"] = PortableToolItem("backupPasswordSource",
            words(SettingsOverviewWord.BACKUP_PASSWORD_SOURCE))
        items["autoBackupMode"] = PortableToolItem("autoBackupMode",
            words(SettingsOverviewWord.AUTO_BACKUP_PASSWORD_ENC))
        items["backupFiles"] = PortableToolItem("backupFiles", words(SettingsOverviewWord.BACKUP_FILES))
        items["backupRetention"] = PortableToolItem("backupRetention", words(SettingsOverviewWord.AUTO_BACKUP_KEEP))
        items["backupFolder"] = PortableToolItem("backupFolder", words(SettingsOverviewWord.BACKUP_LOCATION))
        items["storageLocation"] = PortableToolItem("storageLocation",
            words(SettingsOverviewWord.STORAGE_LOCATION))
        items["prefsExport"] = PortableToolItem("prefsExport",
            words(SettingsOverviewWord.PREFERENCES_EXPORT))
        items["prefsImport"] = PortableToolItem("prefsImport",
            words(SettingsOverviewWord.PREFERENCES_IMPORT))
        items["hardwareOath"] = PortableToolItem("hardwareOath", words(SettingsOverviewWord.LIST))
        items["hardwareSeedCopy"] = PortableToolItem("hardwareSeedCopy", words(SettingsOverviewWord.COPY))
        items["hardwareEnroll"] = PortableToolItem("hardwareEnroll", words(SettingsOverviewWord.ENROLL))
        items["hardwareRemove"] = PortableToolItem("hardwareRemove", words(SettingsOverviewWord.REMOVE))
        items["specialFeatures"] = PortableToolItem("specialFeatures", words(SettingsOverviewWord.SPECIAL_FEATURES))
        items["resetKeyStore"] = PortableToolItem("resetKeyStore", words(SettingsOverviewWord.CLEAR_KEYSTORE),
            enabled = state.specialFeaturesEnabled)
        return sharedPageGroups(VaultPageBody.SETTINGS_ANDROID, items) {
            PortablePageChrome.sectionTitle(it, locale)
        }
    }
}
