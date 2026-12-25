package com.fairuniversal.offlineotp.ui.portable

/**
 * A secondary page's sections and source pages — one statement for every build.
 *
 * One row set on every page: [VaultPageBody.SETTINGS] and [VaultPageBody.BACKUPS] draw the same rows
 * in the same order under the same headings on the phone, on the desktop and on the iPhone. A host
 * that cannot answer a row says so through its snapshot values or through its dispatch, never with a
 * different page.
 */
enum class VaultPageBody(
    /** The page this body is. */
    val page: SurfacePage,
    /** The inventories the rows come from, in display order. */
    val rowPages: List<SurfacePage>,
    /** The sections drawn, in display order. */
    val sections: List<String>
) {
    /**
     * The settings page: quick unlock, security, vault, hardware, appearance, backup policy,
     * preferences, the special-features section and About, from the settings inventory.
     *
     * One vocabulary too. The settings inventory keys a feature once (`cardLayout`), and the tools
     * bar's key for the same feature (`CARD_LAYOUT`) stays on the bar; drawing both would be one
     * setting under two keys. A host that answers the bar's vocabulary reaches these rows through
     * [VaultSurfaceCatalogue.FEATURES].
     */
    SETTINGS(
        SurfacePage.SETTINGS,
        listOf(SurfacePage.SETTINGS),
        listOf(
            VaultSurfaceCatalogue.QUICK_UNLOCK,
            VaultSurfaceCatalogue.SECURITY,
            VaultSurfaceCatalogue.VAULT,
            VaultSurfaceCatalogue.HARDWARE,
            VaultSurfaceCatalogue.APPEARANCE,
            VaultSurfaceCatalogue.BACKUP_POLICY,
            VaultSurfaceCatalogue.PREFERENCES,
            VaultSurfaceCatalogue.ABOUT
        )
    ),

    /**
     * The backups page: encrypted backups, the other formats, the email clients and the links,
     * from the backups inventory every build draws.
     *
     * The automatic-backup row is stated here for every build, and every build's dispatch answers
     * it: the phone hands the row to its vault screen, which runs the same shared
     * automatic-backup form the desktop runs, over the phone's own backup engine.
     */
    BACKUPS(
        SurfacePage.BACKUPS,
        listOf(SurfacePage.BACKUPS),
        listOf(
            VaultSurfaceCatalogue.BACKUP,
            VaultSurfaceCatalogue.TRANSFER,
            VaultSurfaceCatalogue.EMAIL_CLIENTS,
            VaultSurfaceCatalogue.LINKS
        )
    );

    /** The rows of [rowPages] this page draws, in inventory order, navigation rows excluded. */
    fun rows(): List<VaultSurfaceRow> = rowPages.asSequence()
        .flatMap { VaultSurfaceCatalogue.rows(it).asSequence() }
        .filter { it.section in sections && it.key !in VaultSurfaceCatalogue.NAVIGATION }
        .toList()

    companion object {
        /** The page every build draws for [page], or null when there is none. */
        fun of(page: SurfacePage): VaultPageBody? = values().firstOrNull { it.page == page }

        /** Every body, in declaration order. */
        fun of(): List<VaultPageBody> = values().toList()
    }
}
