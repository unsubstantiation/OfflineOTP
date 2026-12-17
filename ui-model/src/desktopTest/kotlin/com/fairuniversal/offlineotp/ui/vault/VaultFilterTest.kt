package com.fairuniversal.offlineotp.ui.vault

import com.fairuniversal.offlineotp.Utilities.Constants
import com.fairuniversal.offlineotp.View.EntryListPresentation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Display-only filter transitions shared by the vault hosts. */
class VaultFilterTest {
    @Test fun aPublishedSelectionBecomesAFilterInOnePlace() {
        val selection = EntryListPresentation.Selection(EntryListPresentation.Category.NOTES,
            "gmail", listOf(Constants.SearchIncludes.ISSUER))
        val filter = VaultFilter.of(selection)
        assertEquals("gmail", filter.query)
        assertEquals(listOf(Constants.SearchIncludes.ISSUER), filter.searchIncludes)
        assertEquals(EntryListPresentation.Category.NOTES, filter.category)
    }

    @Test fun clearRemovesSearchButKeepsTheTabOrderAndSearchFields() {
        val filtered = VaultFilter(category = EntryListPresentation.Category.OTP,
            searchIncludes = listOf(Constants.SearchIncludes.ISSUER)).withQuery("git")
        val cleared = filtered.clearedFilters()
        assertEquals("", cleared.query)
        assertFalse(cleared.hasQuery)
        assertEquals(filtered.category, cleared.category)
        assertEquals(filtered.searchIncludes, cleared.searchIncludes)
    }

    @Test fun singleFieldChangesPreserveTheRest() {
        val next = VaultFilter().withQuery("git")
            .withCategory(EntryListPresentation.Category.NOTES)
        assertEquals("git", next.query)
        assertEquals(EntryListPresentation.Category.NOTES, next.category)
        assertTrue(next.hasQuery)
        assertEquals(null, next.withCategory(null).category)
    }

    @Test fun whitespaceOnlyInputIsNotAnActiveSearch() {
        assertFalse(VaultFilter(query = " \t\n").hasQuery)
        assertTrue(VaultFilter(query = "git").hasQuery)
    }

    @Test fun defaultSearchCoversTheOfferedFields() {
        assertEquals(Constants.SearchIncludes.values().toList(), VaultFilter().searchIncludes)
    }
}
