package com.fairuniversal.offlineotp.ui.portable

/** Localized resource identities; hosts supply words, never row ordering or enablement. */
enum class SettingsOverviewWord {
    AUTO_LOCK, AUTH, ENCRYPTION, BIOMETRIC, PANIC, SCREEN_PRIVACY, INPUT_PROTECTION,
    TAP_TO_REVEAL_TIMEOUT, LANG, APPEARANCE, CARD_LAYOUT, VAULT_BEHAVIOR,
    TAP_SINGLE, TAP_DOUBLE, SEARCH_INCLUDES, HIDE_ISSUER, CHANGE_PASSWORD, BACKUP_BROADCASTS,
    BACKUP_PASSWORD, BACKUP_PASSWORD_SOURCE, AUTO_BACKUP_PASSWORD_ENC, BACKUP_FILES,
    AUTO_BACKUP_KEEP, BACKUP_LOCATION, STORAGE_LOCATION, PREFERENCES_EXPORT, PREFERENCES_IMPORT,
    LIST, COPY, ENROLL, REMOVE, SPECIAL_FEATURES, CLEAR_KEYSTORE, ABOUT, INFO
}

/** Nonsecret engine/capability values. No Activity, resource identifiers or effect callbacks. */
data class SettingsOverviewSnapshot(
    val authenticationRequired: Boolean,
    val passwordEncryption: Boolean,
    val passwordAuthentication: Boolean,
    val specialFeaturesEnabled: Boolean,
    val autoLockLabel: String,
    val revealTimeoutSeconds: Int,
    val cardLayout: String,
    val searchFieldsLabel: String,
    /** Whether quick unlock (device biometrics / hardware) is enrolled; the row is disabled otherwise. */
    val biometricEnabled: Boolean = false,
    /** The stored appearance value (`system`, `light`, `dark`, `black`); shown on the appearance row. */
    val appearanceValue: String = "",
    /** How many entries the vault holds; shown on the entries row. */
    val entryCount: Int = 0,
    /** The folder the vault is stored in; shown as the second informational row, empty to omit the line. */
    val entryFolderPath: String = "",
    /** Rows this host cannot act on yet. They are drawn like every other row, but disabled. */
    val unavailable: Set<String> = emptySet()
)

/**
 * The settings page, from the one shared body.
 *
 * Every row is drawn on every build. What a host cannot answer is stated through the snapshot: the
 * auto-lock row is disabled while no authentication method is configured, the quick-unlock row is
 * disabled while quick unlock is not enrolled, and the reset row is disabled while special features
 * are off — values and enablement are the host's facts; presence never is.
 */
object SettingsOverviewProjection {
    /** The page strings' word for [word], for every host that has no resource catalogue of its own. */
    fun word(word: SettingsOverviewWord, words: VaultSettingsStrings): String = when (word) {
        SettingsOverviewWord.AUTO_LOCK -> words.autoLock
        SettingsOverviewWord.AUTH -> words.authentication
        SettingsOverviewWord.ENCRYPTION -> words.encryption
        SettingsOverviewWord.BIOMETRIC -> words.biometric
        SettingsOverviewWord.PANIC -> words.panic
        SettingsOverviewWord.SCREEN_PRIVACY -> words.screenPrivacy
        SettingsOverviewWord.INPUT_PROTECTION -> words.inputProtection
        SettingsOverviewWord.TAP_TO_REVEAL_TIMEOUT -> words.tapToRevealTimeout
        SettingsOverviewWord.LANG -> words.language
        SettingsOverviewWord.APPEARANCE -> words.appearance
        SettingsOverviewWord.CARD_LAYOUT -> words.cardLayout
        SettingsOverviewWord.VAULT_BEHAVIOR -> words.vaultBehavior
        SettingsOverviewWord.TAP_SINGLE -> words.tapSingle
        SettingsOverviewWord.TAP_DOUBLE -> words.tapDouble
        SettingsOverviewWord.SEARCH_INCLUDES -> words.searchFields
        SettingsOverviewWord.HIDE_ISSUER -> words.hideIssuer
        SettingsOverviewWord.CHANGE_PASSWORD -> words.changePassword
        SettingsOverviewWord.BACKUP_BROADCASTS -> words.backupBroadcasts
        SettingsOverviewWord.BACKUP_PASSWORD -> words.backupPassword
        SettingsOverviewWord.BACKUP_PASSWORD_SOURCE -> words.backupPasswordSource
        SettingsOverviewWord.AUTO_BACKUP_PASSWORD_ENC -> words.autoBackupMode
        SettingsOverviewWord.BACKUP_FILES -> words.backupFiles
        SettingsOverviewWord.AUTO_BACKUP_KEEP -> words.backupRetention
        SettingsOverviewWord.BACKUP_LOCATION -> words.backupLocation
        SettingsOverviewWord.STORAGE_LOCATION -> words.storageLocation
        SettingsOverviewWord.PREFERENCES_EXPORT -> words.prefsExport
        SettingsOverviewWord.PREFERENCES_IMPORT -> words.prefsImport
        SettingsOverviewWord.LIST -> words.hardwareOath
        SettingsOverviewWord.COPY -> words.hardwareSeedCopy
        SettingsOverviewWord.ENROLL -> words.hardwareEnroll
        SettingsOverviewWord.REMOVE -> words.hardwareRemove
        SettingsOverviewWord.SPECIAL_FEATURES -> words.specialFeatures
        SettingsOverviewWord.CLEAR_KEYSTORE -> words.clearKeystore
        SettingsOverviewWord.ABOUT -> words.about
        SettingsOverviewWord.INFO -> words.entries
    }

    fun groups(state: SettingsOverviewSnapshot, locale: String?,
               words: (SettingsOverviewWord) -> String): List<PortableToolGroup> {
        val items = linkedMapOf<String, PortableToolItem>()

        items["biometricUnlock"] = PortableToolItem("biometricUnlock", words(SettingsOverviewWord.BIOMETRIC),
            enabled = state.passwordEncryption && state.passwordAuthentication && state.biometricEnabled)
        items["autoLock"] = PortableToolItem("autoLock", words(SettingsOverviewWord.AUTO_LOCK),
            value = if (state.authenticationRequired) state.autoLockLabel else "",
            enabled = state.authenticationRequired)
        items["passwordChange"] = PortableToolItem("passwordChange", words(SettingsOverviewWord.CHANGE_PASSWORD))
        items["authentication"] = PortableToolItem("authentication", words(SettingsOverviewWord.AUTH))
        items["encryption"] = PortableToolItem("encryption", words(SettingsOverviewWord.ENCRYPTION))
        items["panicActions"] = PortableToolItem("panicActions", words(SettingsOverviewWord.PANIC))
        items["screenPrivacy"] = PortableToolItem("screenPrivacy", words(SettingsOverviewWord.SCREEN_PRIVACY))
        items["inputProtection"] = PortableToolItem("inputProtection", words(SettingsOverviewWord.INPUT_PROTECTION))
        items["revealTimeout"] = PortableToolItem("revealTimeout", words(SettingsOverviewWord.TAP_TO_REVEAL_TIMEOUT),
            value = "${state.revealTimeoutSeconds} s")
        items["cardLayout"] = PortableToolItem("cardLayout", words(SettingsOverviewWord.CARD_LAYOUT),
            value = state.cardLayout)
        items["searchIncludes"] = PortableToolItem("searchIncludes", words(SettingsOverviewWord.SEARCH_INCLUDES),
            value = state.searchFieldsLabel)
        items["hideIssuer"] = PortableToolItem("hideIssuer", words(SettingsOverviewWord.HIDE_ISSUER))
        items["info"] = PortableToolItem("info", words(SettingsOverviewWord.INFO),
            value = state.entryCount.toString(), interactive = false)
        items["info2"] = PortableToolItem("info2", state.entryFolderPath, interactive = false)
        items["storageLocation"] = PortableToolItem("storageLocation", words(SettingsOverviewWord.STORAGE_LOCATION))
        items["hardwareOath"] = PortableToolItem("hardwareOath", words(SettingsOverviewWord.LIST))
        items["hardwareSeedCopy"] = PortableToolItem("hardwareSeedCopy", words(SettingsOverviewWord.COPY))
        items["hardwareEnroll"] = PortableToolItem("hardwareEnroll", words(SettingsOverviewWord.ENROLL))
        items["hardwareRemove"] = PortableToolItem("hardwareRemove", words(SettingsOverviewWord.REMOVE))
        items["vaultBehavior"] = PortableToolItem("vaultBehavior", words(SettingsOverviewWord.VAULT_BEHAVIOR))
        items["singleTap"] = PortableToolItem("singleTap", words(SettingsOverviewWord.TAP_SINGLE))
        items["doubleTap"] = PortableToolItem("doubleTap", words(SettingsOverviewWord.TAP_DOUBLE))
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
        items["prefsExport"] = PortableToolItem("prefsExport", words(SettingsOverviewWord.PREFERENCES_EXPORT))
        items["prefsImport"] = PortableToolItem("prefsImport", words(SettingsOverviewWord.PREFERENCES_IMPORT))
        items["appearance"] = PortableToolItem("appearance", words(SettingsOverviewWord.APPEARANCE),
            value = state.appearanceValue)
        items["language"] = PortableToolItem("language", words(SettingsOverviewWord.LANG))
        items["specialFeatures"] = PortableToolItem("specialFeatures", words(SettingsOverviewWord.SPECIAL_FEATURES))
        items["resetKeyStore"] = PortableToolItem("resetKeyStore", words(SettingsOverviewWord.CLEAR_KEYSTORE),
            enabled = state.specialFeaturesEnabled)
        items["about"] = PortableToolItem("about", words(SettingsOverviewWord.ABOUT))
        for (key in state.unavailable) items[key]?.let { items[key] = it.copy(enabled = false) }
        return sharedPageGroups(VaultPageBody.SETTINGS, items) {
            PortablePageChrome.sectionTitle(it, locale)
        }
    }
}
