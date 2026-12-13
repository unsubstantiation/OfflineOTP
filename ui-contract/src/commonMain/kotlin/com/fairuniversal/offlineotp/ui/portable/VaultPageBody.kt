package com.fairuniversal.offlineotp.ui.portable

/**
 * A secondary page as one host draws it: the inventory sections it shows, in what order, and which page's
 * rows they come from.
 *
 * The pages existed twice in this tree. [VaultSurfaceCatalogue] says which rows exist, on which page and in
 * what order; each host's page body then decides which of them it actually draws. Those decisions were
 * written in two places and stated nowhere: the desktop kept a list of section constants in `ui`, and
 * Android kept another list inline in `SettingsActivity` (plus a `section == BACKUP` filter in
 * `BackupActivity`). A section added to the inventory could therefore be stated, drawn by nobody, and leave
 * every guard green — and the two lists already disagreed, because the hosts group the same rows
 * differently: Android's settings page groups its own `SETTINGS` rows into four sections, the desktop groups
 * the `TOOLS` rows into five.
 *
 * This is that decision, in the contract, once per build. It says nothing about words, state or dispatch —
 * a host still supplies those — so the page a build draws is now a value a guard can compare instead of a
 * list embedded in an activity.
 */
enum class VaultPageBody(
    /** The build that draws this body. */
    val host: SurfaceHost,
    /** The page this body is. */
    val page: SurfacePage,
    /** The inventory page its rows come from. */
    val rowsFrom: SurfacePage,
    /** The sections of [rowsFrom] it draws, in display order. */
    val sections: List<String>,
    /**
     * Rows of [sections] this build does not draw.
     *
     * A build can state a presentation's rows and still not have one of them: the desktop's
     * automatic-backup dialog has no counterpart on the phone, which keeps the same policy as
     * settings rows. Without this the page would either draw a row that does nothing or the body
     * would claim rows the page never shows. The reason for each absence is prose about a build,
     * not text a host renders, so it is recorded beside the guard that checks it
     * (`test_vault_page_bodies.py`) rather than carried in this module.
     */
    val absent: List<String> = emptyList()
) {
    /**
     * Android's settings overview: the shared sections first, then this build's own preferences.
     *
     * Hardware sits between the security rows and the appearance rows because that is where it sits
     * on every other build; before this the phone had no hardware rows on its settings page at all,
     * even though `HardwareKeyActivity` answers all four commands.
     *
     * The vault section and the preferences section are the shared ones. Card layout, the search
     * fields, the storage location and the two preferences transfers were rows of this page's own —
     * `display` under appearance, `search` under appearance, `storage` and the two transfers under
     * backup policy — so the same settings sat in different sections, under different keys, here than
     * on the desktop and the iPhone. They are the shared rows now, in the shared sections, in the
     * shared order, and this build's appearance, backup-policy and special sections follow them.
     */
    SETTINGS_ANDROID(
        SurfaceHost.ANDROID,
        SurfacePage.SETTINGS,
        SurfacePage.SETTINGS,
        listOf(
            VaultSurfaceCatalogue.SECURITY,
            VaultSurfaceCatalogue.VAULT,
            VaultSurfaceCatalogue.HARDWARE,
            VaultSurfaceCatalogue.APPEARANCE,
            VaultSurfaceCatalogue.BACKUP_POLICY,
            VaultSurfaceCatalogue.PREFERENCES,
            VaultSurfaceCatalogue.SPECIAL
        )
    ),

    /**
     * Android's backups page, from the tools rows and grouped exactly like the shared page: the
     * encrypted-backup rows, the other formats, the email clients, then the OfflineOTP links.
     *
     * It used to draw two rows — export and restore — because everything else was reachable only
     * from the vault's tools bar; the transfers were one row away on a page the phone already had.
     * The rows come from the tools inventory rather than the shared page's own, because that is
     * where Android's dispatch and its translated words are (`VaultTool.label`); [FEATURES] names
     * each tool key's shared counterpart, so the two vocabularies state the same page.
     *
     * The one row it does not draw is the automatic-backup dialog: the phone has no counterpart to
     * it, and keeps the same policy as settings rows instead.
     */
    BACKUPS_ANDROID(
        SurfaceHost.ANDROID,
        SurfacePage.BACKUPS,
        SurfacePage.TOOLS,
        listOf(
            VaultSurfaceCatalogue.BACKUP,
            VaultSurfaceCatalogue.TRANSFER,
            VaultSurfaceCatalogue.EMAIL_CLIENTS,
            VaultSurfaceCatalogue.LINKS
        ),
        absent = listOf("AUTOMATIC_BACKUP")
    ),

    /**
     * The shared settings page the desktop draws from the tools rows.
     *
     * The sections — and the order of the rows inside them — are the ones the shared settings page
     * shows: security, vault, hardware, preferences. The backup-policy section left this page when the
     * rows were ordered like every other build's, because the one row it held here (the backup
     * timestamp toggle) is a backup row everywhere else and now sits on the backups page below.
     */
    SETTINGS_DESKTOP(
        SurfaceHost.DESKTOP,
        SurfacePage.SETTINGS,
        SurfacePage.TOOLS,
        listOf(
            VaultSurfaceCatalogue.SECURITY,
            VaultSurfaceCatalogue.VAULT,
            VaultSurfaceCatalogue.HARDWARE,
            VaultSurfaceCatalogue.PREFERENCES,
            VaultSurfaceCatalogue.ABOUT
        )
    ),

    /**
     * The shared backups page, from the same rows, grouped the way every build groups it: the
     * encrypted-backup rows, the other formats, the email clients, then the OfflineOTP links.
     *
     * It used to be three sections, with the email exports and the SSHBoss import sharing one "import
     * and export" heading — the only page where the same rows sat under a heading no other build had.
     */
    BACKUPS_DESKTOP(
        SurfaceHost.DESKTOP,
        SurfacePage.BACKUPS,
        SurfacePage.TOOLS,
        listOf(
            VaultSurfaceCatalogue.BACKUP,
            VaultSurfaceCatalogue.TRANSFER,
            VaultSurfaceCatalogue.EMAIL_CLIENTS,
            VaultSurfaceCatalogue.LINKS
        )
    );

    /** The rows of [rowsFrom] this build draws for [page], in inventory order, navigation rows excluded. */
    fun rows(): List<VaultSurfaceRow> = VaultSurfaceCatalogue.rows(rowsFrom, host)
        .filter { it.section in sections && it.key !in VaultSurfaceCatalogue.NAVIGATION && it.key !in absent }

    companion object {
        /**
         * Rows a build reaches without a page body: the vault's tools bar, and the two pages drawn over
         * the vault rather than inside it.
         *
         * Not every row of a build's inventory belongs to a page. The phone's tools bar opens auto-lock,
         * the card layout, the search fields, the issuer switch, the storage location, the hardware
         * dialogs, the preferences transfer and About — thirteen rows its pages do not draw and do not
         * lack. Stating them here is what separates "reached another way" from [absent] ("this build has
         * no counterpart"), and without it a row reachable from the bar would read as a row nobody draws.
         *
         * A build that draws its rows on pages ([SurfaceHost.DESKTOP]) has no entry: the map names only
         * what a page model cannot see.
         */
        val TOOLS_BAR: Map<SurfaceHost, Set<String>> = mapOf(
            SurfaceHost.ANDROID to setOf(
                "AUTO_LOCK", "CHANGE_PASSWORD", "CARD_LAYOUT", "SEARCH_FIELDS", "HIDE_ISSUER",
                "STORAGE_LOCATION", "HARDWARE_OATH", "HARDWARE_COPY", "ENROLL_HARDWARE_UNLOCK",
                "REMOVE_HARDWARE_UNLOCK", "EXPORT_PREFERENCES", "IMPORT_PREFERENCES", "ABOUT"
            )
        )

        /** The rows [host] reaches from its tools bar rather than from a page. */
        fun onToolsBar(host: SurfaceHost): Set<String> = TOOLS_BAR[host] ?: emptySet()

        /** The body [host] draws for [page], or null when that build has no such page. */
        fun of(host: SurfaceHost, page: SurfacePage): VaultPageBody? =
            values().firstOrNull { it.host == host && it.page == page }

        /** Every body one build draws, in declaration order. */
        fun of(host: SurfaceHost): List<VaultPageBody> = values().filter { it.host == host }
    }
}
