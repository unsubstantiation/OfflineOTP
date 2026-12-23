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
    /** The stored portable `ui_theme` (`system`, `light`, `dark`, `black`), for the appearance row. */
    val themeMode: String = PortableAppearance.DEFAULT,
    val revealTimeoutSeconds: Int = 0,
    /** Shared-page rows this host cannot act on yet: drawn disabled and left out of the tools menu. */
    val unavailable: Set<String> = emptySet()
)

/** Shared menu definitions and capability projection, not a platform menu adapter. */
class VaultSettingsSurfaces {
    /**
     * Every word these screens show. A host assigns its own [VaultSettingsStrings] to translate them; the
     * default is the English they have always produced, so an existing host that assigns nothing renders
     * what it rendered before.
     */
    var strings: VaultSettingsStrings = VaultSettingsStrings()

    /** The locale the section headings resolve in; assigned together with [strings]. */
    var locale: String? = null

    /**
     * The settings page is [SettingsOverviewProjection]'s: the rows, their order and their headings are
     * the ones Android and the desktop draw. This host's facts decide values and enablement, and it
     * adds a detail line where a row needs one here.
     */
    fun settings(state: VaultSettingsSnapshot): PortableSurfaceState {
        val text = strings
        val search = text.searchSummary(listOf("LABEL" to text.searchAccount, "ISSUER" to text.searchIssuer).filter { it.first in state.searchFields }.map { it.second })
        val groups = SettingsOverviewProjection.groups(SettingsOverviewSnapshot(
            // This vault is always password-protected, and this host has no special-features mode.
            authenticationRequired = true, passwordEncryption = true, passwordAuthentication = true,
            specialFeaturesEnabled = false,
            autoLockLabel = text.timeout(state.inactivitySeconds),
            revealTimeoutSeconds = state.revealTimeoutSeconds,
            cardLayout = text.layoutDetail(state.cardLayout), searchFieldsLabel = search,
            // The row enrolls as well as disables here, so it is live wherever biometry exists.
            biometricEnabled = state.biometricEnabled || state.biometricAvailable,
            appearanceValue = text.appearanceDetail(state.themeMode), entryCount = state.entryCount,
            entryFolderPath = state.folderPath,
            unavailable = if (state.hardwareUnlockAvailable) state.unavailable
                else state.unavailable + "hardwareRemove"
        ), locale) { word ->
            when (word) {
                SettingsOverviewWord.BIOMETRIC ->
                    if (state.biometricEnabled) text.disableQuickUnlock else text.enableQuickUnlock
                SettingsOverviewWord.HIDE_ISSUER -> if (state.hideIssuer) text.showIssuer else text.hideIssuer
                else -> SettingsOverviewProjection.word(word, text)
            }
        }
        val details = mapOf(
            "biometricUnlock" to text.quickUnlockDetail(state.biometricTitle),
            "hideIssuer" to if (state.hideIssuer) text.hiddenUntilRevealed else text.shownWhileConcealed,
            "hardwareOath" to text.hardwareOathDetail)
        return PortableSurfaceState("settings", text.title, groups.map { group ->
            PortableSection(group.title, group.items.map { item ->
                PortableRow(item.key, item.label, value = item.value, detail = details[item.key].orEmpty(),
                    kind = if (item.interactive) PortableRow.KIND_BUTTON else PortableRow.KIND_INFO,
                    enabled = item.enabled)
            })
        }, confirmLabel = text.done, dismissLabel = text.close, showConfirm = false, message = state.message)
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

    /**
     * The expanded backups page's row labels, in its own words: the one label source the page's
     * hosts read (DV-08/C4), so the page and the tools-menu shortcuts for the same rows cannot
     * drift into two catalogues again. [appendDateTime] is the stored timestamp preference the
     * timestamp row carries in its label.
     */
    fun backupRowLabels(appendDateTime: Boolean): Map<String, String> =
        backups(appendDateTime, "").sections.flatMap { it.rows }.associate { it.key to it.title }

    fun toolGroups(state: VaultSettingsSnapshot, appendDateTime: Boolean, locale: String? = null): List<PortableToolGroup> {
        // The menu offers the shortcuts the phone's tools bar does; the settings page holds every row.
        // A row this host cannot act on ([VaultSettingsSnapshot.unavailable], page keys) is drawn
        // disabled on its page and left out of this shortcut menu — on both pages, and for the two
        // page entries themselves (DV-09/C4).
        val shortcuts = VaultSurfaceCatalogue.FEATURES.values.toSet() + "about" +
            (if (state.biometricAvailable) setOf("biometricUnlock") else emptySet())
        val rows = backups(appendDateTime, state.message).sections.flatMap { it.rows }
            .filter { it.key !in state.unavailable } +
            settings(state).sections.flatMap { it.rows }
                .filter { it.key in shortcuts && it.key !in state.unavailable }
        val actions = rows.filter { it.kind != PortableRow.KIND_INFO }
            .associate { it.key to PortableToolItem(it.key, it.title, enabled = it.enabled) }
        // Full details and informational rows belong on the pages, not in the shortcut menu.
        val entries = actions +
            (if ("settings" !in state.unavailable)
                mapOf("settings" to PortableToolItem("settings", strings.title)) else emptyMap()) +
            (if ("backups" !in state.unavailable)
                mapOf("backups" to PortableToolItem("backups", strings.backupsTitle)) else emptyMap())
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
