package com.fairuniversal.offlineotp.ui.vault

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
            available, enabled, "Face ID", seconds, "COMPACT", listOf("TAGS", "LABEL"),
            hidden, 7, "/vault", hardware, "Saved")

    @Test fun settingsCapabilityProjectionDoesNotInventUnavailableActions() {
        val absent = menus.settings(snapshot(available = false))
        assertTrue(absent.sections.first().rows.isEmpty())
        val rows = menus.settings(snapshot(enabled = true, hidden = true, hardware = true))
            .sections.flatMap { it.rows }.associateBy { it.key }
        assertEquals("Disable quick unlock", rows.getValue("biometric").title)
        assertEquals("Account, Tags", rows.getValue("searchIncludes").detail)
        assertEquals("Currently Compact", rows.getValue("cardLayout").detail)
        assertEquals("Show issuer while concealed", rows.getValue("hideIssuer").title)
        assertTrue(rows.getValue("hardwareRemove").enabled)
        assertFalse(absent.sections.flatMap { it.rows }.single { it.key == "hardwareRemove" }.enabled)
        assertEquals("Saved", absent.message)
    }

    @Test fun inactivitySummaryHandlesDisabledSecondsAndWholeMinutes() {
        for ((seconds, expected) in listOf(-1L to "Disabled", 0L to "Disabled",
            45L to "Currently 45 seconds", 60L to "Currently 1 minute", 120L to "Currently 2 minutes")) {
            val row = menus.settings(snapshot(seconds = seconds)).sections.flatMap { it.rows }.single { it.key == "autoLock" }
            assertEquals(expected, row.detail)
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

    @Test fun toolsUseTheSameCatalogAndPreserveDisabledAndInformationalRows() {
        val state = snapshot(available = false)
        val groups = menus.toolGroups(state, false)
        val expected = (menus.backups(false, state.message).sections + menus.settings(state).sections)
            .filter { it.rows.isNotEmpty() }
        assertEquals(expected.map { it.title }, groups.map { it.title })
        val items = groups.flatMap { it.items }
        assertFalse(items.single { it.key == "info" }.interactive)
        assertFalse(items.single { it.key == "hardwareRemove" }.enabled)
        assertFalse(items.any { it.key == "biometric" })
        assertEquals(expected.flatMap { it.rows }.map { it.key }, items.map { it.key })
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

    @Test fun tokenUsageNoticeRendersBothCheckboxStatesWithoutRetainingState() {
        for (checked in listOf(true, false, true)) {
            val state = screens.tokenUsageNotice(checked)
            assertEquals("OK", state.confirmLabel)
            assertEquals("OK", state.dismissLabel)
            assertTrue(state.showConfirm)
            assertEquals(checked, state.interactiveRows.single().checked)
            assertEquals(checked.toString(), state.interactiveRows.single().value)
            assertTrue(state.message.contains("revealing or copying"))
        }
    }

    @Test fun searchFieldsUsesCanonicalIdentifiersAndOnlyMarksKnownSelections() {
        val state = screens.searchFields(listOf("ISSUER", "TAGS", "unknown"))
        assertEquals(listOf("choice:LABEL", "choice:ISSUER", "choice:TAGS"), state.interactiveRows.map { it.key })
        assertEquals(listOf(false, true, true), state.interactiveRows.map { it.checked })
        assertTrue(state.showConfirm)
    }

    @Test fun searchSubmissionNormalizesDeduplicatesAndRefusesAnEmptyEffectiveSelection() {
        assertEquals(listOf("ISSUER", "LABEL", "TAGS"), screens.searchSelection(" issuer,Label,ISSUER,unknown,tags "))
        for (raw in listOf("", " , ", "unknown", "LABELS")) assertTrue(screens.searchSelection(raw).isEmpty())
        assertEquals("Select at least one search field.", screens.searchSelectionError)
        assertTrue(screens.searchSelection("tags").isNotEmpty())
    }

    @Test fun sortingOffersEveryModeInStableOrderAndMarksOnlyTheCurrentMode() {
        val expected = listOf("UNSORTED", "ISSUER", "LABEL", "LAST_USED", "MOST_USED")
        for (selected in expected + "unknown") {
            val state = screens.sortEntries(selected)
            assertEquals(expected.map { "sort:$it" }, state.interactiveRows.map { it.key })
            assertEquals(if (selected == "unknown") 0 else 1, state.interactiveRows.count { it.title.startsWith("✓ ") })
            assertFalse(state.showConfirm)
            assertEquals("Close", state.dismissLabel)
        }
    }
}
