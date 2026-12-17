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
    private val drawingHosts = listOf(SurfaceHost.ANDROID, SurfaceHost.DESKTOP)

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

    @Test fun everyBuildIsHandedTheSameBodyAndTheSameRows() {
        // The directive this class exists for: the row set is one statement. Both JVM hosts get the
        // same bodies, the old per-host names are aliases rather than second statements, and no row
        // is reachable on one build only because its page listed a different inventory.
        assertEquals(VaultPageBody.of(SurfaceHost.ANDROID), VaultPageBody.of(SurfaceHost.DESKTOP))
        assertEquals(
            VaultPageBody.of(SurfaceHost.ANDROID),
            VaultPageBody.values().toList(),
            "a build is handed a subset of the bodies"
        )
        // Every row a page inventory offers either JVM build is stated by that page's body. This is
        // the directive at its narrowest: no settings or backups row can exist for one host only.
        drawingHosts.forEach { host ->
            listOf(SurfacePage.SETTINGS, SurfacePage.BACKUPS).forEach { page ->
                val body = VaultPageBody.of(page) ?: return@forEach
                val stated = body.rows().map { it.key }.toSet()
                VaultSurfaceCatalogue.rows(page, host).forEach { row ->
                    assertTrue(stated.contains(row.key), "$host offers ${row.key} and ${page}'s body does not state it")
                }
            }
        }
        // And a tools row reaches a build either through a body or through the bar, never by
        // disappearing: the phone's bar is the one route that is not a page.
        val statedAnywhere = VaultPageBody.values().flatMap { body -> body.rows().map { it.key } }.toSet()
        VaultSurfaceCatalogue.rows(SurfacePage.TOOLS, SurfaceHost.ANDROID)
            .filter { it.key !in VaultSurfaceCatalogue.NAVIGATION }
            .forEach { row ->
                assertTrue(
                    row.key in statedAnywhere || row.key in VaultPageBody.onToolsBar(SurfaceHost.ANDROID),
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
        // The bar is not a second copy of a page: a row declared there must be a row the build really
        // has, must not be drawn by a body, and must not be a way into another page.
        VaultPageBody.TOOLS_BAR.forEach { (host, keys) ->
            val offered = VaultSurfaceCatalogue.rows(SurfacePage.TOOLS, host).map { it.key }.toSet()
            val drawn = VaultPageBody.of(host).flatMap { body -> body.rows().map { it.key } }.toSet()
            keys.forEach { key ->
                assertTrue(offered.contains(key), "$host puts $key on its tools bar and offers no such row")
                assertFalse(drawn.contains(key), "$host puts $key on its tools bar and a page draws it too")
                assertFalse(
                    key in VaultSurfaceCatalogue.NAVIGATION,
                    "$host puts $key on its tools bar and it is a navigation row"
                )
            }
        }
    }

    @Test fun everyRowThePhoneCannotAnswerStaysOnThePage() {
        // `AUTOMATIC_BACKUP` is stated for every build. The phone's backups page has no toggle for it
        // — that policy lives on its settings rows — so the row is filtered by the page's capability
        // snapshot, not struck from the body.
        assertTrue(VaultPageBody.BACKUPS.rows().any { it.key == "AUTOMATIC_BACKUP" })
        assertFalse("AUTOMATIC_BACKUP" in VaultPageBody.onToolsBar(SurfaceHost.ANDROID))
        val filtered = BackupOverviewProjection.groups(
            BackupOverviewSnapshot(ready = true, exportEnabled = true, restoreEnabled = true,
                handedOffActions = setOf("EXPORT_PASSWORDS")),
            locale = null,
            label = { it }
        )
        val keys = filtered.flatMap { it.items }.map { it.key }
        assertTrue("AUTOMATIC_BACKUP" !in keys, "a capability the host lacks still reached the page")
        assertTrue(keys.containsAll(listOf("EXPORT_ENCRYPTED", "RESTORE_ENCRYPTED", "EXPORT_PASSWORDS")))
    }

    @Test fun aRowsSitsOnOnePageOfABuildOrOnNoneAndNeverOnTwo() {
        drawingHosts.forEach { host ->
            val drawn = VaultPageBody.of(host).flatMap { body -> body.rows().map { it.key } }
            assertEquals(drawn.size, drawn.distinct().size, "$host draws a row on two pages")
        }
    }

    @Test fun aBodyIsFoundByBuildAndPage() {
        assertEquals(VaultPageBody.SETTINGS, VaultPageBody.of(SurfacePage.SETTINGS))
        assertEquals(VaultPageBody.BACKUPS, VaultPageBody.of(SurfacePage.BACKUPS))
        assertEquals(VaultPageBody.SETTINGS, VaultPageBody.of(SurfaceHost.ANDROID, SurfacePage.SETTINGS))
        assertEquals(VaultPageBody.BACKUPS, VaultPageBody.of(SurfaceHost.DESKTOP, SurfacePage.BACKUPS))
        // Every host is handed the same body: the lookup no longer answers per build.
        SurfaceHost.values().forEach { host ->
            assertEquals(VaultPageBody.SETTINGS, VaultPageBody.of(host, SurfacePage.SETTINGS))
        }
        assertNull(VaultPageBody.of(SurfacePage.TOOLS), "the tools list is not a page body")
        assertEquals(2, VaultPageBody.of(SurfaceHost.ANDROID).size)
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
