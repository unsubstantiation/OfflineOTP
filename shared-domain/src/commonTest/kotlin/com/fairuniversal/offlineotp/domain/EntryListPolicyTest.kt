package com.fairuniversal.offlineotp.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Portable selection policy; Apple collation parity is separately checked in app integration tests. */
class EntryListPolicyTest {
    private val policy = EntryListPolicy(object : EntryTextPolicy {
        override fun contains(haystack: String, needle: String) = haystack.contains(needle, ignoreCase = true)
        override fun comparePrimary(first: String, second: String) = first.compareTo(second, ignoreCase = true)
    })
    private fun row(kind: String, label: String, used: Long) =
        EntryListRow(kind, EntryMetadata("issuer", label, "", used, 0, false))
    private fun selection(text: String = "", sort: String = "UNSORTED") =
        EntryListSelection("OTP", text, listOf("LABEL"), sort)
    @Test fun searchAppliesCategoryAndRetainsSourceIndices() {
        val rows = listOf(row("NOTE", "ALICE", 0), row("TOTP", "alice", 0), row("HOTP", "bob", 0))
        assertEquals(listOf(1), policy.visibleIndices(rows, selection("alice")))
        assertEquals(listOf(1, 2), policy.visibleIndices(rows, selection()))
        assertEquals(2, policy.count(rows, "OTP"))
    }
    @Test fun whitespaceOnlySearchIsInactiveAcrossFilteringAndReordering() {
        val rows = listOf(row("TOTP", "alice", 0), row("HOTP", "bob", 0))
        val whitespace = selection(text = " \t\n")
        assertEquals(listOf(0, 1), policy.visibleIndices(rows, whitespace))
        assertTrue(policy.canReorder(whitespace))
    }

    @Test fun orderingUsesFullSignedLongAndStableTies() {
        val rows = listOf(row("TOTP", "same", Long.MIN_VALUE), row("TOTP", "same", Long.MAX_VALUE), row("TOTP", "same", Long.MAX_VALUE))
        assertEquals(listOf(1, 2, 0), policy.visibleIndices(rows, selection(sort = "LAST_USED")))
        assertEquals(listOf(0, 1, 2), policy.visibleIndices(rows, selection(sort = "LABEL")))
        assertTrue(policy.canReorder(selection()))
        assertTrue(policy.canReorder(selection(text = " \t\n")))
        assertFalse(policy.canReorder(selection(sort = "LAST_USED")))
    }
    @Test fun movingWithinCategoryLeavesOtherSlotsUntouched() {
        val rows = listOf(row("TOTP", "a", 0), row("NOTE", "note", 0),
            row("HOTP", "b", 0), row("TOTP", "c", 0))
        assertEquals(listOf(2, 1, 3, 0), policy.reorderedIndices(rows, selection(), 0, 2))
        assertEquals(listOf(3, 1, 0, 2), policy.reorderedIndices(rows, selection(), 2, 0))
        assertEquals(listOf(0, 1, 2, 3), rows.indices.toList())
        for ((from, to) in listOf(-1 to 0, 0 to -1, 0 to 3, 3 to 0, 1 to 1,
            Int.MIN_VALUE to Int.MAX_VALUE)) {
            assertEquals(null, policy.reorderedIndices(rows, selection(), from, to))
        }
        assertEquals(null, policy.reorderedIndices(rows, selection(text = "a"), 0, 1))
        assertEquals(null, policy.reorderedIndices(rows, selection(sort = "LABEL"), 0, 1))
        assertEquals(null, policy.reorderedIndices(emptyList(), selection(), 0, 1))
    }

    @Test fun reorderPermutationsPreserveIdentityAndAreReversibleAcrossInterleavedCategories() {
        for (size in 2..12) {
            val rows = (0 until size).map { i -> row(if (i % 3 == 1) "NOTE" else "TOTP", "$i", 0) }
            val visible = policy.visibleIndices(rows, selection())
            for (from in visible.indices) for (to in visible.indices) {
                if (from == to) continue
                val permutation = policy.reorderedIndices(rows, selection(), from, to)!!
                assertEquals(rows.indices.toList(), permutation.sorted())
                for (i in rows.indices) if (i !in visible) assertEquals(i, permutation[i])
                val moved = permutation.map { rows[it] }
                val inverse = policy.reorderedIndices(moved, selection(), to, from)!!
                assertEquals(rows, inverse.map { moved[it] })
            }
        }
    }

}
