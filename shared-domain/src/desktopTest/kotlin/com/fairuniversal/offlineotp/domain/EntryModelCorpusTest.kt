package com.fairuniversal.offlineotp.domain

import java.nio.file.Files
import java.nio.file.Paths
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/** Execute independent repository fixtures against the real shared model, not a Swift oracle. */
class EntryModelCorpusTest {
    private val codec = EntryModelCodec()
    private fun fixture(name: String): EntryValue = EntryJsonText.parse(Files.readString(Paths.get("desktop/src/test/resources/golden/$name")))
    @Test fun everyKindAndInvalidDocumentUsesTheAuthoritativeModelBoundary() {
        val corpus = fixture("portable-entry-documents.json") as EntryObject
        for (row in (corpus["valid"] as EntryArray).values) {
            val obj = row as EntryObject
            val text = (obj["document"] as EntryText).value
            val models = assertNotNull(codec.decode(text).models)
            assertEquals((obj["kind"] as EntryText).value, models.single().kind)
            val encoded = assertNotNull(codec.encodeRecords(models.map { it.recordJson }))
            assertEquals(models.map { it.recordJson }, codec.decode(encoded).models!!.map { it.recordJson })
        }
        for (row in (corpus["invalid"] as EntryArray).values) {
            val obj = row as EntryObject
            assertNull(codec.decode((obj["document"] as EntryText).value).models, (obj["name"] as EntryText).value)
        }
    }
    @Test fun metadataAndOpaqueExtensionCorpusSurviveRepeatedModelRoundTrips() {
        val metadata = fixture("portable-entry-metadata.json") as EntryObject
        for (row in (metadata["cases"] as EntryArray).values) {
            val text = ((row as EntryObject)["document"] as EntryText).value
            val first = assertNotNull(codec.decode(text).models).single()
            val second = codec.decode(codec.encodeRecords(listOf(first.recordJson))!!).models!!.single()
            assertEquals(first.extensionFieldsJson, second.extensionFieldsJson)
            assertEquals(first.lastUsed, second.lastUsed)
            assertEquals(first.usedFrequency, second.usedFrequency)
            assertEquals(first.tags, second.tags)
        }
        val extensions = fixture("entry-extension-fields.json") as EntryArray
        val encoded = codec.encodeRecords(extensions.values.map { it.json() })!!
        assertEquals(extensions.values.size, codec.decode(encoded).models!!.size)
    }
}
