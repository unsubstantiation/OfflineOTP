package com.fairuniversal.offlineotp.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/** Discard removed entry metadata, without discarding unrelated opaque record extensions. */
class RemovedEntryTagsTest {
    @Test fun documentReadAndWriteDiscardTagPayloadsRatherThanRetainingAnExtension() {
        for (payload in listOf("[\"work\",\"private\"]", "null", "{}", "42", "\"not an array\"")) {
            val input = """[{"type":"TOTP","secret":"MY======","label":"Example","tags":$payload,"future":{"number":9007199254740993}}]"""
            val document = assertNotNull(EntryDocumentCodec().decode(input).document)
            try {
                val record = document.entries.single()
                assertNull(record.field("tags"))
                assertEquals(mapOf("future" to "{\"number\":9007199254740993}"), record.extensionFieldsJson())
                for (encoded in listOf(document.json(), document.transferJson(), record.materialJson())) {
                    val value = assertNotNull(encoded)
                    val parsed = EntryJsonText.parse(value)
                    val row = if (parsed is EntryArray) parsed.values.single() as EntryObject else parsed as EntryObject
                    assertNull(row["tags"])
                }
            } finally { document.destroy() }
        }
    }
}
