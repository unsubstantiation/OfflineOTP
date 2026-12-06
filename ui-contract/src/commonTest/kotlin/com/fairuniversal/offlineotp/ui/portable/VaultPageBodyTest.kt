package com.fairuniversal.offlineotp.ui.portable

import kotlin.test.*

/**
 * The page bodies, checked against the inventory they draw.
 *
 * A page body names sections; the inventory names rows. Nothing in the type system makes those two agree,
 * and that is exactly how a section could be added to the catalogue and drawn by nobody. These tests are
 * the agreement, for every build that draws a page.
 */
class VaultPageBodyTest {
    private val drawingHosts = listOf(SurfaceHost.ANDROID, SurfaceHost.DESKTOP)

    @Test fun everyBodyDrawsSectionsThatHoldARow() {
        VaultPageBody.values().forEach { body ->
            assertTrue(body.sections.isNotEmpty(), "${body.host} ${body.page} draws no section")
            body.sections.forEach { section ->
                assertTrue(
                    VaultSurfaceCatalogue.rows(body.rowsFrom, body.host)
                        .any { it.section == section && it.key !in VaultSurfaceCatalogue.NAVIGATION },
                    "${body.host} ${body.page} draws $section, which has no row in ${body.rowsFrom}"
                )
            }
        }
    }

    @Test fun withinASectionTheInventoryDecidesTheOrder() {
        // Which sections come first is the page's own decision — the shared settings page opens with
        // security where the inventory reaches hardware first — but inside one section the inventory is
        // the order, so a row cannot be reordered by a host.
        VaultPageBody.values().forEach { body ->
            body.sections.forEach { section ->
                val inventoryOrder = VaultSurfaceCatalogue.rows(body.rowsFrom, body.host)
                    .filter { it.section == section && it.key !in VaultSurfaceCatalogue.NAVIGATION }
                    .map { it.key }
                val drawn = body.rows().filter { it.section == section }.map { it.key }
                assertEquals(inventoryOrder, drawn, "${body.host} ${body.page} reorders $section")
            }
        }
    }

    @Test fun aRowsSitsOnOnePageOfABuildOrOnNoneAndNeverOnTwo() {
        drawingHosts.forEach { host ->
            val drawn = VaultPageBody.of(host).flatMap { body -> body.rows().map { it.key } }
            assertEquals(drawn.size, drawn.distinct().size, "$host draws a row on two pages")
        }
    }

    @Test fun everyRowAPageOffersItsBuildIsDrawnByABody() {
        drawingHosts.forEach { host ->
            val bodies = VaultPageBody.of(host)
            val drawn = bodies.flatMap { body -> body.rows().map { it.key } }.toSet()
            bodies.map { it.rowsFrom }.distinct().forEach { page ->
                VaultSurfaceCatalogue.rows(page, host)
                    .filter { it.key !in VaultSurfaceCatalogue.NAVIGATION }
                    .forEach { row ->
                        assertTrue(drawn.contains(row.key), "$host offers ${row.key} and no page draws it")
                    }
            }
        }
    }

    @Test fun theNavigationRowsAreTheOnlyOnesNoPageDraws() {
        VaultPageBody.values().forEach { body ->
            val drawn = body.rows().map { it.key }
            VaultSurfaceCatalogue.rows(body.rowsFrom, body.host)
                .filter { it.key in VaultSurfaceCatalogue.NAVIGATION }
                .forEach { row ->
                    assertFalse(drawn.contains(row.key), "${body.host} draws the way into ${row.key}'s page")
                }
        }
    }

    @Test fun aBodyIsFoundByBuildAndPage() {
        assertEquals(VaultPageBody.SETTINGS_ANDROID, VaultPageBody.of(SurfaceHost.ANDROID, SurfacePage.SETTINGS))
        assertEquals(VaultPageBody.BACKUPS_ANDROID, VaultPageBody.of(SurfaceHost.ANDROID, SurfacePage.BACKUPS))
        assertEquals(VaultPageBody.SETTINGS_DESKTOP, VaultPageBody.of(SurfaceHost.DESKTOP, SurfacePage.SETTINGS))
        assertEquals(VaultPageBody.BACKUPS_DESKTOP, VaultPageBody.of(SurfaceHost.DESKTOP, SurfacePage.BACKUPS))
        assertNull(VaultPageBody.of(SurfaceHost.ANDROID, SurfacePage.TOOLS), "the tools list is not a page body")
        assertNull(VaultPageBody.of(SurfaceHost.IOS, SurfacePage.SETTINGS), "the phone builds its own surfaces")
        assertEquals(2, VaultPageBody.of(SurfaceHost.ANDROID).size)
        assertEquals(2, VaultPageBody.of(SurfaceHost.DESKTOP).size)
    }
}
