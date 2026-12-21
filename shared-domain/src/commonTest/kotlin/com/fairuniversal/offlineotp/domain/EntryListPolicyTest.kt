package com.fairuniversal.offlineotp.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Portable selection policy. The list has no order of its own any more — the user moves rows by
 * hand — so what remains is search, category mapping and the move permutation.
 */
class EntryListPolicyTest {
    private val policy = EntryListPolicy(object : EntryTextPolicy {
        override fun contains(haystack: String, needle: String) = haystack.contains(needle, ignoreCase = true)
    })
    private fun row(kind: String, label: String, used: Long) =
        EntryListRow(kind, EntryMetadata("issuer", label, "", used, 0, false))
    private fun selection(text: String = "") = EntryListSelection("OTP", text, listOf("LABEL"))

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
        val literal = selection(text = " alice ")
        assertEquals(emptyList(), policy.visibleIndices(rows, literal))
        assertEquals(false, policy.canReorder(literal))
    }

    @Test fun theStoredOrderIsTheDisplayedOrder() {
        // Nothing compares anymore: a row with a smaller "used" stamp, a later label or a different
        // issuer keeps the position the vault holds it in.
        val rows = listOf(
            row("TOTP", "zeta", Long.MAX_VALUE),
            row("TOTP", "alpha", Long.MIN_VALUE),
            row("HOTP", "mid", 0)
        )
        assertEquals(listOf(0, 1, 2), policy.visibleIndices(rows, selection()))
        assertEquals(listOf(1), policy.visibleIndices(rows, selection("alpha")))
        assertTrue(policy.canReorder(selection()))
        assertTrue(policy.canReorder(selection(text = " \t\n")))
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
        // A search is the one thing that suspends moving: the row's neighbours on screen would not be
        // its neighbours in the vault.
        assertEquals(null, policy.reorderedIndices(rows, selection(text = "a"), 0, 1))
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
