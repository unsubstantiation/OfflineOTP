package com.fairuniversal.offlineotp.ui.portable

import kotlin.test.*

/**
 * The page bodies, checked against the inventory they draw.
 *
 * A body names sections and the inventories its rows come from; the inventory names rows. Nothing
 * in the type system makes those agree, and that is exactly how a section could be added to the
 * catalogue and drawn by nobody. These tests are the agreement, for every build that draws a page,
 * and the second group is the point of the collapse: every build is handed the same body, and the
 * only reason a row can be missing from a drawn page is a capability its host does not have.
 */
class VaultPageBodyTest {

    /** Every row of [body]'s inventories in [section], in catalogue order. */
    private fun inventoryOrder(body: VaultPageBody, section: String): List<String> =
        body.rowPages
            .flatMap { VaultSurfaceCatalogue.rows(it) }
            .filter { it.section == section && it.key !in VaultSurfaceCatalogue.NAVIGATION }
            .map { it.key }

    @Test fun everyBodyDrawsSectionsThatHoldARow() {
        VaultPageBody.values().forEach { body ->
            assertTrue(body.sections.isNotEmpty(), "${body.page} draws no section")
            body.sections.forEach { section ->
                assertTrue(
                    inventoryOrder(body, section).isNotEmpty(),
                    "${body.page} draws $section, which has no row in ${body.rowPages}"
                )
            }
        }
    }

    @Test fun withinASectionTheInventoryDecidesTheOrder() {
        // Which sections come first is the page's own decision — the shared settings page opens with
        // security where the inventory reaches hardware first — but inside one section the inventory
        // is the order, so a row cannot be reordered by a host.
        VaultPageBody.values().forEach { body ->
            body.sections.forEach { section ->
                val drawn = body.rows().filter { it.section == section }.map { it.key }
                assertEquals(inventoryOrder(body, section), drawn, "${body.page} reorders $section")
            }
        }
    }

    @Test fun everyBuildDrawsTheSameBodiesAndTheSameRows() {
        // The row set is one statement: every build gets both bodies and the rows they draw, and no
        // row is reachable on one build only because its page listed a different inventory.
        assertEquals(
            VaultPageBody.values().toSet(),
            VaultPageBody.of().toSet(),
            "a build is handed a subset of the bodies"
        )
        listOf(SurfacePage.SETTINGS, SurfacePage.BACKUPS).forEach { page ->
            val body = VaultPageBody.of(page) ?: return@forEach
            val stated = body.rows().map { it.key }.toSet()
            VaultSurfaceCatalogue.rows(page).forEach { row ->
                assertTrue(stated.contains(row.key), "${page}'s body does not state ${row.key}")
            }
        }
        // And a tools row reaches a build either through a twin on a page or through the bar,
        // never by disappearing: the bar is the one route that is not a page.
        val statedAnywhere = VaultPageBody.values().flatMap { body -> body.rows().map { it.key } }
            .mapNotNull { VaultSurfaceCatalogue.toolKey(it) }.toSet()
        VaultSurfaceCatalogue.rows(SurfacePage.TOOLS)
            .filter { it.key !in VaultSurfaceCatalogue.NAVIGATION }
            .forEach { row ->
                assertTrue(
                    row.key in statedAnywhere || row.key in VaultPageBody.TOOLS_BAR,
                    "${row.key} has no route on any build"
                )
            }
    }

    @Test fun noPageDrawsOneFeatureUnderTwoKeys() {
        // A feature reaches the page under one key. When the phone's settings page kept `display`
        // beside the shared `cardLayout` — or `storage` beside `storageLocation` — the same setting
        // was drawn twice, in two sections, and each copy looked right on its own. The same trap
        // applies to an inventory pair: stating both vocabularies of one feature fails here.
        VaultPageBody.values().forEach { body ->
            val keys = body.rows().map { it.key }.toSet()
            VaultSurfaceCatalogue.FEATURES.forEach { (tool, shared) ->
                assertFalse(
                    tool in keys && shared in keys,
                    "${body.page} draws $tool and $shared, one feature under two keys"
                )
            }
        }
    }

    @Test fun aToolsBarRowIsReachedAnotherWayAndNotByAPageToo() {
        // The bar is not a second copy of a page: a row on it must be a row the bar really has,
        // must not be drawn by a body, and must not be a way into another page.
        val offered = VaultSurfaceCatalogue.rows(SurfacePage.TOOLS).map { it.key }.toSet()
        val drawn = VaultPageBody.values().flatMap { body -> body.rows().map { it.key } }.toSet()
        VaultPageBody.TOOLS_BAR.forEach { key ->
            assertTrue(offered.contains(key), "the bar offers $key it does not have")
            val pageKey = VaultSurfaceCatalogue.pageKey(key)
            // A twin: the feature drawn under its page key. Every FEATURES pair is drawn by a page
            // (the page is the union), so the assertion is that the *tools* key is not drawn.
            assertFalse(key in drawn, "the bar draws its own keys on a page")
            if (pageKey != null) assertTrue(pageKey in drawn, "the bar's $key has no page twin")
            assertFalse(
                key in VaultSurfaceCatalogue.NAVIGATION,
                "the bar puts $key on its tools bar and it is a navigation row"
            )
        }
    }

    @Test fun everyBackupsRowStaysOnThePage() {
        // The backups page draws every row; enablement comes from the snapshot. The tools bar's
        // `AUTOMATIC_BACKUP` is not on the bar — the row lives on the page.
        assertTrue(VaultPageBody.BACKUPS.rows().any { it.key == "automaticBackup" })
        assertFalse("AUTOMATIC_BACKUP" in VaultPageBody.TOOLS_BAR)
        val drawn = BackupOverviewProjection.groups(
            BackupOverviewSnapshot(ready = true, exportEnabled = true, restoreEnabled = true),
            locale = null,
            label = { it }
        ).flatMap { it.items }.map { it.key }
        assertEquals(VaultPageBody.BACKUPS.rows().map { it.key }, drawn)
    }

    @Test fun aRowSitsOnOnePageOrOnNoneAndNeverOnTwo() {
        val drawn = VaultPageBody.values().flatMap { body -> body.rows().map { it.key } }
        assertEquals(drawn.size, drawn.distinct().size, "a row is drawn on two pages")
    }

    @Test fun aBodyIsFoundByPage() {
        assertEquals(VaultPageBody.SETTINGS, VaultPageBody.of(SurfacePage.SETTINGS))
        assertEquals(VaultPageBody.BACKUPS, VaultPageBody.of(SurfacePage.BACKUPS))
        assertNull(VaultPageBody.of(SurfacePage.TOOLS), "the tools list is not a page body")
        assertEquals(2, VaultPageBody.of().size)
    }

    @Test fun theNavigationRowsAreTheOnlyOnesNoPageDraws() {
        VaultPageBody.values().forEach { body ->
            val drawn = body.rows().map { it.key }
            VaultSurfaceCatalogue.NAVIGATION.forEach { key ->
                assertFalse(drawn.contains(key), "${body.page} draws the way into $key's page")
            }
        }
    }
}
