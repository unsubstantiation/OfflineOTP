package com.fairuniversal.offlineotp.ui.portable

/**
 * A secondary page's sections and source pages — one statement for every build.
 *
 * The pages used to exist once per host: Android read its settings rows from the settings
 * inventory, the desktop read the same features from the tools inventory, and each kept its own
 * section list in an Activity or in `ui`. That made the row *set* a build decision: a settings row
 * added to one host could not appear on the other, the two pages ordered their sections
 * differently, and a row one host could not draw was listed as absent instead of being stated once.
 *
 * A body now names the page, the inventories its rows come from and the sections it draws, in
 * order. Rows are filtered at render time by whether the host supplied a value or an action for
 * them ([sharedPageGroups]), so a row is present because the capability exists, not because a host
 * happened to list it. Both JVM hosts use [SETTINGS] and [BACKUPS]; the old per-host names remain as
 * names. There is no per-build body and no per-build alias of one: a host that cannot answer a row
 * says so with a capability, not with a different page.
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
     * The settings page: security, vault, hardware, appearance, backup policy, preferences, the
     * special-features section and About, from the settings inventory.
     *
     * One vocabulary too. The settings inventory keys a feature once (`cardLayout`), and the tools
     * bar's key for the same feature (`CARD_LAYOUT`) stays on the bar; drawing both would be one
     * setting under two keys, which is what this page was collapsed to avoid. A host that answers
     * the bar's vocabulary reaches these rows through [VaultSurfaceCatalogue.FEATURES].
     */
    SETTINGS(
        SurfacePage.SETTINGS,
        listOf(SurfacePage.SETTINGS),
        listOf(
            VaultSurfaceCatalogue.SECURITY,
            VaultSurfaceCatalogue.VAULT,
            VaultSurfaceCatalogue.HARDWARE,
            VaultSurfaceCatalogue.APPEARANCE,
            VaultSurfaceCatalogue.BACKUP_POLICY,
            VaultSurfaceCatalogue.PREFERENCES,
            VaultSurfaceCatalogue.SPECIAL,
            VaultSurfaceCatalogue.ABOUT
        )
    ),

    /**
     * The backups page: encrypted backups, the other formats, the email clients and the OfflineOTP
     * links, from the tools inventory both JVM hosts dispatch.
     *
     * The automatic-backup row is stated here for every build, and every build's projection
     * answers it: the phone hands the row to its vault screen, which runs the same shared
     * automatic-backup form the desktop runs, over the phone's own backup engine.
     */
    BACKUPS(
        SurfacePage.BACKUPS,
        listOf(SurfacePage.TOOLS),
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
        /** The page every JVM build draws for [page], or null when there is none. */
        fun of(page: SurfacePage): VaultPageBody? = values().firstOrNull { it.page == page }

        /** Kept for callers that used to name a build; every host now draws the same body. */
        fun of(host: SurfaceHost, page: SurfacePage): VaultPageBody? = of(page)

        /** Every body, in declaration order. */
        fun of(host: SurfaceHost): List<VaultPageBody> = values().toList()

        /**
         * Rows a build also reaches from its tools bar, in the tools vocabulary.
         *
         * The bar is the phone's shortcut list: it keys the same features the settings page draws
         * under its shared keys (`CARD_LAYOUT` for `cardLayout`), and the hardware/preferences rows
         * it is the only route to. Kept so the catalogue guards can prove every row has a route.
         */
        val TOOLS_BAR: Map<SurfaceHost, Set<String>> = mapOf(
            SurfaceHost.ANDROID to setOf(
                "AUTO_LOCK", "CHANGE_PASSWORD", "CARD_LAYOUT", "SEARCH_FIELDS", "HIDE_ISSUER",
                "STORAGE_LOCATION", "HARDWARE_OATH", "HARDWARE_COPY", "ENROLL_HARDWARE_UNLOCK",
                "REMOVE_HARDWARE_UNLOCK", "EXPORT_PREFERENCES", "IMPORT_PREFERENCES", "ABOUT",
                "APPEARANCE", "LANGUAGE"
            )
        )

        /** The rows [host] reaches from its tools bar rather than from a page. */
        fun onToolsBar(host: SurfaceHost): Set<String> = TOOLS_BAR[host] ?: emptySet()
    }
}
