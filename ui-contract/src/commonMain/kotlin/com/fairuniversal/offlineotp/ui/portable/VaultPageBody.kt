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
    val sections: List<String>
) {
    /**
     * Android's settings overview: its own rows, grouped into five sections.
     *
     * Hardware sits between the security rows and the appearance rows because that is where it sits
     * on every other build; before this the phone had no hardware rows on its settings page at all,
     * even though `HardwareKeyActivity` answers all four commands.
     */
    SETTINGS_ANDROID(
        SurfaceHost.ANDROID,
        SurfacePage.SETTINGS,
        SurfacePage.SETTINGS,
        listOf(
            VaultSurfaceCatalogue.SECURITY,
            VaultSurfaceCatalogue.HARDWARE,
            VaultSurfaceCatalogue.APPEARANCE,
            VaultSurfaceCatalogue.BACKUP_POLICY,
            VaultSurfaceCatalogue.SPECIAL
        )
    ),

    /**
     * Android's backups page: the two actions. The format picker it carried offered one format
     * (password-encrypted), so it was a heading over a single selected row and nothing else.
     */
    BACKUPS_ANDROID(
        SurfaceHost.ANDROID,
        SurfacePage.BACKUPS,
        SurfacePage.BACKUPS,
        listOf(
            VaultSurfaceCatalogue.BACKUP
        )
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
     * It used to be three sections, with the email exports and the LinSCP import sharing one "import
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
        .filter { it.section in sections && it.key !in VaultSurfaceCatalogue.NAVIGATION }

    companion object {
        /** The body [host] draws for [page], or null when that build has no such page. */
        fun of(host: SurfaceHost, page: SurfacePage): VaultPageBody? =
            values().firstOrNull { it.host == host && it.page == page }

        /** Every body one build draws, in declaration order. */
        fun of(host: SurfaceHost): List<VaultPageBody> = values().filter { it.host == host }
    }
}
