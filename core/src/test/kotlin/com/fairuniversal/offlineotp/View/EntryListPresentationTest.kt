package com.fairuniversal.offlineotp.View

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import com.fairuniversal.offlineotp.Database.Entry
import com.fairuniversal.offlineotp.Database.EntryList
import com.fairuniversal.offlineotp.Utilities.Constants
import com.fairuniversal.offlineotp.Utilities.TokenCalculator

class EntryListPresentationTest {
    private val labelSearch = listOf(Constants.SearchIncludes.LABEL)

    private fun entry(label: String, tag: String): Entry =
        Entry(Entry.OTPType.TOTP, "JBSWY3DPEHPK3PXP", 30, 6, "Example", label,
            TokenCalculator.HashAlgorithm.SHA1)

    private fun labels(presentation: EntryListPresentation): List<String> =
        (0 until presentation.size()).map { presentation.get(it).getLabel() }

    @Test
    fun readingSelectionDoesNotInvalidateSearchAndReturnsDetachedLists() {
        val source = EntryList()
        val entry = entry("alice", "work")
        source.addEntry(entry)
        val presentation = EntryListPresentation(source)
        presentation.setCategory(EntryListPresentation.Category.OTP)
        presentation.refresh()
        presentation.setSortMode(Constants.SortMode.LABEL)
        presentation.setSearch("alice", labelSearch)
        val result = presentation.search("alice", labelSearch)
        val selection = presentation.selection()
        assertEquals("alice", selection.query)
        assertEquals(EntryListPresentation.Category.OTP, selection.category)
        assertEquals(Constants.SortMode.LABEL, selection.sortMode)
        (selection.includes as MutableList<Constants.SearchIncludes>).clear()
        assertEquals(labelSearch, presentation.selection().includes)
        assertTrue(presentation.publishSearch(result))
        assertEquals(listOf("alice"), labels(presentation))
        entry.destroy()
    }

    @Test
    fun whitespaceOnlySearchMatchesTheUnfilteredProjectionAndKeepsReorderingAvailable() {
        val source = EntryList()
        val entries = listOf(entry("alice", "work"), entry("bob", "home"))
        try {
            entries.forEach { source.addEntry(it) }
            val presentation = EntryListPresentation(source)
            presentation.setSearch(" \t\n", labelSearch)
            assertTrue(presentation.publishSearch(presentation.search(" \t\n", labelSearch)))
            assertEquals(listOf("alice", "bob"), labels(presentation))
            assertTrue(presentation.canDrag())
        } finally { entries.forEach { it.destroy() } }
    }

    @Test
    fun activeSearchSurvivesSortAndEntryChangesUntilCleared() {
        val source = EntryList()
        val first = entry("alice-work", "work")
        val second = entry("alice-home", "home")
        val third = entry("bob", "work")
        val entries = listOf(first, second, third)
        try {
            entries.forEach { source.addEntry(it) }
            val presentation = EntryListPresentation(source)
            presentation.refresh()
            assertEquals(listOf("alice-work", "alice-home", "bob"), labels(presentation))

            presentation.setSearch("alice", labelSearch)
            assertTrue(presentation.publishSearch(presentation.search("alice", labelSearch)))
            // Search covers the selected category.
            assertEquals(listOf("alice-work", "alice-home"), labels(presentation))

            presentation.refresh()
            assertEquals(listOf("alice-work", "alice-home"), labels(presentation))
            third.setLabel("alice-new")
            presentation.setSortMode(Constants.SortMode.LABEL)
            presentation.refresh()
            assertEquals(listOf("alice-home", "alice-new", "alice-work"), labels(presentation))

            second.setLabel("other")
            presentation.refresh()
            assertEquals(listOf("alice-new", "alice-work"), labels(presentation))

            presentation.setSearch("", labelSearch)
            presentation.refresh()
            assertEquals(listOf("alice-new", "alice-work", "other"), labels(presentation))
            presentation.clear()
            assertEquals(0, presentation.size())
            assertEquals("alice-work", first.getLabel()) // the projection never owns entries
        } finally {
            entries.forEach { it.destroy() }
        }
    }

    @Test
    fun legacySearchResultConstructorRemainsUsable() {
        val source = EntryList()
        val entry = entry("alice", "work")
        try {
            source.addEntry(entry)
            val presentation = EntryListPresentation(source)
            val result = EntryListPresentation.SearchResult(presentation, 0L, arrayListOf(entry))
            assertTrue(presentation.publishSearch(result))
            assertEquals(listOf("alice"), labels(presentation))
        } finally {
            entry.destroy()
        }
    }

    @Test
    fun oldResultsAreRejectedEvenIfTheyStartAfterTheQueryChanges() {
        val source = EntryList()
        val oldEntry = entry("old", "work")
        val newEntry = entry("new", "work")
        try {
            source.addEntry(oldEntry)
            source.addEntry(newEntry)
            val presentation = EntryListPresentation(source)
            presentation.setSearch("old", labelSearch)
            val old = presentation.search("old", labelSearch)
            presentation.setSearch("new", labelSearch)
            assertFalse(presentation.publishSearch(old))
            assertNull(old.entries)

            // This worker captured the latest revision but is still answering an obsolete query.
            val lateOld = presentation.search("old", labelSearch)
            assertFalse(presentation.publishSearch(lateOld))
            assertNull(lateOld.entries)
            assertTrue(presentation.publishSearch(presentation.search("new", labelSearch)))
            assertEquals(listOf("new"), labels(presentation))

            val issuerSearch = listOf(Constants.SearchIncludes.ISSUER)
            presentation.setSearch("new", issuerSearch)
            val staleFields = presentation.search("new", labelSearch)
            assertFalse(presentation.publishSearch(staleFields))
            assertNull(staleFields.entries)
            presentation.setSearch("new", listOf(Constants.SearchIncludes.ISSUER, Constants.SearchIncludes.LABEL))
            assertTrue(presentation.publishSearch(presentation.search("new",
                listOf(Constants.SearchIncludes.LABEL, Constants.SearchIncludes.ISSUER))))
            presentation.setSearch("new", labelSearch)

            val beforeRefresh = presentation.search("new", labelSearch)
            newEntry.setLabel("changed")
            presentation.refresh()
            assertFalse(presentation.publishSearch(beforeRefresh))
            assertEquals(emptyList<String>(), labels(presentation))

            presentation.setSearch("", labelSearch)
            // The old request can reach the worker only after the query has been cleared.
            val startedAfterClear = presentation.search("new", labelSearch)
            assertFalse(presentation.publishSearch(startedAfterClear))
            assertNull(startedAfterClear.entries)
            presentation.refresh()
            assertEquals(listOf("old", "changed"), labels(presentation))
        } finally {
            oldEntry.destroy()
            newEntry.destroy()
        }
    }
}
