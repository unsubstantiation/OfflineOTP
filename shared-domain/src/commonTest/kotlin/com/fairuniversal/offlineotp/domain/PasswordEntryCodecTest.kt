package com.fairuniversal.offlineotp.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class PasswordEntryCodecTest {
    private val codec = PasswordEntryCodec()
    private fun create(password: String = "secret", issuer: String = " Site ", url: String = " https://example.test ",
        user: String = " alice ", note: String = "note") = codec.create(issuer, url, user, password, note, "Default", 9007199254740997)
    private fun <T> read(json: String, block: (EntryRecord, CredentialFields?) -> T): T {
        val document = EntryDocumentCodec().decode(json).document!!
        return try {
            val record = document.entries.single()
            val bytes = InterchangeEncoding.unbase32((record.field("secret") as EntryText).value)
            val material = try { CredentialMaterialCodec().passwordDecode(bytes) } finally { bytes.fill(0) }
            block(record, material)
        } finally { document.destroy() }
    }
    @Test fun creationKeepsRawColumnsAndUsesCleanDisplayMetadata() {
        val result = create()
        assertNull(result.error)
        read(result.json!!) { record, material ->
            assertEquals("Site", record.metadata.issuer)
            assertEquals("alice", record.metadata.label)
            assertNull(record.field("tags"))
            assertEquals(9007199254740997, record.metadata.lastUsed)
            assertEquals(listOf("name", "url", "username", "password", "note"), material!!.names)
            assertEquals(listOf("Site", " https://example.test ", " alice ", "secret", "note"), material.values)
        }
        assertEquals(PasswordEntryFailure.EMPTY_PASSWORD, create(password = "").error)
        assertEquals(PasswordEntryFailure.MISSING_IDENTITY, create(issuer = " ", url = " ", user = " ").error)
        assertNull(create(note = "a\u0000b").json)
        assertNull(create(password = "x".repeat(65537)).json)
        assertNotNull(create(password = "x".repeat(65536)).json)
        assertEquals("PasswordEntryResult(redacted)", result.toString())
    }
    @Test fun commonEditsKeepBlankPasswordAndApplyExtraColumnPositionsWithoutLosingExtensions() {
        val source = create().json!!.dropLast(2) + ",\"future\":{\"n\":9007199254740995}}]"
        val result = codec.edit(source, mapOf("url" to "new-url", "username" to "bob", "password" to "",
            "pwColVal:0" to "Edited name", "pwColVal:1" to "new note"), "Default")
        read(result.json!!) { record, material ->
            assertEquals("Edited name", record.metadata.issuer)
            assertEquals("bob", record.metadata.label)
            assertEquals(listOf("Edited name", "new-url", "bob", "secret", "new note"), material!!.values)
            assertNull(record.field("tags"))
            assertEquals(9007199254740997, record.metadata.lastUsed)
            assertEquals("{\"n\":9007199254740995}", record.extensionFieldsJson()["future"])
        }
        assertNull(codec.edit(source, mapOf("password" to "x\u0000"), null).json)
        assertNull(codec.edit(source, mapOf("url" to "x".repeat(65537)), null).json)
    }
    @Test fun commonEditsRetainMaskedSecretAliasExtrasUnlessReplaced() {
        val material = CredentialMaterialCodec().passwordEncode(listOf("url", "username", "password", "passphrase", "note"),
            listOf("old-url", "old-user", "old-password", "keep-phrase", "old-note"))!!
        val source = try { """[{"type":"PASSWORD","label":"common","secret":"${InterchangeEncoding.base32(material)}"}]""" }
            finally { material.fill(0) }
        val retained = codec.edit(source, mapOf("url" to "new-url", "username" to "user", "password" to "",
            "pwColVal:0" to "", "pwColVal:1" to "new-note"), null)
        assertNull(retained.error)
        read(retained.json!!) { _, fields ->
            assertEquals(listOf("new-url", "user", "old-password", "keep-phrase", "new-note"), fields!!.values)
        }
        val replaced = codec.edit(source, mapOf("url" to "new-url", "username" to "user", "password" to "",
            "pwColVal:0" to "replacement", "pwColVal:1" to "new-note"), null)
        assertNull(replaced.error)
        read(replaced.json!!) { _, fields -> assertEquals("replacement", fields!!.values[3]) }
    }
    @Test fun foreignEditsRetainBlankSecretAliasesAndColumnNames() {
        val material = CredentialMaterialCodec().passwordEncode(listOf("url", "username", "password", "passphrase", "origin"),
            listOf("old-url", "old-user", "old-password", "phrase", "metadata"))!!
        val source = try { """[{"type":"PASSWORD","label":"foreign","secret":"${InterchangeEncoding.base32(material)}","future":9007199254740995}]""" }
            finally { material.fill(0) }
        val result = codec.edit(source, mapOf("pwColVal:0" to "new-url", "pwColVal:1" to "new-user",
            "pwColVal:2" to "", "pwColVal:3" to "", "pwColVal:4" to "new metadata", "label" to ""), null)
        read(result.json!!) { record, fields ->
            assertEquals("foreign", record.metadata.label)
            assertEquals(listOf("new-url", "new-user", "old-password", "phrase", "new metadata"), fields!!.values)
            assertEquals("9007199254740995", record.extensionFieldsJson()["future"])
        }
    }
    @Test fun archiveEditsNeverInterpretOpaqueArchiveBytes() {
        val source = """[{"type":"PASSWORD_ARCHIVE","label":"archive","secret":"MZXW6===","future":9007199254740995}]"""
        val result = codec.edit(source, mapOf("issuer" to "edited", "label" to ""), "Default")
        val document = EntryDocumentCodec().decode(result.json!!).document!!
        try {
            val row = document.entries.single()
            assertEquals("MZXW6===", (row.field("secret") as EntryText).value)
            assertEquals("archive", row.metadata.label)
            assertEquals("edited", row.metadata.issuer)
        } finally { document.destroy() }
        for (bad in listOf("[]", "{}", "bad json", source.dropLast(1) + ",{}]")) {
            assertNull(codec.edit(bad, emptyMap(), null).json)
        }
    }
    @Test fun browserExportKeepsAgreeingHeadersAndQuotesEveryCellWithoutFlatteningForeignSchemas() {
        val source = create(password = "p,\"word", note = "line1\nline2").json!!
        val bytes = codec.exportCsv(source, "CHROME")!!
        try {
            val csv = BrowserCsvCodec.parse(bytes) as BrowserCsvCodec.Result.Success
            assertEquals(listOf("name", "url", "username", "password", "note"), csv.columns)
            assertEquals("p,\"word", csv.rows.single().valueAt(3))
            assertEquals("line1\nline2", csv.rows.single().valueAt(4))
        } finally { bytes.fill(0) }
        val safari = codec.exportCsv(source, "SAFARI")!!
        try {
            val csv = BrowserCsvCodec.parse(safari) as BrowserCsvCodec.Result.Success
            assertEquals("Title", csv.columns.first())
            assertEquals("Site", csv.rows.single().valueAt(0))
            assertEquals("line1\nline2", csv.rows.single().valueAt(4))
        } finally { safari.fill(0) }
        for (bad in listOf("[]", "invalid", """[{"type":"PASSWORD_ARCHIVE","label":"archive","secret":"MZXW6==="}]"""))
            assertNull(codec.exportCsv(bad, "CHROME"))
        assertNull(codec.exportCsv(source, "invalid"))
    }

    @Test fun browserImportKeepsEveryColumnRawValueAndEmptyPassword() {
        val csv = "name,url,username,password,note,future\n Site ,example.test, alice ,,\"line1\nline2\",9007199254740995\n"
        val bytes = csv.encodeToByteArray()
        val result = codec.importFile("passwords.csv", bytes, false, 9007199254740997)
        assertNull(result.error)
        read(result.json!!) { record, fields ->
            assertEquals(" Site ", record.metadata.issuer)
            assertEquals(" alice ", record.metadata.label)
            assertEquals(9007199254740997, record.metadata.lastUsed)
            assertEquals(listOf("name", "url", "username", "password", "note", "future"), fields!!.names)
            assertEquals(listOf(" Site ", "example.test", " alice ", "", "line1\nline2", "9007199254740995"), fields.values)
        }
        assertEquals(csv, bytes.decodeToString())
        for (bad in listOf(byteArrayOf(), byteArrayOf(0xff.toByte()), "url,password\nx,y".encodeToByteArray(),
            "name,url,username,password\na,b,c".encodeToByteArray())) {
            assertNull(codec.importFile("bad.csv", bad, false, 0).json)
        }
        val safari = "Title,URL,Username,Password,Notes,OTPAuth\nTitle,example.test,,secret,note,otpauth-value\n".encodeToByteArray()
        read(codec.importFile("safari.csv", safari, false, 0).json!!) { record, fields ->
            assertEquals("Title", record.metadata.issuer)
            assertEquals("Password", record.metadata.label)
            assertEquals("otpauth-value", fields!!.values.last())
        }
    }
    @Test fun archiveImportPreservesExactArbitraryBytesAndFilename() {
        val bytes = byteArrayOf(0, 1, 0xff.toByte(), 10, 13)
        for ((filename, expected) in listOf(" \t" to "passwords.csv", " archive.bin " to " archive.bin ")) {
            val result = codec.importFile(filename, bytes, true, 42)
            val document = EntryDocumentCodec().decode(result.json!!).document!!
            try {
                val record = document.entries.single()
                assertEquals(EntryRecordKind.PASSWORD_ARCHIVE, record.parameters.kind)
                assertEquals(expected, record.metadata.label)
                val decoded = InterchangeEncoding.unbase32((record.field("secret") as EntryText).value)
                try { assertEquals(bytes.toList(), decoded.toList()) } finally { decoded.fill(0) }
            } finally { document.destroy() }
        }
        assertNull(codec.importFile("empty", byteArrayOf(), true, 0).json)
        assertNull(codec.importFile("too-big", ByteArray(4 * 1024 * 1024 + 1), true, 0).json)
        assertEquals(listOf<Byte>(0, 1, -1, 10, 13), bytes.toList())
    }

}
