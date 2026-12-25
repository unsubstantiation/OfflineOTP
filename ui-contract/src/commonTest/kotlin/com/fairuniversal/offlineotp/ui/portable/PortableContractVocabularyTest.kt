package com.fairuniversal.offlineotp.ui.portable

import kotlin.test.*

/**
 * The three vocabularies the contract publishes — card actions, surface keys and page rows — and the
 * one object a host assigns its words through.
 *
 * All of them are `Set`/`List` values the host dispatch is compared against, so a name that is declared
 * but never reachable, or reachable but never declared, is the bug this file can catch without a build.
 */
class PortableContractVocabularyTest {
    @Test fun theCardVocabularyIsTheEighteenKeysTheHostsAnswer() {
        assertEquals(18, PortableCardCommands.ALL.size)
        assertEquals(
            setOf(
                "copy", "copyBackground", "sendKeystrokes", "copyAccount", "copyPassword", "reveal",
                "pin", "step", "counter",
                "details", "emailDetails", "edit", "delete", "moveUp", "moveDown", "confirm", "tap",
                "doubleTap"
            ),
            PortableCardCommands.ALL
        )
    }

    @Test fun aCardKeyCannotBeDeclaredTwiceUnderTwoNames() {
        val values = PortableCardCommands.ALL
        assertEquals(values.size, values.toList().distinct().size)
        assertTrue(PortableCardCommands.ALL.all { it.isNotEmpty() && it.first().isLowerCase() })
    }

    @Test fun everySurfaceKeyIsDeclaredAndKnown() {
        assertTrue(VaultSurfaceKeys.ALL.size >= 40)
        assertEquals(
            VaultSurfaceKeys.ALL.size,
            VaultSurfaceKeys.ALL.toList().distinct().size,
            "a surface key is declared twice"
        )
        VaultSurfaceKeys.ALL.forEach { key ->
            assertTrue(VaultSurfaceKeys.isKnown(key), "isKnown refuses its own key $key")
            assertFalse(key.isEmpty())
        }
        assertFalse(VaultSurfaceKeys.isKnown("noSuchSurface"))
    }

    @Test fun theHardwareAndImportSetsAreSubsetsOfTheDeclaredKeys() {
        assertTrue(VaultSurfaceKeys.ALL.containsAll(VaultSurfaceKeys.HARDWARE))
        assertTrue(VaultSurfaceKeys.ALL.containsAll(VaultSurfaceKeys.IMPORTS))
        assertTrue(VaultSurfaceKeys.HARDWARE.isNotEmpty())
        assertTrue(VaultSurfaceKeys.IMPORTS.isNotEmpty())
    }

    @Test fun everyPageRowIsDrawnOnEveryBuild() {
        SurfacePage.values().forEach { page ->
            val rows = VaultSurfaceCatalogue.rows(page)
            assertTrue(rows.isNotEmpty(), "$page has no rows")
            rows.forEach { row ->
                assertEquals(page, row.page)
                assertTrue(row.key.isNotEmpty())
                assertTrue(row.section.isNotEmpty())
            }
        }
    }

    @Test fun theWayIntoAPageIsAToolsRowThatNoPageBodyDraws() {
        // The navigation rows are inventory rows like any other — the tools list offers Settings, About
        // and Backups — so the rule is not that they are absent from the inventory but that no page
        // body draws one: a page offering a way into itself would be a loop.
        VaultSurfaceCatalogue.NAVIGATION.forEach { key ->
            assertTrue(
                VaultSurfaceCatalogue.rows(SurfacePage.TOOLS).any { it.key == key },
                "$key is not on the tools list"
            )
        }
        VaultPageBody.values().forEach { body ->
            body.rows().forEach { row ->
                assertFalse(
                    row.key in VaultSurfaceCatalogue.NAVIGATION,
                    "${body.page} draws the way into ${row.key}"
                )
            }
        }
    }

    @Test fun everyPageKeepsExactlyItsDeclaredRows() {
        SurfacePage.values().forEach { page ->
            val rows = VaultSurfaceCatalogue.rows(page)
            assertEquals(rows.map { it.key }, VaultSurfaceCatalogue.keys(page),
                "$page's keys are not its rows in order")
        }
    }

    @Test fun aRowIsLookedUpByItsOwnPageAndKey() {
        SurfacePage.values().forEach { page ->
            VaultSurfaceCatalogue.rows(page).forEach { row ->
                assertEquals(row.section, VaultSurfaceCatalogue.section(page, row.key))
            }
            assertNull(VaultSurfaceCatalogue.section(page, "noSuchRow"))
        }
    }

    @Test fun theTwoVocabulariesNameTheSameFeatures() {
        // One feature, one order, two vocabularies: the pages' rows and the tools bar's rows pair
        // through FEATURES, and every pair names a row that exists.
        VaultSurfaceCatalogue.FEATURES.forEach { (tool, page) ->
            assertTrue(VaultSurfaceCatalogue.rows(SurfacePage.TOOLS).any { it.key == tool },
                "$tool is not on the tools list")
            assertTrue(
                VaultSurfaceCatalogue.rows(SurfacePage.SETTINGS).any { it.key == page } ||
                    VaultSurfaceCatalogue.rows(SurfacePage.BACKUPS).any { it.key == page },
                "$page is not on a page")
            assertEquals(tool, VaultSurfaceCatalogue.toolKey(page))
            assertEquals(page, VaultSurfaceCatalogue.pageKey(tool))
        }
    }

    @Test fun pageOnlyNavigationRowsAlsoHaveOneToolsCommand() {
        assertEquals("SETTINGS", VaultSurfaceCatalogue.toolKey("settings"))
        assertEquals("BACKUPS", VaultSurfaceCatalogue.toolKey("backups"))
        assertEquals("ABOUT", VaultSurfaceCatalogue.toolKey("about"))
        assertEquals("settings", VaultSurfaceCatalogue.pageKey("SETTINGS"))
        assertEquals("backups", VaultSurfaceCatalogue.pageKey("BACKUPS"))
        assertEquals("about", VaultSurfaceCatalogue.pageKey("ABOUT"))
        assertNull(VaultSurfaceCatalogue.toolKey("noSuchRow"))
    }

    @Test fun theWordingObjectAssignsEverySurfaceAHostBuilds() {
        val controller = VaultHostWording.assignController(PortableVaultController())
        assertSame(VaultHostWording.controller, controller.strings)
        assertSame(VaultHostWording.surface, controller.surfaceStrings)

        val preferences = VaultHostWording.assignPreferences(VaultPreferenceSurfaces())
        assertSame(VaultHostWording.surface.preferences, preferences.strings)

        val operations = VaultHostWording.assignOperations(VaultOperationSurfaces())
        assertSame(VaultHostWording.surface.operations, operations.strings)

        val settings = VaultHostWording.assignSettings(VaultSettingsSurfaces())
        assertSame(VaultHostWording.surface.settings, settings.strings)
    }

    @Test fun theWordingHandsBackTheSameSurfaceItWasGiven() {
        val preferences = VaultPreferenceSurfaces()
        assertSame(preferences, VaultHostWording.assignPreferences(preferences))
        val operations = VaultOperationSurfaces()
        assertSame(operations, VaultHostWording.assignOperations(operations))
        val settings = VaultSettingsSurfaces()
        assertSame(settings, VaultHostWording.assignSettings(settings))
    }
}
