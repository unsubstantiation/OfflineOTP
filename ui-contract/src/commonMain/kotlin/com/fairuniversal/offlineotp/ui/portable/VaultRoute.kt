package com.fairuniversal.offlineotp.ui.portable

/**
 * The pages the vault can navigate to, named once for every host.
 *
 * Desktop draws a route as a page over the vault, Android opens the same shared page in its own
 * window; the route identity, its page body and the one-field back policy are common code, so a
 * host cannot invent a route or reorder the way back. The host still owns the window it puts the
 * page in — that is the platform difference, not a navigation one.
 */
enum class VaultRoute(val page: SurfacePage) {
    SETTINGS(SurfacePage.SETTINGS),
    BACKUPS(SurfacePage.BACKUPS);

    /** The shared page body this route draws. */
    val body: VaultPageBody get() = VaultPageBody.of(page) ?: VaultPageBody.SETTINGS

    companion object {
        /** The route that opens [page], or null when the page is not a route. */
        fun of(page: SurfacePage): VaultRoute? = entries.firstOrNull { it.page == page }

        /** Every route, in the order the pages are offered to a user. */
        fun order(): List<VaultRoute> = listOf(SETTINGS, BACKUPS)
    }
}
