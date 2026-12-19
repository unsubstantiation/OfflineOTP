package com.fairuniversal.offlineotp.ui.portable

/** Nonsecret settings/capability snapshot. No platform model, credential or filesystem handle. */
class VaultSettingsSnapshot(
    val biometricAvailable: Boolean,
    val biometricEnabled: Boolean,
    val biometricTitle: String,
    val inactivitySeconds: Long,
    val cardLayout: String,
    val searchFields: List<String>,
    val hideIssuer: Boolean,
    val entryCount: Int,
    val folderPath: String,
    val hardwareUnlockAvailable: Boolean,
    val message: String,
    /** The stored portable `ui_theme` (`system`, `light`, `dark`, `black`), for the appearance row's detail. */
    val themeMode: String = "system"
)

/** Shared menu definitions and capability projection, not a platform menu adapter. */
class VaultSettingsSurfaces {
    /**
     * Every word these screens show. A host assigns its own [VaultSettingsStrings] to translate them; the
     * default is the English they have always produced, so an existing host that assigns nothing renders
     * what it rendered before.
     */
    var strings: VaultSettingsStrings = VaultSettingsStrings()

    fun settings(state: VaultSettingsSnapshot): PortableSurfaceState {
        val text = strings
        val quick = if (state.biometricAvailable) listOf(PortableRow("biometricUnlock",
            if (state.biometricEnabled) text.disableQuickUnlock else text.enableQuickUnlock,
            detail = text.quickUnlockDetail(state.biometricTitle))) else emptyList()
        val timeout = text.timeout(state.inactivitySeconds)
        val search = text.searchSummary(listOf("LABEL" to text.searchAccount, "ISSUER" to text.searchIssuer).filter { it.first in state.searchFields }.map { it.second })
        return PortableSurfaceState("settings", text.title, listOf(
            PortableSection(text.quickUnlockSection, quick),
            PortableSection(text.securitySection, listOf(
                PortableRow("autoLock", text.autoLock, detail = timeout),
                PortableRow("passwordChange", text.changePassword))),
            PortableSection(text.vaultSection, listOf(
                PortableRow("cardLayout", text.cardLayout, detail = text.layoutDetail(state.cardLayout)),
                PortableRow("searchIncludes", text.searchFields, detail = search),
                PortableRow("hideIssuer", if (state.hideIssuer) text.showIssuer else text.hideIssuer,
                    detail = if (state.hideIssuer) text.hiddenUntilRevealed else text.shownWhileConcealed),
                PortableRow("info", text.entries, value = state.entryCount.toString(), kind = PortableRow.KIND_INFO),
                PortableRow("info2", state.folderPath, kind = PortableRow.KIND_INFO),
                PortableRow("storageLocation", text.storageLocation))),
            PortableSection(text.hardwareSection, listOf(
                PortableRow("hardwareOath", text.hardwareOath, detail = text.hardwareOathDetail),
                PortableRow("hardwareSeedCopy", text.hardwareSeedCopy),
                PortableRow("hardwareEnroll", text.hardwareEnroll),
                PortableRow("hardwareRemove", text.hardwareRemove, enabled = state.hardwareUnlockAvailable))),
            PortableSection(text.preferencesSection, listOf(
                PortableRow("prefsExport", text.prefsExport), PortableRow("prefsImport", text.prefsImport),
                PortableRow("appearance", text.appearance, detail = text.appearanceDetail(state.themeMode)))),
            PortableSection(text.aboutSection, listOf(PortableRow("about", text.about)))
        ), confirmLabel = text.done, dismissLabel = text.close, showConfirm = false, message = state.message)
    }

    fun backups(appendDateTime: Boolean, message: String): PortableSurfaceState {
        val text = strings
        return PortableSurfaceState(
            "backups", text.backupsTitle, listOf(
                PortableSection(text.encryptedBackupSection, listOf(
                    PortableRow("backupExport", text.backupExport, detail = text.backupExportDetail),
                    PortableRow("backupImport", text.backupImport),
                    PortableRow("automaticBackup", text.automaticBackup, detail = text.automaticBackupDetail),
                    PortableRow("backupTimestamp", text.timestampLabel(appendDateTime),
                        detail = if (appendDateTime) text.timestampOnDetail else text.timestampOffDetail))),
                PortableSection(text.otherFormatsSection, listOf(
                    PortableRow("csvExport", text.csvExport),
                    PortableRow("archiveExport", text.archiveExport),
                    PortableRow("importPasswordsCsv", text.importPasswordsCsv),
                    PortableRow("uriImport", text.uriImport),
                    PortableRow("qrCamera", text.qrCamera),
                    PortableRow("qrImageFromTools", text.qrImage))),
                PortableSection(text.emailClientsSection, listOf(
                    PortableRow("fairEmailExport", text.fairEmailExport), PortableRow("fairEmailImport", text.fairEmailImport),
                    PortableRow("thunderbirdExport", text.thunderbirdExport), PortableRow("thunderbirdImport", text.thunderbirdImport))),
                PortableSection(text.linksSection, listOf(
                    PortableRow("sshBossExport", text.sshBossExport), PortableRow("sshBossImport", text.sshBossImport)))
            ), confirmLabel = text.done, dismissLabel = text.close, showConfirm = false, message = message
        )
    }

    fun toolGroups(state: VaultSettingsSnapshot, appendDateTime: Boolean, locale: String? = null): List<PortableToolGroup> {
        val sections = backups(appendDateTime, state.message).sections + settings(state).sections
        val actions = sections.flatMap { it.rows }.filter { it.kind != PortableRow.KIND_INFO }
            .associate { it.key to PortableToolItem(it.key, it.title, enabled = it.enabled) }
        // Full details and informational rows belong on the pages, not in the shortcut menu.
        val entries = actions + mapOf(
            "settings" to PortableToolItem("settings", strings.title),
            "backups" to PortableToolItem("backups", strings.backupsTitle)
        )
        return VaultToolMenu.groups(
            entries.values,
            VaultToolHeadings.imports(locale),
            VaultToolHeadings.backups(locale),
            VaultToolHeadings.settings(locale)
        )
    }
}

/** Both native action vocabularies project to one menu. Keep the original dispatch key and
 * enabled state; only the ordering and group membership use the catalogue identity. */
object VaultToolMenu {
    private val aliases = VaultSurfaceCatalogue.FEATURES + mapOf(
        "ABOUT" to "about", "BACKUPS" to "backups", "SETTINGS" to "settings"
    )
    private val imports = listOf("uriImport", "qrCamera", "qrImageFromTools", "importPasswordsCsv",
        "fairEmailImport", "thunderbirdImport", "sshBossImport")
    private val backups = listOf("backups") + VaultSurfaceCatalogue.rows(SurfacePage.BACKUPS)
        .map { it.key }.filterNot { it in imports || it == "backupTimestamp" }
    private val settings = VaultSurfaceCatalogue.rows(SurfacePage.SETTINGS).map { it.key }
        .filterNot { it == "about" } + listOf("backupTimestamp", "settings", "about")

    fun groups(items: Collection<PortableToolItem>, importTitle: String, backupTitle: String,
               settingsTitle: String): List<PortableToolGroup> {
        val available = items.associateBy { aliases[it.key] ?: it.key }
        fun group(title: String, keys: List<String>): PortableToolGroup? {
            val rows = keys.mapNotNull { available[it] }
            return if (rows.isEmpty()) null else PortableToolGroup(title, rows)
        }
        return listOfNotNull(group(importTitle, imports), group(backupTitle, backups), group(settingsTitle, settings))
    }
}
