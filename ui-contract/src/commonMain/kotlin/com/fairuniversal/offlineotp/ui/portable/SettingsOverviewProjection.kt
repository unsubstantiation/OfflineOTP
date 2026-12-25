package com.fairuniversal.offlineotp.ui.portable

/**
 * The settings page: every row, with its words, value, detail line and enablement, from one snapshot.
 *
 * Every app draws exactly this. A host supplies facts in [VaultSettingsSnapshot]; it never supplies
 * words, and a row it cannot act on is drawn disabled, never left out.
 */
object SettingsOverviewProjection {
    fun groups(state: VaultSettingsSnapshot, locale: String?,
               words: VaultSettingsStrings = PortablePageChrome.of(locale)): List<PortableToolGroup> {
        fun item(key: String, label: String, value: String = "", detail: String = "", enabled: Boolean = true,
                 interactive: Boolean = true) =
            PortableToolItem(key, label, detail, value, enabled && key !in state.unavailable, interactive)
        val search = words.searchSummary(listOf("LABEL" to words.searchAccount, "ISSUER" to words.searchIssuer)
            .filter { it.first in state.searchFields }.map { it.second })
        val items = listOf(
            item("biometricUnlock", if (state.biometricEnabled) words.disableQuickUnlock else words.enableQuickUnlock,
                detail = words.quickUnlockDetail(state.biometricTitle),
                enabled = state.biometricEnabled || state.biometricAvailable),
            item("autoLock", words.autoLock, words.timeout(state.inactivitySeconds)),
            item("passwordChange", words.changePassword),
            item("panicActions", words.panic),
            item("screenPrivacy", words.screenPrivacy),
            item("inputProtection", words.inputProtection),
            item("revealTimeout", words.tapToRevealTimeout,
                if (state.revealTimeoutSeconds > 0) "${state.revealTimeoutSeconds} s" else words.stayVisible),
            item("cardLayout", words.cardLayout, words.layoutDetail(state.cardLayout)),
            item("searchIncludes", words.searchFields, search),
            item("hideIssuer", words.hideIssuer, if (state.hideIssuer) words.yes else words.no),
            item("info", words.entries, state.entryCount.toString(), interactive = false),
            item("info2", state.folderPath, interactive = false),
            item("storageLocation", words.storageLocation),
            item("hardwareOath", words.hardwareOath, detail = words.hardwareOathDetail),
            item("hardwareSeedCopy", words.hardwareSeedCopy),
            item("hardwareEnroll", words.hardwareEnroll),
            item("hardwareRemove", words.hardwareRemove, enabled = state.hardwareUnlockAvailable),
            item("vaultBehavior", words.vaultBehavior),
            item("singleTap", words.tapSingle, SettingsFlowWording.tap(state.tapSingle, locale)),
            item("doubleTap", words.tapDouble, SettingsFlowWording.tap(state.tapDouble, locale)),
            item("separateBackupPassword", words.backupPassword),
            item("backupPasswordSource", words.backupPasswordSource),
            item("autoBackupMode", words.autoBackupMode),
            item("backupFiles", words.backupFiles),
            item("backupRetention", words.backupRetention),
            item("backupFolder", words.backupLocation),
            item("prefsExport", words.prefsExport),
            item("prefsImport", words.prefsImport),
            item("appearance", words.appearance, words.appearanceDetail(state.themeMode)),
            item("language", words.language),
            item("about", words.about)
        ).associateBy { it.key }
        return sharedPageGroups(VaultPageBody.SETTINGS, items) { PortablePageChrome.sectionTitle(it, locale) }
    }
}
