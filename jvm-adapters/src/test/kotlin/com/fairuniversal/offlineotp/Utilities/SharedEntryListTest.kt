package com.fairuniversal.offlineotp.Utilities

import com.fairuniversal.offlineotp.domain.EntryListPolicy
import com.fairuniversal.offlineotp.domain.EntryListRow
import com.fairuniversal.offlineotp.domain.EntryListSelection
import com.fairuniversal.offlineotp.domain.EntryMetadata
import com.fairuniversal.offlineotp.domain.EntryTextPolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SharedEntryListTest {
    // The shipping text policy, not a stand-in: the vault has one rule left (a case-blind substring
    // test) and the suite asserts the rule the desktop and the phone actually run.
    private val policy = EntryListPolicy(TextCollation.entryTextPolicy())
    private fun row(kind: String = "TOTP", label: String = "alice", issuer: String = "Issuer", used: Long = 0, frequency: Long = 0, hidden: String = "") =
        EntryListRow(kind, EntryMetadata(issuer, label, hidden, used, frequency, false))
    private fun query(category: String? = null, text: String = "", includes: List<String> = listOf("LABEL", "ISSUER")) =
        EntryListSelection(category, text, includes)
    @Test fun searchAppliesCategoryAndIncludesHiddenLabels() {
        val rows = listOf(row(), row("NOTE", label = "ALICE"), row(label = "bob", hidden = "alice-secret"))
        assertEquals(listOf(0, 1, 2), policy.visibleIndices(rows, query(text = "ALICE")))
        assertEquals(listOf(1), policy.visibleIndices(rows, query("NOTES", "alice")))
        assertEquals(emptyList<Int>(), policy.visibleIndices(rows, query(text = "alice", includes = listOf("ISSUER"))))
        assertEquals(listOf(2), policy.visibleIndices(rows, query(text = "secret", includes = listOf("LABEL"))))
    }

    @Test fun theStoredOrderIsTheOnlyOrder() {
        // Nothing sorts: usage counts and the alphabet never move a row, whatever its neighbours say.
        val rows = listOf(row(label = "Ápple", used = Long.MIN_VALUE, frequency = Long.MAX_VALUE), row("NOTE", "ignored"),
            row(label = "apple", used = Long.MAX_VALUE, frequency = Long.MIN_VALUE), row(label = "banana", used = Long.MAX_VALUE))
        assertEquals(listOf(0, 2, 3), policy.visibleIndices(rows, query("OTP")))
        // Filtering must retain the original relative order, too.
        assertEquals(listOf(0, 2), policy.visibleIndices(rows, query("OTP", text = "pple")))
    }

    @Test fun aMoveIsTheOnlyWayAStoredOrderChanges() {
        val rows = listOf(row(label = "a"), row(label = "b"), row(label = "c"))
        // Down one slot, then up one slot: a permutation of the source indices, never a re-sort.
        assertEquals(listOf(1, 0, 2), policy.reorderedIndices(rows, query(), origin = 0, destination = 1))
        assertEquals(listOf(1, 2, 0), policy.reorderedIndices(rows, query(), origin = 0, destination = 2))
        assertEquals(listOf(0, 2, 1), policy.reorderedIndices(rows, query(), origin = 2, destination = 1))
        // A move that would land outside the list, or on its own slot, is refused.
        assertNull(policy.reorderedIndices(rows, query(), origin = 0, destination = 3))
        assertNull(policy.reorderedIndices(rows, query(), origin = 1, destination = 1))
        // A hidden category keeps its exact positions while the visible slots move.
        val mixed = listOf(row(label = "a"), row("NOTE", "note"), row(label = "b"))
        assertEquals(listOf(2, 1, 0), policy.reorderedIndices(mixed, query("OTP"), origin = 0, destination = 1))
    }

    @Test fun theSearchIsCaseBlindAndLocaleIndependent() {
        // The shipping primitive, not a copy: `ignoreCase` is the same rule on both JVM clients, and
        // nothing here reads the device's language (which used to decide an order nobody kept).
        val original = java.util.Locale.getDefault()
        try {
            java.util.Locale.setDefault(java.util.Locale.forLanguageTag("tr-TR"))
            val text = TextCollation.entryTextPolicy()
            assertTrue(text.contains("Ápple", "ápple"))
            assertTrue(text.contains("İstanbul", "istanbul"))
            assertTrue(text.contains("ISTANBUL", "istanbul"))
            // Case-insensitive matching does not promise width or accent folding.
            assertFalse(text.contains("Ａpple", "apple"))
            assertFalse(text.contains("Ápple", "apple"))
            assertFalse(text.contains("alice", "bob"))
        } finally {
            java.util.Locale.setDefault(original)
        }
    }

    @Test fun categoriesAndDragEligibilityRemainCapabilityIndependent() {
        assertEquals(listOf("OTP", "NOTES", "SSH_KEYS", "PASSWORDS", "PASSWORDS", "EMAILS", "OTP"),
            listOf("HOTP", "NOTE", "SSH_KEY", "PASSWORD", "PASSWORD_ARCHIVE", "EMAIL", "future").map { policy.category(it) })
        assertTrue(policy.canReorder(query("OTP")))
        // Whitespace is not a search, so it does not take the move away.
        assertTrue(policy.canReorder(query(text = " \t\n")))
        // A real query does: the row's neighbours on screen would not be its neighbours in the vault.
        assertFalse(policy.canReorder(query(text = "ali")))
        assertEquals("EntryListSelection(redacted)", query(text = "private").toString())
        assertEquals("EntryListRow(redacted)", row(label = "private").toString())
        assertEquals(emptyList<Int>(), policy.visibleIndices(emptyList(), query()))
    }

}
