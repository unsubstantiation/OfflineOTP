package com.fairuniversal.offlineotp.ui.portable

/**
 * One row of one page. There is no host set: a row is on the page on every build.
 *
 * The key is the identifier the hosts' own dispatch already uses — one vocabulary for the pages
 * (the lower-case keys of [VaultPageBody.SETTINGS] and [VaultPageBody.BACKUPS]) — plus the upper-case
 * [SurfacePage.TOOLS] vocabulary the two JVM hosts keep for their tools bar. A host answers the rows it
 * is asked to answer; [VaultSurfaceCatalogue.FEATURES] names the pairs between the two vocabularies
 * where both exist.
 */
class VaultSurfaceRow(
    val key: String,
    val page: SurfacePage,
    val section: String
)

/**
 * The secondary surfaces a vault screen can open: the two pages every build navigates to, plus the
 * tools list that Android and desktop draw as a bar with a sheet (iOS folds those rows into
 * [BACKUPS]).
 */
enum class SurfacePage { SETTINGS, BACKUPS, TOOLS }

/**
 * Every row of the settings and backups pages, in display order, plus the tools-bar vocabulary the
 * JVM builds draw as a bar.
 *
 * One row set: a feature is keyed once per vocabulary, drawn once, and no host set hides a row from a
 * build. What a host cannot answer it says through its snapshot values or through what its dispatch
 * handles — never by a different page. This is an inventory, not a renderer: it states which keys
 * exist, in what order, under which heading. A host supplies the words, the state and the dispatch;
 * nothing here can carry platform text or a platform handle. The guards in
 * `scripts/tests/test_vault_surface_catalogue.py` compare each host's page against this one.
 */
object VaultSurfaceCatalogue {
    const val QUICK_UNLOCK = "quickUnlock"
    const val SECURITY = "security"
    const val APPEARANCE = "appearance"
    const val VAULT = "vault"
    const val HARDWARE = "hardware"
    const val PREFERENCES = "preferences"
    const val BACKUP_POLICY = "backupPolicy"
    const val ABOUT = "about"
    const val BACKUP = "backup"
    const val IMPORT_EXPORT = "importExport"
    const val TRANSFER = "transfer"
    const val EMAIL_CLIENTS = "emailClients"
    const val LINKS = "links"

    /**
     * Rows that open one of the two *pages* instead of changing something. A page body never draws
     * them: the settings page must not offer a way into itself, and the backups page must not offer a
     * way into itself either.
     *
     * About is not one of them. It is an overlay page with no page body of its own, so a settings page
     * that offers it is not offering a way into itself.
     */
    val NAVIGATION: Set<String> = setOf("SETTINGS", "BACKUPS")

    private val rows: List<VaultSurfaceRow> = listOf(
        // ---- settings: the one row set every build draws.
        row("biometricUnlock", SurfacePage.SETTINGS, QUICK_UNLOCK),
        row("autoLock", SurfacePage.SETTINGS, SECURITY),
        row("passwordChange", SurfacePage.SETTINGS, SECURITY),
        row("panicActions", SurfacePage.SETTINGS, SECURITY),
        row("screenPrivacy", SurfacePage.SETTINGS, SECURITY),
        row("inputProtection", SurfacePage.SETTINGS, SECURITY),
        row("revealTimeout", SurfacePage.SETTINGS, SECURITY),
        row("cardLayout", SurfacePage.SETTINGS, VAULT),
        row("searchIncludes", SurfacePage.SETTINGS, VAULT),
        row("hideIssuer", SurfacePage.SETTINGS, VAULT),
        row("info", SurfacePage.SETTINGS, VAULT),
        row("info2", SurfacePage.SETTINGS, VAULT),
        row("storageLocation", SurfacePage.SETTINGS, VAULT),
        row("hardwareOath", SurfacePage.SETTINGS, HARDWARE),
        row("hardwareSeedCopy", SurfacePage.SETTINGS, HARDWARE),
        row("hardwareEnroll", SurfacePage.SETTINGS, HARDWARE),
        row("hardwareRemove", SurfacePage.SETTINGS, HARDWARE),
        row("vaultBehavior", SurfacePage.SETTINGS, APPEARANCE),
        row("singleTap", SurfacePage.SETTINGS, APPEARANCE),
        row("doubleTap", SurfacePage.SETTINGS, APPEARANCE),
        row("separateBackupPassword", SurfacePage.SETTINGS, BACKUP_POLICY),
        row("backupPasswordSource", SurfacePage.SETTINGS, BACKUP_POLICY),
        row("autoBackupMode", SurfacePage.SETTINGS, BACKUP_POLICY),
        row("backupFiles", SurfacePage.SETTINGS, BACKUP_POLICY),
        row("backupRetention", SurfacePage.SETTINGS, BACKUP_POLICY),
        row("backupFolder", SurfacePage.SETTINGS, BACKUP_POLICY),
        row("prefsExport", SurfacePage.SETTINGS, PREFERENCES),
        row("prefsImport", SurfacePage.SETTINGS, PREFERENCES),
        row("appearance", SurfacePage.SETTINGS, PREFERENCES),
        row("language", SurfacePage.SETTINGS, PREFERENCES),
        row("about", SurfacePage.SETTINGS, ABOUT),

        // ---- backups: the one row set every build draws.
        row("backupExport", SurfacePage.BACKUPS, BACKUP),
        row("backupImport", SurfacePage.BACKUPS, BACKUP),
        row("automaticBackup", SurfacePage.BACKUPS, BACKUP),
        row("backupTimestamp", SurfacePage.BACKUPS, BACKUP),
        row("csvExport", SurfacePage.BACKUPS, TRANSFER),
        row("archiveExport", SurfacePage.BACKUPS, TRANSFER),
        row("importPasswordsCsv", SurfacePage.BACKUPS, TRANSFER),
        row("uriImport", SurfacePage.BACKUPS, TRANSFER),
        row("qrCamera", SurfacePage.BACKUPS, TRANSFER),
        row("qrImageFromTools", SurfacePage.BACKUPS, TRANSFER),
        row("fairEmailExport", SurfacePage.BACKUPS, EMAIL_CLIENTS),
        row("fairEmailImport", SurfacePage.BACKUPS, EMAIL_CLIENTS),
        row("thunderbirdExport", SurfacePage.BACKUPS, EMAIL_CLIENTS),
        row("thunderbirdImport", SurfacePage.BACKUPS, EMAIL_CLIENTS),
        row("sshBossExport", SurfacePage.BACKUPS, LINKS),
        row("sshBossImport", SurfacePage.BACKUPS, LINKS),

        // ---- the Android/desktop tools list (`VaultTool`), in the order the shared pages show the
        // same features. The pages share a lower-case vocabulary; the bar keeps the upper-case tool
        // keys its dispatch already uses. One *order* across all three, and [FEATURES] names each
        // pair so the graphs stay comparable.
        row("BACKUPS", SurfacePage.TOOLS, BACKUP),
        row("EXPORT_ENCRYPTED", SurfacePage.TOOLS, BACKUP),
        row("RESTORE_ENCRYPTED", SurfacePage.TOOLS, BACKUP),
        row("AUTOMATIC_BACKUP", SurfacePage.TOOLS, BACKUP),
        row("BACKUP_TIMESTAMP", SurfacePage.TOOLS, BACKUP),
        row("EXPORT_PASSWORDS", SurfacePage.TOOLS, TRANSFER),
        row("EXPORT_ARCHIVES", SurfacePage.TOOLS, TRANSFER),
        row("IMPORT_PASSWORDS", SurfacePage.TOOLS, TRANSFER),
        row("IMPORT_URI", SurfacePage.TOOLS, TRANSFER),
        row("SCAN_QR", SurfacePage.TOOLS, TRANSFER),
        row("IMPORT_QR_IMAGE", SurfacePage.TOOLS, TRANSFER),
        row("EXPORT_EMAIL", SurfacePage.TOOLS, EMAIL_CLIENTS),
        row("IMPORT_EMAIL", SurfacePage.TOOLS, EMAIL_CLIENTS),
        row("EXPORT_THUNDERBIRD", SurfacePage.TOOLS, EMAIL_CLIENTS),
        row("IMPORT_THUNDERBIRD", SurfacePage.TOOLS, EMAIL_CLIENTS),
        row("EXPORT_SSHBOSS", SurfacePage.TOOLS, LINKS),
        row("IMPORT_SSHBOSS", SurfacePage.TOOLS, LINKS),
        row("QUICK_UNLOCK", SurfacePage.TOOLS, QUICK_UNLOCK),
        row("AUTO_LOCK", SurfacePage.TOOLS, SECURITY),
        row("CHANGE_PASSWORD", SurfacePage.TOOLS, SECURITY),
        row("CARD_LAYOUT", SurfacePage.TOOLS, VAULT),
        row("SEARCH_FIELDS", SurfacePage.TOOLS, VAULT),
        row("HIDE_ISSUER", SurfacePage.TOOLS, VAULT),
        row("STORAGE_LOCATION", SurfacePage.TOOLS, VAULT),
        row("HARDWARE_OATH", SurfacePage.TOOLS, HARDWARE),
        row("HARDWARE_COPY", SurfacePage.TOOLS, HARDWARE),
        row("ENROLL_HARDWARE_UNLOCK", SurfacePage.TOOLS, HARDWARE),
        row("REMOVE_HARDWARE_UNLOCK", SurfacePage.TOOLS, HARDWARE),
        row("EXPORT_PREFERENCES", SurfacePage.TOOLS, PREFERENCES),
        row("IMPORT_PREFERENCES", SurfacePage.TOOLS, PREFERENCES),
        row("APPEARANCE", SurfacePage.TOOLS, PREFERENCES),
        row("LANGUAGE", SurfacePage.TOOLS, PREFERENCES),
        row("SETTINGS", SurfacePage.TOOLS, ABOUT),
        row("ABOUT", SurfacePage.TOOLS, ABOUT)
    )

    /**
     * The same feature under two vocabularies: the tools-bar key to the shared page key.
     *
     * Kept so the order stays one statement and so the JVM hosts' dispatch can answer the pages'
     * lower-case keys with the tools' own commands. [toolKey] names a row of the tools bar for a page
     * key; [pageKey] names the page key for a tool.
     */
    val FEATURES: Map<String, String> = mapOf(
        "QUICK_UNLOCK" to "biometricUnlock",
        "AUTO_LOCK" to "autoLock",
        "CHANGE_PASSWORD" to "passwordChange",
        "CARD_LAYOUT" to "cardLayout",
        "SEARCH_FIELDS" to "searchIncludes",
        "HIDE_ISSUER" to "hideIssuer",
        "STORAGE_LOCATION" to "storageLocation",
        "HARDWARE_OATH" to "hardwareOath",
        "HARDWARE_COPY" to "hardwareSeedCopy",
        "ENROLL_HARDWARE_UNLOCK" to "hardwareEnroll",
        "REMOVE_HARDWARE_UNLOCK" to "hardwareRemove",
        "EXPORT_PREFERENCES" to "prefsExport",
        "IMPORT_PREFERENCES" to "prefsImport",
        "APPEARANCE" to "appearance",
        "LANGUAGE" to "language",
        "EXPORT_ENCRYPTED" to "backupExport",
        "RESTORE_ENCRYPTED" to "backupImport",
        "AUTOMATIC_BACKUP" to "automaticBackup",
        "BACKUP_TIMESTAMP" to "backupTimestamp",
        "EXPORT_PASSWORDS" to "csvExport",
        "EXPORT_ARCHIVES" to "archiveExport",
        "IMPORT_PASSWORDS" to "importPasswordsCsv",
        "IMPORT_URI" to "uriImport",
        "SCAN_QR" to "qrCamera",
        "IMPORT_QR_IMAGE" to "qrImageFromTools",
        "EXPORT_EMAIL" to "fairEmailExport",
        "IMPORT_EMAIL" to "fairEmailImport",
        "EXPORT_THUNDERBIRD" to "thunderbirdExport",
        "IMPORT_THUNDERBIRD" to "thunderbirdImport",
        "EXPORT_SSHBOSS" to "sshBossExport",
        "IMPORT_SSHBOSS" to "sshBossImport"
    )

    // Page-only navigation rows also have a tools-bar command. Keep this separate from FEATURES:
    // those rows are navigation, not settings/backup features, and must not become page rows.
    private val navigationTools: Map<String, String> = mapOf(
        "settings" to "SETTINGS",
        "backups" to "BACKUPS",
        "about" to "ABOUT"
    )
    private val pageByTool: Map<String, String> = FEATURES +
        navigationTools.entries.associate { (page, tool) -> tool to page }
    private val toolByPage: Map<String, String> = FEATURES.entries.associate { (tool, page) -> page to tool } +
        navigationTools

    private fun row(key: String, page: SurfacePage, section: String) = VaultSurfaceRow(key, page, section)

    /** Every row of [page], in display order. */
    fun rows(page: SurfacePage): List<VaultSurfaceRow> = rows.filter { it.page == page }

    /** The keys of [page], in display order. */
    fun keys(page: SurfacePage): List<String> = rows(page).map { it.key }

    /** The [section] id of a key, or null when the inventory does not declare it. */
    fun section(page: SurfacePage, key: String): String? =
        rows.firstOrNull { it.page == page && it.key == key }?.section

    /** The tools-bar key for a page key, including page-only navigation rows, or null when none exists. */
    fun toolKey(pageKey: String): String? = toolByPage[pageKey]

    /** The page key for a tools-bar key, or null when the tool has no page twin. */
    fun pageKey(toolKey: String): String? = pageByTool[toolKey]
}
