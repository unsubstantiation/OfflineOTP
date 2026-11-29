package com.fairuniversal.offlineotp.domain

import kotlin.test.*

class ThunderbirdEntryCodecTest {
    private val codec = ThunderbirdEntryCodec()
    private var serial = 0
    private val uuid = { "synthetic-${serial++}" }
    private fun csv(rows: List<List<String>>, header: List<String> = listOf("url", "username", "password")) = ThunderbirdCsvCodec.exportCsv(header, rows)
    private fun material(document: String): EntryObject {
        val parsed = EntryDocumentCodec().decode(document).document!!
        return try {
            val raw = InterchangeEncoding.unbase32((parsed.entries.single().field("secret") as EntryText).value)
            try { EntryJsonText.parse(raw.decodeToString()) as EntryObject } finally { raw.fill(0) }
        } finally { parsed.destroy() }
    }
    @Test fun groupsAccountsInSourceOrderAndRetainsAllOutgoingIdentities() {
        val bytes = csv(listOf(listOf("smtp://smtp.one:587", "Alice@example.test", "out,\"one"),
            listOf("imap://imap.test:993", "alice@example.test", "in-secret"),
            listOf("smtp://smtp.two:465", "alice@example.test", "out-two")))
        val original = bytes.copyOf()
        val result = codec.importFile(bytes, 9007199254740993, uuid)
        assertNull(result.error)
        val root = material(result.json!!)
        val account = root["fairmail_account"] as EntryObject
        assertEquals("\"imap.test\"", account["host"]!!.json())
        assertEquals("993", account["port"]!!.json())
        val identities = (root["fairmail_identities"] as EntryArray).values.map { it as EntryObject }
        assertEquals(2, identities.size)
        assertEquals("\"smtp.one\"", identities[0]["host"]!!.json())
        assertEquals("1", identities[0]["encryption"]!!.json())
        assertEquals("true", identities[0]["primary"]!!.json())
        assertEquals("false", identities[1]["primary"]!!.json())
        assertEquals("2", identities[1]["id"]!!.json())
        val exported = codec.exportFile(result.json, uuid)!!
        try {
            val table = ThunderbirdCsvCodec.parse(exported) as ThunderbirdCsvCodec.Result.Success
            assertEquals(3, table.rows.size)
            assertEquals("out,\"one", table.rows[1].valueAt(2))
            assertNull(codec.importFile(exported, 1, uuid).error)
        } finally { exported.fill(0) }
        assertContentEquals(original, bytes)
    }
    @Test fun aliasesPopMailboxAndSingleLoginFallbackAreSupported() {
        for ((origin, expectedHost, expectedPort) in listOf(Triple("pop3://pop.test:110", "pop.test", "110"),
            Triple("mailbox://alice@mail.test", "mail.test", "993"), Triple("smtp.test", "smtp.test", "465"))) {
            val result = codec.importFile(csv(listOf(listOf(origin, "alice", "")), listOf("hostname", "user", "pass")), 0, uuid)
            assertNull(result.error)
            val root = material(result.json!!)
            val account = root["fairmail_account"] as EntryObject
            assertEquals("\"$expectedHost\"", account["host"]!!.json())
            assertEquals(expectedPort, account["port"]!!.json())
            assertEquals(1, (root["fairmail_identities"] as EntryArray).values.size)
        }
    }
    @Test fun legacyMailPasswordEntriesExportButBrowserLoginsDoNot() {
        fun entry(url: String) = PasswordEntryCodec().importFile("mail.csv", csv(listOf(listOf("Mail", url, "alice", "secret")),
            listOf("name", "url", "username", "password")), false, 0).json!!
        val legacy = entry("imap://mail.test")
        assertTrue(codec.isExportable(legacy))
        val bytes = codec.exportFile(legacy, uuid)!!
        try {
            val table = ThunderbirdCsvCodec.parse(bytes) as ThunderbirdCsvCodec.Result.Success
            assertEquals(2, table.rows.size)
            assertEquals("imap://mail.test:993", table.rows[0].valueAt(0))
            assertEquals("smtp://mail.test:993", table.rows[1].valueAt(0))
        } finally { bytes.fill(0) }
        val browser = entry("https://example.test")
        assertFalse(codec.isExportable(browser))
        assertNull(codec.exportFile(browser, uuid))
    }
    @Test fun recordSeparatorsAndQuotedSecretsRemainLossless() {
        for (separator in listOf("\r\n", "\n", "\r")) {
            for (trailing in listOf("", separator)) {
                val bytes = ("url,username,password" + separator +
                    "imap://mail.test,alice,first" + separator +
                    "smtp://smtp.test,alice,second" + trailing).encodeToByteArray()
                val result = codec.importFile(bytes, 0, uuid)
                assertNull(result.error)
            }
            val secret = "first${separator}second,\"quoted\""
            val result = codec.importFile(csv(listOf(listOf("imap://mail.test", "alice", secret))), 0, uuid)
            val root = material(result.json!!)
            assertEquals(secret, ((root["fairmail_account"] as EntryObject)["password"] as EntryText).value)
        }
    }
    @Test fun malformedFilesFailWithoutPartialImport() {
        for (bytes in listOf(byteArrayOf(0xff.toByte()), ByteArray(0),
            "url,username,password\r\nimap://mail.test,alice,secret\r\nmissing,,pw\r\n".encodeToByteArray(),
            csv(listOf(listOf("imap://mail.test:0", "alice", "secret"))),
            csv(listOf(listOf("imap://mail.test:65536", "alice", "secret"))))) {
            val result = codec.importFile(bytes, 0, uuid)
            assertNull(result.json)
            assertEquals(EntryMutationFailure.INVALID_DOCUMENT, result.error)
        }
        assertFalse(codec.isExportable("[]"))
        assertNull(codec.exportFile("[]", uuid))
        assertNull(codec.exportFile("invalid", uuid))
    }
}
