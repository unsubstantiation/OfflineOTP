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
        // the order, so a row cannot be reordered by a host. A row the body declares [VaultPageBody.absent]
        // is not in its order at all: the phone states the automatic-backup dialog and draws nothing for
        // it, and comparing against rows it never draws would fail the same page it describes.
        VaultPageBody.values().forEach { body ->
            body.sections.forEach { section ->
                val inventoryOrder = VaultSurfaceCatalogue.rows(body.rowsFrom, body.host)
                    .filter {
                        it.section == section &&
                            it.key !in VaultSurfaceCatalogue.NAVIGATION &&
                            it.key !in body.absent
                    }
                    .map { it.key }
                val drawn = body.rows().filter { it.section == section }.map { it.key }
                assertEquals(inventoryOrder, drawn, "${body.host} ${body.page} reorders $section")
            }
        }
    }

    @Test fun thePhoneDrawsTheSharedSectionsInTheSharedOrder() {
        // The phone keeps sections nobody else has (appearance, backup policy, special), but the ones it
        // shares with the desktop must appear in the same order — otherwise the same setting sits at a
        // different height on two builds that call themselves the same page.
        val android = VaultPageBody.SETTINGS_ANDROID.sections
        val desktop = VaultPageBody.SETTINGS_DESKTOP.sections
        assertEquals(
            desktop.filter { it in android },
            android.filter { it in desktop },
            "the two settings pages order their shared sections differently"
        )
        // And the phone really draws the sections it gained, rather than naming them empty.
        for (section in listOf(VaultSurfaceCatalogue.VAULT, VaultSurfaceCatalogue.PREFERENCES)) {
            assertTrue(
                VaultPageBody.SETTINGS_ANDROID.rows().any { it.section == section },
                "the phone names the $section section and draws no row in it"
            )
        }
    }

    @Test fun noPageDrawsOneFeatureUnderTwoKeys() {
        // A feature reaches the page under one key. When the phone's settings page kept `display` beside
        // the shared `cardLayout` — or `storage` beside `storageLocation` — the same setting was drawn
        // twice, in two sections, and each copy looked right on its own.
        VaultPageBody.values().forEach { body ->
            val keys = body.rows().map { it.key }.toSet()
            VaultSurfaceCatalogue.FEATURES.forEach { (tool, shared) ->
                assertFalse(
                    tool in keys && shared in keys,
                    "${body.host} ${body.page} draws $tool and $shared, one feature under two keys"
                )
            }
        }
    }

    @Test fun aToolsBarRowIsReachedAnotherWayAndNotByAPageToo() {
        // The bar is not a second copy of a page: a row declared there must be a row the build really has,
        // must not be drawn by a body, and must not be declared absent at the same time.
        VaultPageBody.TOOLS_BAR.forEach { (host, keys) ->
            val offered = VaultSurfaceCatalogue.rows(SurfacePage.TOOLS, host).map { it.key }.toSet()
            val drawn = VaultPageBody.of(host).flatMap { body -> body.rows().map { it.key } }.toSet()
            val absent = VaultPageBody.of(host).flatMap { it.absent }.toSet()
            keys.forEach { key ->
                assertTrue(offered.contains(key), "$host puts $key on its tools bar and offers no such row")
                assertFalse(drawn.contains(key), "$host puts $key on its tools bar and a page draws it too")
                assertFalse(absent.contains(key), "$host puts $key on its tools bar and calls it absent")
            }
        }
    }

    @Test fun theRowThePhoneLacksIsNeitherDrawnNorOnTheBar() {
        // `AUTOMATIC_BACKUP` is the one row Android states it does not have, and the statement is only worth
        // anything if the row is not quietly reachable elsewhere.
        assertTrue("AUTOMATIC_BACKUP" in VaultPageBody.BACKUPS_ANDROID.absent)
        assertFalse("AUTOMATIC_BACKUP" in VaultPageBody.onToolsBar(SurfaceHost.ANDROID))
        assertFalse(VaultPageBody.BACKUPS_ANDROID.rows().any { it.key == "AUTOMATIC_BACKUP" })
    }

    @Test fun anAbsenceNamesARealRowAndThePageDoesNotDrawIt() {
        // `absent` is a claim about a build, so it is checked like one: a typo would hide a row that the
        // page does draw, and a body that drew an absent row would contradict its own statement.
        VaultPageBody.values().forEach { body ->
            val offered = VaultSurfaceCatalogue.rows(body.rowsFrom, body.host).map { it.key }.toSet()
            body.absent.forEach { key ->
                assertTrue(offered.contains(key), "${body.host} declares $key absent and offers no such row")
                assertFalse(
                    body.rows().any { it.key == key },
                    "${body.host} declares $key absent and draws it anyway"
                )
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
        // A page's inventory rows are drawn by its body, except the ones the body declares absent —
        // `VaultPageBody.absent` is the statement "this build has the row's counterpart nowhere", and the
        // body is what makes it true.
        drawingHosts.forEach { host ->
            val bodies = VaultPageBody.of(host)
            val drawn = bodies.flatMap { body -> body.rows().map { it.key } }.toSet()
            bodies.map { it.rowsFrom }.distinct().forEach { page ->
                VaultSurfaceCatalogue.rows(page, host)
                    .filter { it.key !in VaultSurfaceCatalogue.NAVIGATION }
                    .forEach { row ->
                        val absent = bodies.any { it.rowsFrom == page && row.key in it.absent }
                        val onBar = row.key in VaultPageBody.onToolsBar(host)
                        assertTrue(
                            drawn.contains(row.key) || absent || onBar,
                            "$host offers ${row.key}, no page draws it, no body declares it absent and " +
                                "it is not on the build's tools bar"
                        )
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
