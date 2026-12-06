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
    /** Android's settings overview: its own rows, grouped into four sections. */
    SETTINGS_ANDROID(
        host = SurfaceHost.ANDROID,
        page = SurfacePage.SETTINGS,
        rowsFrom = SurfacePage.SETTINGS,
        sections = listOf(
            VaultSurfaceCatalogue.SECURITY,
            VaultSurfaceCatalogue.APPEARANCE,
            VaultSurfaceCatalogue.BACKUP_POLICY,
            VaultSurfaceCatalogue.SPECIAL
        )
    ),

    /** Android's backups page: the format rows, then the two actions. */
    BACKUPS_ANDROID(
        host = SurfaceHost.ANDROID,
        page = SurfacePage.BACKUPS,
        rowsFrom = SurfacePage.BACKUPS,
        sections = listOf(
            VaultSurfaceCatalogue.TYPE,
            VaultSurfaceCatalogue.BACKUP
        )
    ),

    /** The shared settings page Android and desktop now draw from the tools rows. */
    SETTINGS_DESKTOP(
        host = SurfaceHost.DESKTOP,
        page = SurfacePage.SETTINGS,
        rowsFrom = SurfacePage.TOOLS,
        sections = listOf(
            VaultSurfaceCatalogue.SECURITY,
            VaultSurfaceCatalogue.VAULT,
            VaultSurfaceCatalogue.HARDWARE,
            VaultSurfaceCatalogue.BACKUP_POLICY,
            VaultSurfaceCatalogue.PREFERENCES
        )
    ),

    /** The shared backups page, from the same rows. */
    BACKUPS_DESKTOP(
        host = SurfaceHost.DESKTOP,
        page = SurfacePage.BACKUPS,
        rowsFrom = SurfacePage.TOOLS,
        sections = listOf(
            VaultSurfaceCatalogue.BACKUP,
            VaultSurfaceCatalogue.TRANSFER,
            VaultSurfaceCatalogue.IMPORT_EXPORT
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
