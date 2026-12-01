package com.fairuniversal.offlineotp.domain

import kotlin.test.*

class EntryPublicationPolicyTest {
    private fun entry(label: String, extra: String = "") = """{"secret":"MY======","label":"$label"$extra}"""
    private fun document(vararg entries: String) = entries.joinToString(",", "[", "]")
    private fun plan(current: String, proposed: String) = EntryPublicationPolicy().previousIndices(current, proposed)
    @Test fun reorderingRetainsAccountStateRatherThanPosition() {
        val a = entry("a"); val b = entry("b")
        assertEquals(listOf(1, 0), plan(document(a, b), document(b, a)))
    }
    @Test fun sameSizeReplacementInheritsOnlyDisplacedAccountState() {
        val a = entry("a"); val b = entry("b"); val c = entry("c")
        assertEquals(listOf(0, 1), plan(document(a, b), document(c, b)))
        // A still present elsewhere is not a replaced account at this index.
        assertEquals(listOf(-1, 0), plan(document(a, b), document(c, a)))
    }
    @Test fun insertionAndRemovalDoNotAssignUnrelatedState() {
        val a = entry("a"); val b = entry("b"); val c = entry("c")
        assertEquals(listOf(-1, 0, 1), plan(document(a, b), document(c, a, b)))
        assertEquals(listOf(1), plan(document(a, b), document(b)))
        assertEquals(emptyList(), plan(document(a), "[]"))
    }
    @Test fun metadataEditsRetainIdentityAndUnknownFieldsDoNotChangeAccount() {
        val a = entry("a")
        val metadata = entry("a", """, "tags":["work"],"used_frequency":4,"future":{"wide":1e9999}""")
        assertEquals(listOf(0), plan(document(a), document(metadata)))
    }
    @Test fun invalidDocumentsNeverProducePartialPlans() {
        assertNull(plan("{}", "[]"))
        assertNull(plan("[]", "[null]"))
        assertNull(plan(document(entry("a")), document(entry("a"), "{}")))
        assertEquals("EntryPublicationPolicy(redacted)", EntryPublicationPolicy().toString())
    }
    @Test fun duplicatesPreserveFirstMatchSemantics() {
        val a = entry("a")
        assertEquals(listOf(0, 0), plan(document(a, a), document(a, a)))
    }
}
