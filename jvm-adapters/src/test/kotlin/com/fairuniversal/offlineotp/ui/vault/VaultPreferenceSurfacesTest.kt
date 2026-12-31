package com.fairuniversal.offlineotp.ui.vault

import com.fairuniversal.offlineotp.ui.portable.PortableRow
import com.fairuniversal.offlineotp.ui.portable.VaultPreferenceSurfaces
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VaultPreferenceSurfacesTest {
    private val screens = VaultPreferenceSurfaces()

    @Test fun cardDisplayUsesFixedSchemaAndPreservesExplicitEmptyDrafts() {
        val state = screens.cardDisplay(mapOf("layout" to "COMPACT", "labelSizeSp" to "18"),
            mapOf("layout" to "FULL", "labelSizeSp" to "", "unexpected" to "not a field"))
        val rows = state.sections.single().rows
        assertEquals(15, rows.size)
        assertEquals(15, rows.map { it.key }.distinct().size)
        assertEquals("FULL", rows.single { it.key == "layout" }.value)
        assertEquals("", rows.single { it.key == "labelSizeSp" }.value)
        assertFalse(rows.any { it.key == "unexpected" })
        assertTrue(rows.all { it.kind == "info" })
        assertEquals("COMPACT", screens.cardDisplay(mapOf("layout" to "COMPACT"), emptyMap()).sections.single().rows.first().value)
    }

    @Test fun autoLockProjectsCustomValuesAndDraftOverridesWithoutPrematureCoercion() {
        val initial = screens.autoLock(47, true, emptyMap()).sections.single().rows
        assertEquals("47", initial.first().value)
        assertTrue(initial.last().checked)
        val draft = screens.autoLock(60, true, mapOf("seconds" to "", "relockOnBackground" to "false"))
        assertEquals("", draft.sections.single().rows.first().value)
        assertFalse(draft.sections.single().rows.last().checked)
        assertEquals("Save", draft.confirmLabel)
    }

    @Test fun aboutOwnsFallbackAndOnlyExposesKnownLinkActions() {
        val state = screens.about("1.0", null)
        assertFalse(state.showConfirm)
        assertEquals("Build version unavailable", state.sections.single().rows.single { it.key == "build" }.value)
        assertEquals(listOf("aboutLink:website", "aboutLink:issues"), state.interactiveRows.map { it.key })
        assertEquals("abc123", screens.about("1.0", "abc123").sections.single().rows.single { it.key == "build" }.value)
    }
    private val menus = com.fairuniversal.offlineotp.ui.portable.VaultSettingsSurfaces()
    private fun snapshot(available: Boolean = true, enabled: Boolean = false,
                         seconds: Long = 60, hidden: Boolean = false, hardware: Boolean = false) =
        com.fairuniversal.offlineotp.ui.portable.VaultSettingsSnapshot(
            available, enabled, "Face ID", seconds, "COMPACT", listOf("LABEL"),
            hidden, 7, "/vault", hardware, "Saved")

    @Test fun settingsCapabilityProjectionDoesNotInventUnavailableActions() {
        // The page is the shared one: a row this device cannot serve is drawn, but cannot be pressed.
        val absent = menus.settings(snapshot(available = false))
        assertFalse(absent.sections.flatMap { it.rows }.single { it.key == "biometricUnlock" }.enabled)
        val rows = menus.settings(snapshot(enabled = true, hidden = true, hardware = true))
            .sections.flatMap { it.rows }.associateBy { it.key }
        assertEquals("Disable quick unlock", rows.getValue("biometricUnlock").title)
        assertEquals("Account", rows.getValue("searchIncludes").value)
        assertEquals("Compact", rows.getValue("cardLayout").value)
        assertEquals("Hide issuer while concealed", rows.getValue("hideIssuer").title)
        assertEquals("Yes", rows.getValue("hideIssuer").value)
        assertTrue(rows.getValue("hardwareRemove").enabled)
        assertFalse(absent.sections.flatMap { it.rows }.single { it.key == "hardwareRemove" }.enabled)
        assertEquals("Saved", absent.message)
    }

    @Test fun inactivitySummaryHandlesDisabledSecondsAndWholeMinutes() {
        for ((seconds, expected) in listOf(-1L to "Disabled", 0L to "Disabled",
            45L to "45 seconds", 60L to "1 minute", 120L to "2 minutes")) {
            val row = menus.settings(snapshot(seconds = seconds)).sections.flatMap { it.rows }.single { it.key == "autoLock" }
            assertEquals(expected, row.value)
        }
    }

    @Test fun backupCatalogHasNoRetiredOpenPgpPathAndProjectsTimestampSetting() {
        for (timestamp in listOf(false, true)) {
            val screen = menus.backups(timestamp, "Failure")
            assertFalse(screen.showConfirm)
            assertEquals("Failure", screen.message)
            val rows = screen.sections.flatMap { it.rows }
            assertEquals(rows.size, rows.map { it.key }.distinct().size)
            assertTrue(rows.single { it.key == "backupTimestamp" }.title.endsWith(if (timestamp) "On" else "Off"))
            assertFalse(rows.any { it.title.contains("OpenPGP") || it.detail.contains(".gpg") })
            assertTrue(rows.any { it.key == "sshBossImport" })
            assertTrue(rows.any { it.key == "qrCamera" })
        }
    }

    @Test fun toolsKeepAvailableActionsAndLeaveInformationOnTheFullPages() {
        val state = snapshot(available = false)
        val groups = menus.toolGroups(state, false)
        assertEquals(listOf("Import accounts", "Encrypted backups", "Display and security"), groups.map { it.title })
        val items = groups.flatMap { it.items }
        assertFalse(items.any { it.key == "info" || it.key == "info2" })
        assertFalse(items.single { it.key == "hardwareRemove" }.enabled)
        // Capability-disabled shortcuts stay in the menu disabled, like hardwareRemove; only a
        // row the host states as unavailable leaves the menu (the JVM hosts state these three).
        assertFalse(items.single { it.key == "biometricUnlock" }.enabled)
        // uriImport is a backups-page surface only, not a tools-bar row, so it stays on the page and
        // out of the shortcut menu (see menuProjectionMatchesThePortableSurfacesForEquivalentSnapshots).
        val backups = menus.backups(false, state.message).sections.flatMap { it.rows }
            .filter { it.kind != PortableRow.KIND_INFO && it.key != "uriImport" }.map { it.key }
        // Settings contributes the phone tools bar's shortcuts, not every row of its page.
        val shortcuts = listOf("biometricUnlock", "autoLock", "passwordChange", "cardLayout", "searchIncludes", "hideIssuer",
            "storageLocation", "hardwareOath", "hardwareSeedCopy", "hardwareEnroll", "hardwareRemove",
            "prefsExport", "prefsImport", "appearance", "language", "about")
        assertEquals((backups + shortcuts + listOf("settings", "backups")).sorted(), items.map { it.key }.sorted())
    }

    @Test fun passwordImportOffersExplicitModesAndOptionalReadOnlyPreview() {
        val empty = screens.passwordImportChoice(null)
        assertEquals("passwordImportChoice", empty.key)
        assertFalse(empty.showConfirm)
        assertEquals(listOf("passwordImportMode:individual", "passwordImportMode:archive"), empty.interactiveRows.map { it.key })
        val preview = screens.passwordImportChoice("12")
        assertEquals("12", preview.sections.single().rows.last().value)
        assertEquals(empty.interactiveRows, preview.interactiveRows)
    }

    @Test fun searchFieldsUsesCanonicalIdentifiersAndOnlyMarksKnownSelections() {
        val state = screens.searchFields(listOf("ISSUER", "TAGS", "unknown"))
        assertEquals(listOf("choice:LABEL", "choice:ISSUER"), state.interactiveRows.map { it.key })
        assertEquals(listOf(false, true), state.interactiveRows.map { it.checked })
        assertTrue(state.showConfirm)
    }

    @Test fun searchSubmissionNormalizesDeduplicatesAndRefusesAnEmptyEffectiveSelection() {
        assertEquals(listOf("ISSUER", "LABEL"), screens.searchSelection(" issuer,Label,ISSUER,unknown,tags "))
        for (raw in listOf("", " , ", "unknown", "LABELS")) assertTrue(screens.searchSelection(raw).isEmpty())
        assertEquals("Select at least one search field.", screens.searchSelectionError)
        assertTrue(screens.searchSelection("tags").isEmpty())
    }

}
