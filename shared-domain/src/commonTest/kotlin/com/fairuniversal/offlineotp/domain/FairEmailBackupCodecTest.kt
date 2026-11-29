package com.fairuniversal.offlineotp.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class FairEmailBackupCodecTest {
    private val codec = FairEmailBackupCodec()
    private val account = """{"name":"Mail","protocol":0,"host":"imap.example.test","port":993,"encryption":0,"auth_type":1,"user":"alice","password":"in-secret","future":9007199254740995"""
    private val identity = """{"email":"first@example.test","host":"smtp.example.test","port":465,"encryption":0,"auth_type":1,"user":"alice","password":"out-secret","future":{"n":9007199254740997}}"""
    private fun backup(): String = account + ",\"identities\":[$identity,${identity.replace("first@example.test", "primary@example.test").dropLast(1)},\"primary\":true}]}"
    @Test fun importPreservesMaterialAndPromotesPrimaryIdentityWithoutChangingInput() {
        val text = "{\"accounts\":[${backup()}]}"
        val bytes = text.encodeToByteArray()
        val result = codec.importPlain(bytes, 9007199254740993)
        assertNull(result.error)
        val document = EntryDocumentCodec().decode(result.json!!).document!!
        try {
            val row = document.entries.single()
            assertEquals("primary@example.test", row.metadata.issuer)
            assertEquals("Mail", row.metadata.label)
            assertEquals(9007199254740993, row.metadata.lastUsed)
            val material = InterchangeEncoding.unbase32((row.field("secret") as EntryText).value)
            try {
                val root = EntryJsonText.parse(material.decodeToString()) as EntryObject
                assertEquals("9007199254740995", (root["fairmail_account"] as EntryObject)["future"]!!.json())
                val ids = (root["fairmail_identities"] as EntryArray).values.map { it as EntryObject }
                assertEquals("\"primary@example.test\"", ids[0]["email"]!!.json())
                assertEquals("\"first@example.test\"", ids[1]["email"]!!.json())
                assertEquals("{\"n\":9007199254740997}", ids[0]["future"]!!.json())
            } finally { material.fill(0) }
        } finally { document.destroy() }
        assertEquals(text, bytes.decodeToString())
        assertNull(codec.importPlain(backup().encodeToByteArray(), 0).error)
    }
    @Test fun exportPreservesExactUnknownMetadataAndIdentityOrder() {
        val document = codec.importPlain(backup().encodeToByteArray(), 7).json!!
        val bytes = codec.exportPlain(document)!!
        try {
            val root = EntryJsonText.parse(bytes.decodeToString()) as EntryObject
            assertEquals("1", root["version"]!!.json())
            for (key in listOf("answers", "searches", "certificates", "settings", "channels")) assertEquals("[]", root[key]!!.json())
            val row = (root["accounts"] as EntryArray).values.single() as EntryObject
            assertEquals("9007199254740995", row["future"]!!.json())
            assertEquals("[]", row["contacts"]!!.json())
            assertEquals("[]", row["folders"]!!.json())
            val identities = (row["identities"] as EntryArray).values.map { it as EntryObject }
            assertEquals("\"primary@example.test\"", identities[0]["email"]!!.json())
            assertEquals("{\"n\":9007199254740997}", identities[1]["future"]!!.json())
            assertNull(codec.importPlain(bytes, 8).error)
        } finally { bytes.fill(0) }
        assertEquals(document, codec.importPlain(backup().encodeToByteArray(), 7).json)
    }
    @Test fun exportFallsBackToAddressAndRejectsEmptyOrInvalidDocuments() {
        val document = codec.importPlain(backup().replace("Mail", "  ").encodeToByteArray(), 0).json!!
        val bytes = codec.exportPlain(document)!!
        try {
            val row = ((EntryJsonText.parse(bytes.decodeToString()) as EntryObject)["accounts"] as EntryArray).values.single() as EntryObject
            assertEquals("\"primary@example.test\"", row["name"]!!.json())
        } finally { bytes.fill(0) }
        assertNull(codec.exportPlain("[]"))
        assertNull(codec.exportPlain("invalid"))
        assertNull(codec.exportPlain(document.replace("EMAIL", "NOTE")))
    }
    @Test fun legacySingleIdentityAndMixedSelectionRemainSupported() {
        val imported = codec.importPlain(backup().encodeToByteArray(), 0).json!!
        val parsed = EntryDocumentCodec().decode(imported).document!!
        val legacy: String
        try {
            val row = parsed.entries.single()
            val raw = InterchangeEncoding.unbase32((row.field("secret") as EntryText).value)
            val material = try { EntryJsonText.parse(raw.decodeToString()) as EntryObject } finally { raw.fill(0) }
            val fields = material.fields.toMutableMap()
            fields["fairmail_identity"] = (fields.remove("fairmail_identities") as EntryArray).values.first()
            val encoded = EntryObject(fields).json().encodeToByteArray()
            val record = row.fields().toMutableMap()
            try { record["secret"] = EntryText(InterchangeEncoding.base32(encoded)) } finally { encoded.fill(0) }
            legacy = EntryObject(record).json()
        } finally { parsed.destroy() }
        val note = """{"type":"NOTE","secret":"MZXW6===","label":"unrelated"}"""
        val exported = codec.exportPlain("[$legacy,$note]")!!
        try {
            val root = EntryJsonText.parse(exported.decodeToString()) as EntryObject
            assertEquals(1, (root["accounts"] as EntryArray).values.size)
            assertNull(codec.importPlain(exported, 1).error)
        } finally { exported.fill(0) }
        assertNull(codec.exportPlain("[$legacy,{}]"))
    }
    @Test fun rejectsMalformedAndInvalidRowsWithoutPartialDocument() {
        for (bad in listOf("[]", "invalid", "{\"accounts\":[]}", "{\"accounts\":[${backup()},{}]}",
            backup().replace("993", "0"), backup().replace("first@example.test", "invalid"))) {
            val result = codec.importPlain(bad.encodeToByteArray(), 0)
            assertNull(result.json)
            assertEquals(EntryMutationFailure.INVALID_DOCUMENT, result.error)
        }
        assertNull(codec.importPlain(byteArrayOf(0xff.toByte()), 0).json)
        assertNull(codec.importPlain(ByteArray(8 * 1024 * 1024 + 1), 0).json)
    }
}
