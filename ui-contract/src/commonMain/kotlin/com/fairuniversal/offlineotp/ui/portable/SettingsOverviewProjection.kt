package com.fairuniversal.offlineotp.ui.portable

/** Localized resource identities; hosts supply words, never row ordering or enablement. */
enum class SettingsOverviewWord {
    AUTO_LOCK, AUTH, ENCRYPTION, BIOMETRIC, PANIC, SCREEN_PRIVACY, INPUT_PROTECTION,
    TAP_TO_REVEAL_TIMEOUT, LANG, THEME_MODE, THEME_BLACK_AUTO, THEME, CARD_LAYOUT, VAULT_BEHAVIOR,
    TAP_SINGLE, TAP_DOUBLE, SEARCH_INCLUDES, HIDE_ISSUER, CHANGE_PASSWORD, BACKUP_BROADCASTS,
    BACKUP_PASSWORD, BACKUP_PASSWORD_SOURCE, AUTO_BACKUP_PASSWORD_ENC, BACKUP_FILES,
    AUTO_BACKUP_KEEP, BACKUP_LOCATION, STORAGE_LOCATION, PREFERENCES_EXPORT, PREFERENCES_IMPORT,
    LIST, COPY, ENROLL, REMOVE, SPECIAL_FEATURES, CLEAR_KEYSTORE, APPEARANCE, ABOUT
}

/**
 * A settings capability one build has or does not.
 *
 * The row set is one statement; this is how a row that needs something a host lacks disappears.
 * It is a capability, not a build name: a host that gains the feature gains the row without editing
 * a page body, and no page can list a different row set than another build.
 */
enum class SettingsCapability {
    AUTO_LOCK,
    AUTHENTICATION,
    ENCRYPTION,
    BIOMETRIC,
    PANIC_ACTIONS,
    SCREEN_PRIVACY,
    INPUT_PROTECTION,
    REVEAL_TIMEOUT,
    THEME,
    CARD_LAYOUT,
    SEARCH_FIELDS,
    HIDE_ISSUER,
    STORAGE_LOCATION,
    LANGUAGE,
    APPEARANCE,
    BACKUP_POLICY,
    PREFERENCES,
    HARDWARE,
    TAP_BEHAVIOR,
    VAULT_BEHAVIOR,
    SPECIAL_FEATURES,
    CHANGE_PASSWORD,
    ABOUT;

    companion object {
        /** Every capability: the phone's set, and the default for a host that has not opted out. */
        fun all(): Set<SettingsCapability> = entries.toSet()

        /**
         * The one settings-page capability set every build publishes.
         *
         * Four features — password change, hide-issuer, about and the appearance switch — are rows
         * of the vault's tools list on every host, so the settings page does not duplicate them;
         * stating that subtraction once, here, is what keeps the page's row set identical on the
         * phone and on the desktop. A host with no answer for a remaining row says so through its
         * snapshot values (the biometric row, for instance, exists only while quick unlock is
         * enrolled), never by publishing a second row list.
         */
        fun settingsPage(): Set<SettingsCapability> = all() - setOf(
            CHANGE_PASSWORD, HIDE_ISSUER, ABOUT, APPEARANCE
        )
    }
}

/** Nonsecret engine/capability values. No Activity, resource identifiers or effect callbacks. */
data class SettingsOverviewSnapshot(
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
    val biometricEnabled: Boolean = false,
    /** What this build can answer. A capability it lacks removes the row, not the page. */
    val capabilities: Set<SettingsCapability> = SettingsCapability.all(),
    /** Whether the issuer is currently hidden, for the row's value line. */
    val issuerHidden: Boolean = true,
    /** The appearance value, such as "Dark"; empty when the row carries no value. */
    val appearanceValue: String = ""
)

/** Expanded settings uses the same common page catalogue/grouping as every other page variant. */
object SettingsOverviewProjection {
    fun groups(state: SettingsOverviewSnapshot, locale: String?,
               words: (SettingsOverviewWord) -> String): List<PortableToolGroup> {
        val has = state.capabilities
        val items = linkedMapOf<String, PortableToolItem>()
        fun put(key: String, capability: SettingsCapability, word: SettingsOverviewWord,
                value: String? = null, enabled: Boolean = true) {
            if (capability in has) items[key] = PortableToolItem(key, words(word), value = value ?: "", enabled = enabled)
        }

        if (SettingsCapability.AUTO_LOCK in has && state.authenticationRequired) items["autoLock"] =
            PortableToolItem("autoLock", words(SettingsOverviewWord.AUTO_LOCK), value = state.autoLockLabel)
        put("authentication", SettingsCapability.AUTHENTICATION, SettingsOverviewWord.AUTH)
        put("encryption", SettingsCapability.ENCRYPTION, SettingsOverviewWord.ENCRYPTION)
        if (SettingsCapability.BIOMETRIC in has && state.biometricEnabled) items["biometricUnlock"] =
            PortableToolItem("biometricUnlock", words(SettingsOverviewWord.BIOMETRIC),
                enabled = state.passwordEncryption && state.passwordAuthentication)
        put("panicActions", SettingsCapability.PANIC_ACTIONS, SettingsOverviewWord.PANIC)
        put("screenPrivacy", SettingsCapability.SCREEN_PRIVACY, SettingsOverviewWord.SCREEN_PRIVACY)
        put("inputProtection", SettingsCapability.INPUT_PROTECTION, SettingsOverviewWord.INPUT_PROTECTION)
        if (SettingsCapability.REVEAL_TIMEOUT in has) items["revealTimeout"] =
            PortableToolItem("revealTimeout", words(SettingsOverviewWord.TAP_TO_REVEAL_TIMEOUT),
                value = "${state.revealTimeoutSeconds} s")
        put("passwordChange", SettingsCapability.CHANGE_PASSWORD, SettingsOverviewWord.CHANGE_PASSWORD)
        if (SettingsCapability.LANGUAGE in has) items["language"] =
            PortableToolItem("language", words(SettingsOverviewWord.LANG))
        if (SettingsCapability.THEME in has) {
            items["themeMode"] = PortableToolItem("themeMode", words(SettingsOverviewWord.THEME_MODE),
                enabled = ChoiceSettingsKind.THEME_MODE.enabled(state.automaticThemeSupported, state.themeMode))
            items["blackAuto"] = PortableToolItem("blackAuto", words(SettingsOverviewWord.THEME_BLACK_AUTO),
                enabled = ChoiceSettingsKind.BLACK_AUTO.enabled(state.automaticThemeSupported, state.themeMode))
            items["theme"] = PortableToolItem("theme", words(SettingsOverviewWord.THEME),
                enabled = ChoiceSettingsKind.THEME.enabled(state.automaticThemeSupported, state.themeMode))
        }
        if (SettingsCapability.CARD_LAYOUT in has) items["cardLayout"] =
            PortableToolItem("cardLayout", words(SettingsOverviewWord.CARD_LAYOUT), value = state.cardLayout)
        put("vaultBehavior", SettingsCapability.VAULT_BEHAVIOR, SettingsOverviewWord.VAULT_BEHAVIOR)
        put("singleTap", SettingsCapability.TAP_BEHAVIOR, SettingsOverviewWord.TAP_SINGLE)
        put("doubleTap", SettingsCapability.TAP_BEHAVIOR, SettingsOverviewWord.TAP_DOUBLE)
        if (SettingsCapability.SEARCH_FIELDS in has) items["searchIncludes"] =
            PortableToolItem("searchIncludes", words(SettingsOverviewWord.SEARCH_INCLUDES),
                value = state.searchFieldsLabel)
        if (SettingsCapability.HIDE_ISSUER in has) items["hideIssuer"] =
            PortableToolItem("hideIssuer", words(SettingsOverviewWord.HIDE_ISSUER))
        if (SettingsCapability.BACKUP_POLICY in has) {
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
        }
        put("storageLocation", SettingsCapability.STORAGE_LOCATION, SettingsOverviewWord.STORAGE_LOCATION)
        put("prefsExport", SettingsCapability.PREFERENCES, SettingsOverviewWord.PREFERENCES_EXPORT)
        put("prefsImport", SettingsCapability.PREFERENCES, SettingsOverviewWord.PREFERENCES_IMPORT)
        put("appearance", SettingsCapability.APPEARANCE, SettingsOverviewWord.APPEARANCE,
            value = state.appearanceValue.takeIf { it.isNotEmpty() })
        if (SettingsCapability.HARDWARE in has) {
            items["hardwareOath"] = PortableToolItem("hardwareOath", words(SettingsOverviewWord.LIST))
            items["hardwareSeedCopy"] = PortableToolItem("hardwareSeedCopy", words(SettingsOverviewWord.COPY))
            items["hardwareEnroll"] = PortableToolItem("hardwareEnroll", words(SettingsOverviewWord.ENROLL))
            items["hardwareRemove"] = PortableToolItem("hardwareRemove", words(SettingsOverviewWord.REMOVE))
        }
        if (SettingsCapability.SPECIAL_FEATURES in has) {
            items["specialFeatures"] = PortableToolItem("specialFeatures", words(SettingsOverviewWord.SPECIAL_FEATURES))
            items["resetKeyStore"] = PortableToolItem("resetKeyStore", words(SettingsOverviewWord.CLEAR_KEYSTORE),
                enabled = state.specialFeaturesEnabled)
        }
        put("about", SettingsCapability.ABOUT, SettingsOverviewWord.ABOUT)
        return sharedPageGroups(VaultPageBody.SETTINGS, items) {
            PortablePageChrome.sectionTitle(it, locale)
        }
    }
}
