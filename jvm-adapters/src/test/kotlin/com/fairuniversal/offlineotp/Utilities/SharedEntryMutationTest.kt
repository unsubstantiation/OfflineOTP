package com.fairuniversal.offlineotp.Utilities

import com.fairuniversal.offlineotp.domain.EntryDocumentCodec
import com.fairuniversal.offlineotp.domain.EntryMutationCodec
import com.fairuniversal.offlineotp.domain.EntryMutationFailure
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SharedEntryMutationTest {
    private val codec = EntryMutationCodec()
    private val source = """[{"type":"HOTP","label":"test","secret":"JBSWY3DPEHPK3PXP","counter":9007199254740993,"used_frequency":2,"future":{"number":9007199254740995}}]"""
    private fun fields(json: String): Map<String, String> {
        val document = EntryDocumentCodec().decode(json).document!!
        return try { document.entries.single().fields().mapValues { it.value.json() } } finally { document.destroy() }
    }
    @Test fun usageAndCounterAreOneCandidateWithExactLongsAndOpaqueExtensions() {
        val updated = codec.recordUse(source, 9007199254740997, true)
        assertNull(updated.error)
        val fields = fields(updated.json!!)
        assertEquals("9007199254740994", fields["counter"])
        assertEquals("9007199254740997", fields["last_used"])
        assertEquals("3", fields["used_frequency"])
        assertEquals("{\"number\":9007199254740995}", fields["future"])
        assertEquals("9007199254740993", fields(source)["counter"])
    }
    @Test fun importedStampLeavesUsageAndCounterUntouched() {
        val updated = fields(codec.markImported(source, 17).json!!)
        assertEquals("17", updated["last_used"])
        assertEquals("2", updated["used_frequency"])
        assertEquals("9007199254740993", updated["counter"])
    }
    @Test fun counterCeilingNeverOverflowsOrPublishesPartialUsage() {
        val exhausted = source.replace("\"counter\":9007199254740993", "\"counter\":9223372036854775806")
        val result = codec.recordUse(exhausted, 1, true)
        assertEquals(EntryMutationFailure.COUNTER_EXHAUSTED, result.error)
        assertNull(result.json)
        val near = exhausted.replace("\"counter\":9223372036854775806", "\"counter\":9223372036854775805")
        assertEquals("9223372036854775806", fields(codec.recordUse(near, 1, true).json!!)["counter"])
        val totp = source.replace("HOTP", "TOTP")
        assertEquals(EntryMutationFailure.NOT_HOTP, codec.recordUse(totp, 1, true).error)
    }
    @Test fun usageOverflowAndMalformedDocumentsFailClosedWithoutCandidate() {
        val exhausted = source.replace("\"used_frequency\":2", "\"used_frequency\":9223372036854775807")
        val result = codec.recordUse(exhausted, 1, true)
        assertEquals(EntryMutationFailure.USAGE_EXHAUSTED, result.error)
        assertNull(result.json)
        assertEquals("EntryMutationResult(redacted)", result.toString())
        for (bad in listOf("[]", "not json", source.dropLast(1) + ",{}]")) {
            assertEquals(EntryMutationFailure.INVALID_DOCUMENT, codec.recordUse(bad, 1, false).error)
            assertEquals(EntryMutationFailure.INVALID_DOCUMENT, codec.markImported(bad, 1).error)
        }
    }
}
