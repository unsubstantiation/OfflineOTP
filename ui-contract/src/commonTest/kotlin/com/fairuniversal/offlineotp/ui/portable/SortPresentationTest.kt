package com.fairuniversal.offlineotp.ui.portable

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SortPresentationTest {
    private val words = VaultPreferenceStrings(sortUnsorted = "U", sortIssuer = "I", sortLabel = "L",
        sortLastUsed = "LAST", sortMostUsed = "MOST", settingSaveFailed = "failed", sortSaved = { "saved:$it" })
    @Test fun oneCatalogueOwnsOptionOrderAndLocalizedLabels() {
        assertEquals(listOf("UNSORTED", "ISSUER", "LABEL", "LAST_USED", "MOST_USED"), SortPresentation.ids)
        assertEquals(listOf("U", "I", "L", "LAST", "MOST"), SortPresentation.ids.map { SortPresentation.title(it, words) })
        assertNull(SortPresentation.idAt(-1)); assertNull(SortPresentation.idAt(Int.MAX_VALUE))
        assertNull(SortPresentation.title("unknown", words))
    }
    @Test fun usageNoticeRequiresSuccessfulUsageSortAndUnacknowledgedNotice() {
        for (id in SortPresentation.ids) {
            val expected = id == "LAST_USED" || id == "MOST_USED"
            val success = SortPresentation.completion(id, true, false, true, true, words)
            assertEquals(expected, success.showUsageNotice)
            assertEquals(!expected, success.closeSortSurface)
            assertEquals("saved:${SortPresentation.title(id, words)}", success.message)
            val failure = SortPresentation.completion(id, false, false, true, true, words)
            assertFalse(failure.showUsageNotice); assertFalse(failure.closeSortSurface)
            assertEquals("failed", failure.message)
            val acknowledged = SortPresentation.completion(id, true, true, true, false, words)
            assertFalse(acknowledged.showUsageNotice); assertTrue(acknowledged.closeSortSurface)
            assertNull(acknowledged.message)
        }
    }
    @Test fun unknownModeNeverNavigatesAndNonSurfaceSelectionDoesNotCloseOtherDialogs() {
        val unknown = SortPresentation.completion("unknown", true, false, true, true, words)
        assertFalse(unknown.showUsageNotice); assertFalse(unknown.closeSortSurface)
        assertEquals("failed", unknown.message)
        val inline = SortPresentation.completion("ISSUER", true, false, false, false, words)
        assertFalse(inline.closeSortSurface); assertFalse(inline.showUsageNotice); assertNull(inline.message)
    }
}
