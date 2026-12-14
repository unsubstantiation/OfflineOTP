package com.fairuniversal.offlineotp.ui.portable

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PreferencesPreviewPresentationTest {
    @Test fun failuresHideCountsAndCannotOfferApply() {
        val surfaces = VaultExportSurfaces()
        surfaces.strings.preferencesUnreadable = "unreadable"
        surfaces.strings.preferencesWrongPlatform = { source, target -> "$source -> $target" }
        val summary = PortableExportSummary().also {
            it.preferencesApplied = 12
            it.preferencesFailure = PreferencesImportFailure.INVALID
        }
        val invalid = surfaces.preferencesImport(summary)
        assertFalse(invalid.showConfirm)
        assertEquals("unreadable", invalid.message)
        assertEquals(listOf("info"), invalid.sections.flatMap { it.rows }.map { it.key })
        summary.preferencesFailure = PreferencesImportFailure.WRONG_PLATFORM
        summary.preferencesSourcePlatform = "desktop"
        summary.preferencesTargetPlatform = "iOS"
        val wrong = surfaces.preferencesImport(summary)
        assertFalse(wrong.showConfirm)
        assertEquals("desktop -> iOS", wrong.message)
    }
    @Test fun successfulInspectionShowsCountsAndAllowsConfirmation() {
        val summary = PortableExportSummary().also { it.preferencesApplied = 3; it.preferencesSkipped = 2 }
        val surface = VaultExportSurfaces().preferencesImport(summary)
        assertTrue(surface.showConfirm)
        assertEquals("", surface.message)
        assertEquals(listOf("info", "count", "skipped"), surface.sections.flatMap { it.rows }.map { it.key })
    }
}
