package com.fairuniversal.offlineotp.ui.portable

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class VaultSettingsSurfacesTest {
    private fun state(unavailable: Set<String> = emptySet(), hardwareRecord: Boolean = true,
                      biometricAvailable: Boolean = true, biometricEnabled: Boolean = false) =
        VaultSettingsSnapshot(biometricAvailable, biometricEnabled, "Face ID", 60, "DEFAULT", listOf("ISSUER"),
            false, 3, "vault folder", hardwareRecord, "", "dark", 30, unavailable)

    private fun VaultSettingsSurfaces.rows(state: VaultSettingsSnapshot) = settings(state).sections.flatMap { it.rows }

    @Test fun thePhonePageHasTheSharedPagesRowsInTheirOrder() {
        val rows = VaultSettingsSurfaces().rows(state())
        assertEquals(VaultPageBody.SETTINGS.rows().map { it.key }, rows.map { it.key })
        val byKey = rows.associateBy { it.key }
        // Quick unlock enrolls here as well as disables, so it is live before enrollment.
        assertTrue(byKey.getValue("biometricUnlock").enabled)
        assertTrue(byKey.getValue("hardwareRemove").enabled)
        assertEquals("30 s", byKey.getValue("revealTimeout").value)
        assertEquals("3", byKey.getValue("info").value)
        assertEquals(PortableRow.KIND_INFO, byKey.getValue("info2").kind)
    }

    @Test fun rowsTheHostCannotActOnAreDisabledAndLeftOutOfTheShortcutMenu() {
        val surfaces = VaultSettingsSurfaces()
        val state = state(unavailable = setOf("language", "panicActions"), hardwareRecord = false,
            biometricAvailable = false)
        val byKey = surfaces.rows(state).associateBy { it.key }
        for (key in listOf("language", "panicActions", "hardwareRemove", "biometricUnlock"))
            assertFalse(byKey.getValue(key).enabled, key)
        assertTrue(byKey.getValue("cardLayout").enabled)
        val menuItems = surfaces.toolGroups(state, false).flatMap { it.items }
        val menu = menuItems.map { it.key }
        assertTrue("cardLayout" in menu)
        // Rows disabled only by a missing capability (no hardware record, no biometry) stay in
        // the menu disabled, like hardwareRemove; only rows the host states as unavailable leave.
        assertTrue("hardwareRemove" in menu)
        assertTrue("biometricUnlock" in menu)
        assertFalse(menuItems.single { it.key == "hardwareRemove" }.enabled)
        assertFalse(menuItems.single { it.key == "biometricUnlock" }.enabled)
        for (key in listOf("language", "panicActions", "revealTimeout", "info"))
            assertFalse(key in menu, key)
    }

    @Test fun headingsAndRowWordsFollowTheAssignedLocale() {
        val german = VaultWordingResolver.of("de").assignSettings(VaultSettingsSurfaces()).settings(state())
        val english = VaultSettingsSurfaces().settings(state())
        assertEquals(PortablePageChrome.sectionTitle(VaultSurfaceCatalogue.SECURITY, "de"), german.sections[1].title)
        val words = PortablePageChrome.of("de")
        val rows = german.sections.flatMap { it.rows }.associateBy { it.key }
        val englishRows = english.sections.flatMap { it.rows }.associateBy { it.key }
        for ((key, word) in listOf("cardLayout" to words.cardLayout, "searchIncludes" to words.searchFields,
            "about" to words.about)) {
            assertEquals(word, rows.getValue(key).title, key)
            assertNotEquals(englishRows.getValue(key).title, word, key)
        }
    }
}
