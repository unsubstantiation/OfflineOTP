package com.fairuniversal.offlineotp.Utilities

import com.fairuniversal.offlineotp.domain.EntryListPolicy
import com.fairuniversal.offlineotp.domain.EntryListRow
import com.fairuniversal.offlineotp.domain.EntryListSelection
import com.fairuniversal.offlineotp.domain.EntryMetadata
import com.fairuniversal.offlineotp.domain.EntryTextPolicy
import java.text.Collator
import java.text.Normalizer
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SharedEntryListTest {
    // The shipping collator, not a locale-pinned stand-in: pinning `Locale.ROOT` here asserted an
    // order the desktop never ran. `theShippingOrderIsAccentBlindAndLocaleAware` states the intent.
    private val primary = TextCollation.primary()
    private val policy = EntryListPolicy(object : EntryTextPolicy {
        override fun contains(haystack: String, needle: String) = haystack.contains(needle, ignoreCase = true)
        override fun comparePrimary(first: String, second: String) = primary.compare(first, second)
        override fun compareTag(first: String, second: String): Int = first.compareTo(second, ignoreCase = true).let { if (it == 0) first.compareTo(second) else it }
        override fun identity(value: String) = Normalizer.normalize(value, Normalizer.Form.NFC)
    })
    private fun row(kind: String = "TOTP", label: String = "alice", issuer: String = "Issuer", tags: List<String> = emptyList(), used: Long = 0, frequency: Long = 0, hidden: String = "") =
        EntryListRow(kind, EntryMetadata(issuer, label, hidden, tags, used, frequency, false))
    private fun query(category: String? = null, text: String = "", tags: List<String> = emptyList(), untagged: Boolean = false,
        functionality: String = "OR", sort: String = "UNSORTED", includes: List<String> = listOf("LABEL", "ISSUER", "TAGS")) =
        EntryListSelection(category, text, includes, tags, untagged, functionality, sort)
    @Test fun searchReplacesTagFilteringAndThenAppliesCategory() {
        val rows = listOf(row(tags = listOf("x")), row("NOTE", label = "ALICE", tags = listOf("y")), row(label = "bob", hidden = "alice-secret"))
        assertEquals(listOf(0, 1, 2), policy.visibleIndices(rows, query(text = "ALICE", tags = listOf("missing"))))
        assertEquals(listOf(1), policy.visibleIndices(rows, query("NOTES", "alice", listOf("missing"))))
        assertEquals(emptyList<Int>(), policy.visibleIndices(rows, query(text = "alice", includes = listOf("TAGS"))))
        assertEquals(listOf(2), policy.visibleIndices(rows, query(text = "secret", includes = listOf("LABEL"))))
    }
    @Test fun tagModesAndUntaggedPreserveTheirDistinctRules() {
        val rows = listOf(row(tags = listOf("a", "b")), row(tags = listOf("a")), row())
        assertEquals(listOf(0, 1), policy.visibleIndices(rows, query(tags = listOf("a", "b"))))
        assertEquals(listOf(0), policy.visibleIndices(rows, query(tags = listOf("a", "b"), functionality = "AND")))
        assertEquals(listOf(0, 2), policy.visibleIndices(rows, query(tags = listOf("a", "b"), untagged = true, functionality = "AND")))
        assertEquals(listOf(2), policy.visibleIndices(rows, query(untagged = true)))
        assertEquals(listOf(0, 1, 2), policy.visibleIndices(rows, query(untagged = true, functionality = "AND")))
        assertEquals(listOf(1, 2), policy.visibleIndices(listOf(row(tags = listOf("c")), rows[1], rows[2]), query(tags = listOf("a"), untagged = true, functionality = "SINGLE")))
    }
    @Test fun orderingIsStableUsesExactLongsAndNeverRenumbersSourceIndices() {
        val rows = listOf(row(label = "Ápple", used = Long.MIN_VALUE, frequency = Long.MAX_VALUE), row("NOTE", "ignored"),
            row(label = "apple", used = Long.MAX_VALUE, frequency = Long.MIN_VALUE), row(label = "banana", used = Long.MAX_VALUE))
        assertEquals(listOf(0, 2, 3), policy.visibleIndices(rows, query("OTP", sort = "LABEL")))
        assertEquals(listOf(2, 3, 0), policy.visibleIndices(rows, query("OTP", sort = "LAST_USED")))
        assertEquals(listOf(0, 3, 2), policy.visibleIndices(rows, query("OTP", sort = "MOST_USED")))
        assertEquals(listOf(0, 2, 3), policy.visibleIndices(rows, query("OTP")))
        assertEquals(listOf(0, 2, 3), policy.visibleIndices(rows, query("OTP", sort = "ISSUER")))
    }
    @Test fun countsDeduplicateTagsPerRowUsingComparisonKeysWithoutRewritingMetadata() {
        val composed = "é"; val decomposed = "e\u0301"
        val rows = listOf(row(tags = listOf(composed, decomposed, "a", "a")), row(tags = listOf(decomposed)), row("NOTE", tags = listOf("note")))
        assertEquals(mapOf(composed to 2, "a" to 1), policy.tagCounts(rows, "OTP"))
        assertEquals(listOf("a", composed), policy.tags(rows, "OTP"))
        assertEquals(listOf("a", "note", composed), policy.allTags(rows))
        assertEquals(listOf(0, 1), policy.visibleIndices(rows, query(tags = listOf(decomposed))))
        assertEquals(listOf(composed, decomposed, "a", "a"), rows[0].metadata.tags)
        assertEquals(2, policy.count(rows, "OTP"))
    }
    @Test fun theShippingOrderIsAccentBlindAndLocaleAware() {
        // Case and accents do not reorder a vault; a stable sort keeps the source order instead.
        assertEquals(0, primary.compare("apple", "APPLE"))
        assertEquals(0, primary.compare("apple", "Ápple"))
        // Where a letter sorts is the device's answer — Swedish reads å after z, German sorts ä with a
        // — so the shipping helper must be the device's collator and not a pinned one. This asserts
        // that identity without asserting which language the machine running the suite speaks: the
        // JDK's own locale data, not this test, decides the answer.
        val device = Collator.getInstance().apply { strength = Collator.PRIMARY }
        assertEquals(device.compare("Åsa", "Zebra"), primary.compare("Åsa", "Zebra"))
        assertEquals(device.compare("Äpfel", "Brot"), primary.compare("Äpfel", "Brot"))
        // …and the accent-blind half is not a locale's opinion at all.
        assertEquals(0, device.compare("Åsa", "Asa"))
        assertEquals(0, device.compare("Äpfel", "Apfel"))
    }

    @Test fun categoriesAndDragEligibilityRemainCapabilityIndependent() {
        assertEquals(listOf("OTP", "NOTES", "SSH_KEYS", "PASSWORDS", "PASSWORDS", "EMAILS", "OTP"),
            listOf("HOTP", "NOTE", "SSH_KEY", "PASSWORD", "PASSWORD_ARCHIVE", "EMAIL", "future").map { policy.category(it) })
        assertTrue(policy.canReorder(query("OTP")))
        for (q in listOf(query(text = " "), query(tags = listOf("a")), query(untagged = true), query(sort = "LABEL"))) assertFalse(policy.canReorder(q))
        assertEquals("EntryListSelection(redacted)", query(text = "private").toString())
        assertEquals("EntryListRow(redacted)", row(label = "private").toString())
        assertEquals(emptyList<Int>(), policy.visibleIndices(emptyList(), query()))
    }
    @Test fun largeTagCatalogUsesLinearIdentityDeduplicationRatherThanPairwiseEquality() {
        var calls = 0
        val counting = EntryListPolicy(object : EntryTextPolicy {
            override fun identity(value: String): String { calls++; return value }
            override fun contains(haystack: String, needle: String) = false
            override fun comparePrimary(first: String, second: String) = first.compareTo(second)
            override fun compareTag(first: String, second: String) = first.compareTo(second)
        })
        val rows = (0 until 2000).map { i -> row(tags = (0 until 32).map { "tag-$i-$it" }) }
        assertEquals(64000, counting.allTags(rows).size)
        assertEquals(64000, calls)
    }
}
