package com.fairuniversal.offlineotp.ui.portable

/** Nonsecret settings/capability snapshot. No platform model, credential or filesystem handle. */
class VaultSettingsSnapshot(
    val biometricAvailable: Boolean,
    val biometricEnabled: Boolean,
    /** What quick unlock uses here, as it reads in "Unlock with … on this device". */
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
    val unavailable: Set<String> = emptySet(),
    val tapSingle: PortableTapMode = PortableCardDisplayDefaults.tapSingle,
    val tapDouble: PortableTapMode = PortableCardDisplayDefaults.tapDouble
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

    /** Desktop opts into its one-shot screen-region QR route; other hosts retain native scanning. */
    var qrRegionCapture: Boolean = false

    /** The settings page as a surface: [SettingsOverviewProjection]'s rows and nothing else. */
    fun settings(state: VaultSettingsSnapshot): PortableSurfaceState =
        page("settings", strings.title, SettingsOverviewProjection.groups(state, locale, strings), state.message)

    /** The backups page as a surface: [BackupOverviewProjection]'s rows and nothing else. */
    fun backups(appendDateTime: Boolean, message: String): PortableSurfaceState =
        page("backups", strings.backupsTitle, BackupOverviewProjection.groups(
            BackupOverviewSnapshot(appendDateTime = appendDateTime), locale, strings), message)

    private fun page(key: String, title: String, groups: List<PortableToolGroup>, message: String) =
        PortableSurfaceState(key, title, groups.map { group ->
            PortableSection(group.title, group.items.map { item ->
                PortableRow(item.key, item.label, value = item.value, detail = item.detail,
                    kind = if (item.interactive) PortableRow.KIND_BUTTON else PortableRow.KIND_INFO,
                    enabled = item.enabled)
            })
        }, confirmLabel = strings.done, dismissLabel = strings.close, showConfirm = false, message = message)

    /**
     * The tools menu: the pages' own rows as shortcuts, without values or details. A row this host
     * cannot act on ([VaultSettingsSnapshot.unavailable]) is disabled on its page and absent here.
     */
    fun toolGroups(state: VaultSettingsSnapshot, appendDateTime: Boolean, locale: String? = null): List<PortableToolGroup> {
        val shortcuts = VaultSurfaceCatalogue.FEATURES.values.toSet() + "about"
        val rows = BackupOverviewProjection.groups(BackupOverviewSnapshot(appendDateTime = appendDateTime), locale, strings) +
            SettingsOverviewProjection.groups(state, locale, strings)
        val actions = rows.flatMap { it.items }
            .filter { it.interactive && it.key in shortcuts }
            .map { PortableToolItem(it.key, it.label, enabled = it.enabled) } +
            PortableToolItem("settings", strings.title) + PortableToolItem("backups", strings.backupsTitle)
        return VaultToolMenu.groups(
            actions.filter { it.key !in state.unavailable },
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
