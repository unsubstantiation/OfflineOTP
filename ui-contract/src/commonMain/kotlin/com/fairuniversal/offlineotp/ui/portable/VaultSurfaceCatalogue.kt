package com.fairuniversal.offlineotp.ui.portable

/** Which build shows a row. A row's host set is the whole truth about where it appears. */
enum class SurfaceHost { ANDROID, DESKTOP, IOS }

/**
 * The secondary surfaces a vault screen can open: the two pages every build navigates to, plus the
 * tools list that Android and desktop draw as a bar with a sheet (iOS folds those rows into
 * [BACKUPS]).
 */
enum class SurfacePage { SETTINGS, BACKUPS, TOOLS }

/**
 * One row of one page, and the builds that show it.
 *
 * The key is the identifier the host's own dispatch already uses, so a row can be rendered by the
 * shared page body and answered by the host without a translation table in between. Two hosts using
 * different keys for the same concept keep both keys here: that difference is what this inventory
 * exists to make visible, not to hide behind a rename.
 */
class VaultSurfaceRow(
    val key: String,
    val page: SurfacePage,
    val section: String,
    val hosts: Set<SurfaceHost>
) {
    fun on(host: SurfaceHost): Boolean = host in hosts
}

/**
 * Every row of the settings and backups pages, in display order, with the builds that show it.
 *
 * This is an inventory, not a renderer: it says which keys exist where and in what order. A host
 * supplies the words, the state and the dispatch for the keys it owns, so nothing here can carry
 * platform text or a platform handle. The guards in `scripts/tests/test_vault_surface_catalogue.py`
 * compare each host's own list against this one, so a row cannot be added to one build and forgotten
 * on another, and a key cannot be invented outside the inventory.
 */
object VaultSurfaceCatalogue {
    const val QUICK_UNLOCK = "quickUnlock"
    const val SECURITY = "security"
    const val APPEARANCE = "appearance"
    const val VAULT = "vault"
    const val HARDWARE = "hardware"
    const val PREFERENCES = "preferences"
    const val BACKUP_POLICY = "backupPolicy"
    const val SPECIAL = "special"
    const val ABOUT = "about"
    const val TYPE = "type"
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
     * that offers it is not offering a way into itself — and the iPhone has always drawn an About row
     * while the desktop, which had no row for it, could only reach About from its tools list.
     */
    val NAVIGATION: Set<String> = setOf("SETTINGS", "BACKUPS")

    private val ALL = SurfaceHost.values().toSet()
    private val JVM = setOf(SurfaceHost.ANDROID, SurfaceHost.DESKTOP)
    /** The two builds that open their settings as a page over the vault rather than as a window. */
    private val MOBILE = setOf(SurfaceHost.ANDROID, SurfaceHost.IOS)

    private val rows: List<VaultSurfaceRow> = listOf(
        // ---- settings: shared rows. iOS reads them all through VaultSettingsSurfaces.settings();
        // Android draws the five it has under the same keys — its card layout, search fields, storage
        // location and the two preferences transfers used to be its own rows (`display`, `search`,
        // `storage`, `exportPreferences`, `importPreferences`), which put the same setting in a
        // different place, under a different word, on each build. The keys are the shared ones now,
        // so the row and the feature meet on every page that draws them.
        row("biometric", SurfacePage.SETTINGS, QUICK_UNLOCK, setOf(SurfaceHost.IOS)),
        row("autoLock", SurfacePage.SETTINGS, SECURITY, ALL),
        row("passwordChange", SurfacePage.SETTINGS, SECURITY, setOf(SurfaceHost.IOS)),
        row("cardLayout", SurfacePage.SETTINGS, VAULT, MOBILE),
        row("searchIncludes", SurfacePage.SETTINGS, VAULT, MOBILE),
        row("hideIssuer", SurfacePage.SETTINGS, VAULT, setOf(SurfaceHost.IOS)),
        row("info", SurfacePage.SETTINGS, VAULT, setOf(SurfaceHost.IOS)),
        row("info2", SurfacePage.SETTINGS, VAULT, setOf(SurfaceHost.IOS)),
        row("storageLocation", SurfacePage.SETTINGS, VAULT, MOBILE),
        // The hardware page is one activity on Android (`HardwareKeyActivity`) and one surface on
        // iOS; both builds reach it from these four rows, so the rows share a key instead of the two
        // builds inventing one each. The desktop answers the same four commands from its own tools
        // rows (`ENROLL_HARDWARE_UNLOCK`, `HARDWARE_OATH`, …), which is why it is not a host here.
        row("hardwareOath", SurfacePage.SETTINGS, HARDWARE, setOf(SurfaceHost.ANDROID, SurfaceHost.IOS)),
        row("hardwareSeedCopy", SurfacePage.SETTINGS, HARDWARE, setOf(SurfaceHost.ANDROID, SurfaceHost.IOS)),
        row("hardwareEnroll", SurfacePage.SETTINGS, HARDWARE, setOf(SurfaceHost.ANDROID, SurfaceHost.IOS)),
        row("hardwareRemove", SurfacePage.SETTINGS, HARDWARE, setOf(SurfaceHost.ANDROID, SurfaceHost.IOS)),
        row("prefsExport", SurfacePage.SETTINGS, PREFERENCES, MOBILE),
        row("prefsImport", SurfacePage.SETTINGS, PREFERENCES, MOBILE),
        // The one appearance switch, drawn by the iPhone; the desktop draws the same switch as the
        // tools-row APPEARANCE. The phone keeps its own theme rows (`themeMode`, `blackAuto`,
        // `theme`, under PREFERENCES) by recorded decision — its storage stays
        // `pref_theme_mode`/`pref_theme`/`pref_theme_black_auto` and the shared switch cannot write
        // it (docs/settings-feature-parity-2026-11-20.md, `theme`).
        row("appearance", SurfacePage.SETTINGS, PREFERENCES, setOf(SurfaceHost.IOS)),
        // The per-app language override (`pref_lang`), the same key and value list on every build
        // that draws the row. Windows draws the same feature as the tools-row LANGUAGE; the row
        // itself is phone-only because the desktop reaches these rows through the tools inventory.
        row("language", SurfacePage.SETTINGS, PREFERENCES, setOf(SurfaceHost.ANDROID)),
        // The phone's own theme controls, drawn beside the shared `appearance` switch rather than
        // inside it: their storage is `pref_theme_mode`/`pref_theme`/`pref_theme_black_auto`, which
        // stays its own by recorded decision (docs/settings-feature-parity-2026-11-20.md, `theme`).
        // The desktop and the iPhone draw the shared switch instead, which is why these are not ALL.
        row("themeMode", SurfacePage.SETTINGS, PREFERENCES, setOf(SurfaceHost.ANDROID)),
        row("blackAuto", SurfacePage.SETTINGS, PREFERENCES, setOf(SurfaceHost.ANDROID)),
        row("theme", SurfacePage.SETTINGS, PREFERENCES, setOf(SurfaceHost.ANDROID)),
        row("about", SurfacePage.SETTINGS, ABOUT, setOf(SurfaceHost.IOS)),

        // ---- settings: the Android preference page. These are app preferences (OS surfaces,
        // backup policy); no other build has an equivalent row yet, so they are Android-only by
        // fact, not by preference.
        row("authentication", SurfacePage.SETTINGS, SECURITY, setOf(SurfaceHost.ANDROID)),
        row("encryption", SurfacePage.SETTINGS, SECURITY, setOf(SurfaceHost.ANDROID)),
        row("biometricUnlock", SurfacePage.SETTINGS, SECURITY, setOf(SurfaceHost.ANDROID)),
        row("panicActions", SurfacePage.SETTINGS, SECURITY, setOf(SurfaceHost.ANDROID)),
        row("screenPrivacy", SurfacePage.SETTINGS, SECURITY, setOf(SurfaceHost.ANDROID)),
        row("inputProtection", SurfacePage.SETTINGS, SECURITY, setOf(SurfaceHost.ANDROID)),
        row("revealTimeout", SurfacePage.SETTINGS, SECURITY, setOf(SurfaceHost.ANDROID)),
        row("vaultBehavior", SurfacePage.SETTINGS, APPEARANCE, setOf(SurfaceHost.ANDROID)),
        row("tagBehavior", SurfacePage.SETTINGS, APPEARANCE, setOf(SurfaceHost.ANDROID)),
        row("singleTap", SurfacePage.SETTINGS, APPEARANCE, setOf(SurfaceHost.ANDROID)),
        row("doubleTap", SurfacePage.SETTINGS, APPEARANCE, setOf(SurfaceHost.ANDROID)),
        row("backupBroadcasts", SurfacePage.SETTINGS, BACKUP_POLICY, setOf(SurfaceHost.ANDROID)),
        row("separateBackupPassword", SurfacePage.SETTINGS, BACKUP_POLICY, setOf(SurfaceHost.ANDROID)),
        row("backupPasswordSource", SurfacePage.SETTINGS, BACKUP_POLICY, setOf(SurfaceHost.ANDROID)),
        row("autoBackupMode", SurfacePage.SETTINGS, BACKUP_POLICY, setOf(SurfaceHost.ANDROID)),
        row("backupFiles", SurfacePage.SETTINGS, BACKUP_POLICY, setOf(SurfaceHost.ANDROID)),
        row("backupRetention", SurfacePage.SETTINGS, BACKUP_POLICY, setOf(SurfaceHost.ANDROID)),
        row("backupFolder", SurfacePage.SETTINGS, BACKUP_POLICY, setOf(SurfaceHost.ANDROID)),
        row("specialFeatures", SurfacePage.SETTINGS, SPECIAL, setOf(SurfaceHost.ANDROID)),
        row("resetKeyStore", SurfacePage.SETTINGS, SPECIAL, setOf(SurfaceHost.ANDROID)),

        // ---- backups. iOS states the shared page's rows under its own keys; Android draws the tools
        // rows of the same features under the same four sections (see `VaultPageBody.BACKUPS_ANDROID`),
        // so it states no keys of its own here any more. Android used to draw a format picker above its
        // two actions; encrypted is the only format since the older export was dropped, so the
        // "choice" was a one-item list and is gone.
        row("backupExport", SurfacePage.BACKUPS, BACKUP, setOf(SurfaceHost.IOS)),
        row("backupImport", SurfacePage.BACKUPS, BACKUP, setOf(SurfaceHost.IOS)),
        row("automaticBackup", SurfacePage.BACKUPS, BACKUP, setOf(SurfaceHost.IOS)),
        row("backupTimestamp", SurfacePage.BACKUPS, BACKUP, setOf(SurfaceHost.IOS)),
        row("csvExport", SurfacePage.BACKUPS, TRANSFER, setOf(SurfaceHost.IOS)),
        row("archiveExport", SurfacePage.BACKUPS, TRANSFER, setOf(SurfaceHost.IOS)),
        row("importPasswordsCsv", SurfacePage.BACKUPS, TRANSFER, setOf(SurfaceHost.IOS)),
        row("uriImport", SurfacePage.BACKUPS, TRANSFER, setOf(SurfaceHost.IOS)),
        row("qrCamera", SurfacePage.BACKUPS, TRANSFER, setOf(SurfaceHost.IOS)),
        row("qrImageFromTools", SurfacePage.BACKUPS, TRANSFER, setOf(SurfaceHost.IOS)),
        row("fairEmailExport", SurfacePage.BACKUPS, EMAIL_CLIENTS, setOf(SurfaceHost.IOS)),
        row("fairEmailImport", SurfacePage.BACKUPS, EMAIL_CLIENTS, setOf(SurfaceHost.IOS)),
        row("thunderbirdExport", SurfacePage.BACKUPS, EMAIL_CLIENTS, setOf(SurfaceHost.IOS)),
        row("thunderbirdImport", SurfacePage.BACKUPS, EMAIL_CLIENTS, setOf(SurfaceHost.IOS)),
        row("sshBossExport", SurfacePage.BACKUPS, LINKS, setOf(SurfaceHost.IOS)),
        row("sshBossImport", SurfacePage.BACKUPS, LINKS, setOf(SurfaceHost.IOS)),

        // ---- the Android/desktop tools list (VaultTool), in the order the shared settings and
        // backups pages show the same features. One vocabulary per presentation, but one *order*
        // for all of them: the desktop's page draws these rows, so a row that moved here moved on
        // the desktop's settings or backups page too. [FEATURES] names each pair, and
        // `test_vault_surface_catalogue.py` fails if a pair drifts apart again.
        row("BACKUPS", SurfacePage.TOOLS, BACKUP, JVM),
        row("EXPORT_ENCRYPTED", SurfacePage.TOOLS, BACKUP, JVM),
        row("RESTORE_ENCRYPTED", SurfacePage.TOOLS, BACKUP, JVM),
        row("AUTOMATIC_BACKUP", SurfacePage.TOOLS, BACKUP, JVM),
        row("BACKUP_TIMESTAMP", SurfacePage.TOOLS, BACKUP, JVM),
        row("EXPORT_PASSWORDS", SurfacePage.TOOLS, TRANSFER, JVM),
        row("EXPORT_ARCHIVES", SurfacePage.TOOLS, TRANSFER, JVM),
        row("IMPORT_PASSWORDS", SurfacePage.TOOLS, TRANSFER, JVM),
        row("IMPORT_URI", SurfacePage.TOOLS, TRANSFER, JVM),
        row("EXPORT_EMAIL", SurfacePage.TOOLS, EMAIL_CLIENTS, JVM),
        row("IMPORT_EMAIL", SurfacePage.TOOLS, EMAIL_CLIENTS, JVM),
        row("EXPORT_THUNDERBIRD", SurfacePage.TOOLS, EMAIL_CLIENTS, JVM),
        row("IMPORT_THUNDERBIRD", SurfacePage.TOOLS, EMAIL_CLIENTS, JVM),
        row("EXPORT_SSHBOSS", SurfacePage.TOOLS, LINKS, JVM),
        row("IMPORT_SSHBOSS", SurfacePage.TOOLS, LINKS, JVM),
        row("AUTO_LOCK", SurfacePage.TOOLS, SECURITY, JVM),
        row("CHANGE_PASSWORD", SurfacePage.TOOLS, SECURITY, JVM),
        row("CARD_LAYOUT", SurfacePage.TOOLS, VAULT, JVM),
        row("SEARCH_FIELDS", SurfacePage.TOOLS, VAULT, JVM),
        // The iPhone has had a "hide issuer" row on its settings page all along, next to the card
        // layout it belongs with; the desktop could only reach the same setting from its card-layout
        // dialog, so it stated no row for it. It is a row of its own now.
        row("HIDE_ISSUER", SurfacePage.TOOLS, VAULT, JVM),
        row("STORAGE_LOCATION", SurfacePage.TOOLS, VAULT, JVM),
        row("HARDWARE_OATH", SurfacePage.TOOLS, HARDWARE, JVM),
        row("HARDWARE_COPY", SurfacePage.TOOLS, HARDWARE, JVM),
        row("ENROLL_HARDWARE_UNLOCK", SurfacePage.TOOLS, HARDWARE, JVM),
        row("REMOVE_HARDWARE_UNLOCK", SurfacePage.TOOLS, HARDWARE, JVM),
        row("EXPORT_PREFERENCES", SurfacePage.TOOLS, PREFERENCES, JVM),
        row("IMPORT_PREFERENCES", SurfacePage.TOOLS, PREFERENCES, JVM),
        // The desktop draws the appearance switch and the language override as settings rows; the
        // phone draws the same two features from the settings inventory (`appearance`, `language`),
        // which is why these two rows are desktop-only here and paired in FEATURES.
        row("APPEARANCE", SurfacePage.TOOLS, PREFERENCES, setOf(SurfaceHost.DESKTOP)),
        row("LANGUAGE", SurfacePage.TOOLS, PREFERENCES, setOf(SurfaceHost.DESKTOP)),
        row("SETTINGS", SurfacePage.TOOLS, ABOUT, JVM),
        row("ABOUT", SurfacePage.TOOLS, ABOUT, JVM)
    )

    /**
     * The same feature under two vocabularies: the desktop's tool key to the shared page's key.
     *
     * The desktop reaches these operations from its tools list (upper-case keys) while the settings
     * and backups pages use the lower-case keys every other build uses. Keeping both keys is
     * deliberate — each host's dispatch answers its own — but keeping them *apart* is what let the
     * desktop's page order drift: its security section read `passwordChange, autoLock` where the
     * shared page read `autoLock, passwordChange`, its vault section put the storage row first where
     * the shared page puts it last, and its hardware section ran enroll→remove→copy→oath against
     * every other build's oath→copy→enroll→remove. The pairs are named here so the order can be a
     * single statement: `test_vault_surface_catalogue.py` compares the two vocabulary orders through
     * this map and fails when a row moves on one build only.
     */
    val FEATURES: Map<String, String> = mapOf(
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
        "EXPORT_EMAIL" to "fairEmailExport",
        "IMPORT_EMAIL" to "fairEmailImport",
        "EXPORT_THUNDERBIRD" to "thunderbirdExport",
        "IMPORT_THUNDERBIRD" to "thunderbirdImport",
        "EXPORT_SSHBOSS" to "sshBossExport",
        "IMPORT_SSHBOSS" to "sshBossImport"
    )

    private fun row(key: String, page: SurfacePage, section: String, hosts: Set<SurfaceHost>) =
        VaultSurfaceRow(key, page, section, hosts)

    /** Every row of [page], in display order. */
    fun rows(page: SurfacePage): List<VaultSurfaceRow> = rows.filter { it.page == page }

    /** The rows of [page] that [host] shows, in display order. */
    fun rows(page: SurfacePage, host: SurfaceHost): List<VaultSurfaceRow> =
        rows.filter { it.page == page && it.on(host) }

    /** The keys of [page] that [host] shows, in display order. */
    fun keys(page: SurfacePage, host: SurfaceHost): List<String> =
        rows(page, host).map { it.key }

    /** The [section] id of a key, or null when the inventory does not declare it. */
    fun section(page: SurfacePage, key: String): String? =
        rows.firstOrNull { it.page == page && it.key == key }?.section

    /** The host set of a key, or null when the inventory does not declare it. */
    fun hosts(page: SurfacePage, key: String): Set<SurfaceHost>? =
        rows.firstOrNull { it.page == page && it.key == key }?.hosts
}
