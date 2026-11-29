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
        override fun compareTag(first: String, second: String) = first.compareTo(second)
        override fun identity(value: String) = value
    })
    private fun row(kind: String, label: String, used: Long, tags: List<String>) =
        EntryListRow(kind, EntryMetadata("issuer", label, "", tags, used, 0, false))
    private fun selection(text: String = "", tags: List<String> = emptyList(), sort: String = "UNSORTED") =
        EntryListSelection("OTP", text, listOf("LABEL"), tags, false, "OR", sort)
    @Test fun searchOverridesTagSelectionButNotCategoryAndRetainsSourceIndices() {
        val rows = listOf(row("NOTE", "ALICE", 0, emptyList()), row("TOTP", "alice", 0, listOf("a")), row("HOTP", "bob", 0, listOf("b")))
        assertEquals(listOf(1), policy.visibleIndices(rows, selection("alice", listOf("b"))))
        assertEquals(listOf(2), policy.visibleIndices(rows, selection(tags = listOf("b"))))
        assertEquals(2, policy.count(rows, "OTP"))
    }
    @Test fun orderingUsesFullSignedLongAndStableTies() {
        val rows = listOf(row("TOTP", "same", Long.MIN_VALUE, emptyList()), row("TOTP", "same", Long.MAX_VALUE, emptyList()), row("TOTP", "same", Long.MAX_VALUE, emptyList()))
        assertEquals(listOf(1, 2, 0), policy.visibleIndices(rows, selection(sort = "LAST_USED")))
        assertEquals(listOf(0, 1, 2), policy.visibleIndices(rows, selection(sort = "LABEL")))
        assertTrue(policy.canReorder(selection()))
        assertFalse(policy.canReorder(selection(text = " ")))
        assertFalse(policy.canReorder(selection(sort = "LAST_USED")))
    }
    @Test fun duplicateTagsCountOncePerSourceEntry() {
        val rows = listOf(row("TOTP", "a", 0, listOf("b", "a", "a")), row("HOTP", "b", 0, listOf("a")))
        assertEquals(mapOf("a" to 2, "b" to 1), policy.tagCounts(rows, "OTP"))
        assertEquals(listOf("a", "b"), policy.allTags(rows))
        assertEquals("OTP", policy.category("unknown"))
    }
    @Test fun movingWithinCategoryLeavesOtherSlotsUntouched() {
        val rows = listOf(row("TOTP", "a", 0, emptyList()), row("NOTE", "note", 0, emptyList()),
            row("HOTP", "b", 0, emptyList()), row("TOTP", "c", 0, emptyList()))
        assertEquals(listOf(2, 1, 3, 0), policy.reorderedIndices(rows, selection(), 0, 2))
        assertEquals(listOf(3, 1, 0, 2), policy.reorderedIndices(rows, selection(), 2, 0))
        assertEquals(listOf(0, 1, 2, 3), rows.indices.toList())
        for ((from, to) in listOf(-1 to 0, 0 to -1, 0 to 3, 3 to 0, 1 to 1,
            Int.MIN_VALUE to Int.MAX_VALUE)) {
            assertEquals(null, policy.reorderedIndices(rows, selection(), from, to))
        }
        assertEquals(null, policy.reorderedIndices(rows, selection(text = "a"), 0, 1))
        assertEquals(null, policy.reorderedIndices(rows, selection(tags = listOf("x")), 0, 1))
        assertEquals(null, policy.reorderedIndices(rows, selection(sort = "LABEL"), 0, 1))
        assertEquals(null, policy.reorderedIndices(emptyList(), selection(), 0, 1))
    }

    @Test fun reorderPermutationsPreserveIdentityAndAreReversibleAcrossInterleavedCategories() {
        for (size in 2..12) {
            val rows = (0 until size).map { i -> row(if (i % 3 == 1) "NOTE" else "TOTP", "$i", 0, emptyList()) }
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
