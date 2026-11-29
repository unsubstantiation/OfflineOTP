package com.fairuniversal.offlineotp.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class EmailEntryCodecTest {
    private val codec = EmailEntryCodec()
    private val account = """{"name":"Mail","protocol":0,"host":"imap.example.test","port":993,"encryption":2,"auth_type":1,"user":"alice","password":"incoming","future":9007199254740995}"""
    private val identity = """{"email":"alice@example.test","host":"smtp.example.test","port":465,"encryption":2,"auth_type":1,"user":"alice","password":"outgoing","future":{"n":9007199254740997}}"""
    private val identities = "[$identity,${identity.replace("alice@example.test", "alias@example.test").replace("outgoing", "alias-secret")}]"
    private fun source(accountValue: String = account, identitiesValue: String = identities): String = EntryDraftCodec().email(accountValue, identitiesValue, listOf("old"), "Default", 9007199254740993)
        .json!!.dropLast(2) + ",\"future_entry\":[9007199254740995,null],\"details_visible\":true}]"
    private fun <T> read(json: String, block: (EntryRecord, EntryObject) -> T): T {
        val document = EntryDocumentCodec().decode(json).document!!
        return try {
            val record = document.entries.single()
            val bytes = InterchangeEncoding.unbase32((record.field("secret") as EntryText).value)
            val root = try { EntryJsonText.parse(bytes.decodeToString()) as EntryObject } finally { bytes.fill(0) }
            block(record, root)
        } finally { document.destroy() }
    }
    @Test fun credentialEditsKeepBlankInputsAndAllUnknownIdentityData() {
        val original = source()
        val result = codec.passwords(original, "new-incoming", listOf("", "new-alias"))
        assertNull(result.error)
        read(result.json!!) { record, root ->
            val updatedAccount = root["fairmail_account"] as EntryObject
            val updatedIdentities = (root["fairmail_identities"] as EntryArray).values.map { it as EntryObject }
            assertEquals("\"new-incoming\"", updatedAccount["password"]!!.json())
            assertEquals("\"outgoing\"", updatedIdentities[0]["password"]!!.json())
            assertEquals("\"new-alias\"", updatedIdentities[1]["password"]!!.json())
            assertEquals("9007199254740995", updatedAccount["future"]!!.json())
            assertEquals("{\"n\":9007199254740997}", updatedIdentities[1]["future"]!!.json())
            assertEquals(9007199254740993, record.metadata.lastUsed)
            assertEquals(true, record.metadata.detailsVisible)
            assertEquals("[9007199254740995,null]", record.extensionFieldsJson()["future_entry"])
        }
        read(original) { _, root -> assertEquals("\"incoming\"", (root["fairmail_account"] as EntryObject)["password"]!!.json()) }
        assertNull(codec.passwords(original, "", listOf("")).json)
        assertNull(codec.passwords(original, "x".repeat(16385), listOf("", "")).json)
        assertNull(codec.passwords(original, "", listOf("", "x".repeat(16385))).json)
    }
    @Test fun fullEditUsesEditedMaterialAndMetadataWithoutDroppingOpaqueRecordFields() {
        val result = codec.edit(source(), account.replace("993", "143"), identities, "edited issuer", "edited label",
            "", listOf(" work ", "work"), "")
        assertNull(result.error)
        read(result.json!!) { record, root ->
            assertEquals("edited issuer", record.metadata.issuer)
            assertEquals("edited label", record.metadata.label)
            assertEquals("", record.metadata.hiddenLabel)
            assertEquals(listOf("work"), record.metadata.tags)
            assertEquals("\"Default\"", record.field("thumbnail")!!.json())
            assertEquals("143", (root["fairmail_account"] as EntryObject)["port"]!!.json())
            assertEquals(identities, root["fairmail_identities"]!!.json())
            assertEquals("[9007199254740995,null]", record.extensionFieldsJson()["future_entry"])
        }
        assertNull(codec.edit(source(), account.replace("993", "0"), identities, "i", "l", "", emptyList(), "").json)
        assertNull(codec.edit(source(), account, "[]", "i", "l", "", emptyList(), "").json)
    }
    @Test fun malformedAndWrongKindDocumentsNeverReturnPartialCandidates() {
        for (bad in listOf("[]", "invalid", "{}", """[{"type":"TOTP","label":"otp","secret":"JBSWY3DPEHPK3PXP"}]""")) {
            assertNull(codec.passwords(bad, "secret", emptyList()).json)
            assertNull(codec.edit(bad, account, identities, "i", "l", "", emptyList(), "Default").json)
        }
    }
    private fun form(json: String): List<EmailFieldDraft> = (EntryJsonText.parse(json) as EntryObject).fields.map { (name, value) ->
        val kind = when (value) {
            is EntryText -> "TEXT"
            is EntryNumber -> "NUMBER"
            is EntryBoolean -> "BOOLEAN"
            is EntryObject -> "OBJECT"
            is EntryArray -> "ARRAY"
            EntryNull -> "NULL"
        }
        EmailFieldDraft(name, if (value is EntryText) value.value else value.json(), kind)
    }
    @Test fun typedFieldsPreserveNumbersAndNestedJsonWithoutPlatformNumberConversion() {
        val extra = listOf(
            EmailFieldDraft("huge", "9007199254740997", "NUMBER"),
            EmailFieldDraft("fraction", "1.2500", "NUMBER"),
            EmailFieldDraft("flag", "false", "BOOLEAN"),
            EmailFieldDraft("nested", "{\"n\":9223372036854775807}", "OBJECT"),
            EmailFieldDraft("list", "[true,null,9007199254740995]", "ARRAY"),
            EmailFieldDraft("nil", "null", "NULL"),
            EmailFieldDraft("text", "not json \"", "TEXT"))
        val result = codec.editFields(source(), form(account) + extra,
            listOf(EmailIdentityDraft(form(identity))), "issuer", "label", "hidden", emptyList(), "Default")
        assertNull(result.error)
        read(result.json!!) { _, root ->
            val fields = root["fairmail_account"] as EntryObject
            assertEquals("9007199254740997", fields["huge"]!!.json())
            assertEquals("1.2500", fields["fraction"]!!.json())
            assertEquals("false", fields["flag"]!!.json())
            assertEquals("{\"n\":9223372036854775807}", fields["nested"]!!.json())
            assertEquals("[true,null,9007199254740995]", fields["list"]!!.json())
            assertEquals("null", fields["nil"]!!.json())
            assertEquals("not json \"", (fields["text"] as EntryText).value)
        }
        assertEquals("EmailFieldDraft(redacted)", extra.last().toString())
        assertEquals("EmailIdentityDraft(redacted)", EmailIdentityDraft(extra).toString())
    }
    @Test fun typedFieldsRejectMismatchedKindsMalformedJsonAndOversizedMaterial() {
        for ((kind, value) in listOf("NUMBER" to "true", "NUMBER" to "1,2", "NUMBER" to "NaN",
            "BOOLEAN" to " true", "OBJECT" to "[]", "ARRAY" to "{}", "NULL" to " null", "INVALID" to "1",
            "OBJECT" to "{\"a\":1,\"a\":2}", "TEXT" to "x".repeat(128 * 1024 + 1))) {
            val result = codec.editFields(source(), form(account) + EmailFieldDraft("bad", value, kind),
                listOf(EmailIdentityDraft(form(identity))), "i", "l", "", emptyList(), "Default")
            assertNull(result.json, kind)
        }
        assertNull(codec.editFields(source(), form(account), emptyList(), "i", "l", "", emptyList(), "Default").json)
    }

    private fun conn(host: String = " new.example.test ", port: String = "587") = EmailConnectionDraft(host, port, 1, " alice ", "1")
    private fun added() = EmailAddedIdentityDraft(EmailSenderDraft("New sender", "new@example.test"), conn(), "new-secret", "test-uuid")
    @Test fun settingsEditPreservesSecretsUnknownFieldsAndPromotesChosenIdentity() {
        val result = codec.settings(source(), 1, conn(), listOf(conn(), conn()),
            listOf(EmailSenderDraft("Alice", "alice@example.test"), EmailSenderDraft("Alias", "alias@example.test")),
            " Edited ", listOf(1), 2, listOf(added()))
        assertNull(result.error)
        read(result.json!!) { record, root ->
            val account = root["fairmail_account"] as EntryObject
            val ids = (root["fairmail_identities"] as EntryArray).values.map { it as EntryObject }
            assertEquals("1", account["protocol"]!!.json())
            assertEquals("\"Edited\"", account["name"]!!.json())
            assertEquals("\"incoming\"", account["password"]!!.json())
            assertEquals("9007199254740995", account["future"]!!.json())
            assertEquals(2, ids.size)
            assertEquals("\"new@example.test\"", ids[0]["email"]!!.json())
            assertEquals("\"new-secret\"", ids[0]["password"]!!.json())
            assertEquals("true", ids[0]["primary"]!!.json())
            assertEquals("false", ids[1]["primary"]!!.json())
            assertEquals("\"outgoing\"", ids[1]["password"]!!.json())
            assertEquals("{\"n\":9007199254740997}", ids[1]["future"]!!.json())
            assertEquals("[9007199254740995,null]", record.extensionFieldsJson()["future_entry"])
            assertEquals(9007199254740993, record.metadata.lastUsed)
        }
    }
    @Test fun settingsRejectInvalidRemovalsConnectionsCountsAndIdentityIdOverflow() {
        fun change(removed: List<Int> = emptyList(), primary: Int? = null, connection: EmailConnectionDraft = conn(),
            added: List<EmailAddedIdentityDraft> = emptyList(), document: String = source()) =
            codec.settings(document, 0, connection, listOf(conn(), conn()), null, null, removed, primary, added)
        assertNull(change(removed = listOf(0)).json)
        assertNull(change(removed = listOf(-1)).json)
        assertNull(change(removed = listOf(2)).json)
        assertNull(change(removed = listOf(1), primary = 1).json)
        assertNull(change(primary = Int.MAX_VALUE).json)
        assertNull(change(connection = conn(port = "0")).json)
        assertNull(change(connection = conn(host = " ")).json)
        assertNull(change(added = List(15) { added() }).json)
        val overflowIds = identities.replace("\"email\":", "\"id\":9223372036854775807,\"email\":")
        assertNull(change(document = source(identitiesValue = overflowIds), added = listOf(added())).json)
        val marked = identities.replace("\"email\":", "\"primary\":true,\"email\":")
        assertNull(change(document = source(identitiesValue = marked), removed = listOf(1)).json)
        assertNull(codec.settings(source(), 0, conn(), listOf(conn()), null, null, emptyList(), null, emptyList()).json)
        assertNull(codec.settings(source(), 0, conn(), listOf(conn(), conn()),
            listOf(EmailSenderDraft("a", "invalid"), EmailSenderDraft("b", "b@example.test")), null, emptyList(), null, emptyList()).json)
    }

    private fun manualDraft() = mapOf("name" to " Mail ", "address" to " alice@example.test ",
        "inHost" to " imap.example.test ", "inPort" to "993", "inEnc" to "0", "inProto" to "0",
        "inUser" to " alice ", "inPass" to "new-in", "inAuth" to "1",
        "outHost" to " smtp.example.test ", "outPort" to "465", "outEnc" to "0",
        "outUser" to " alice ", "outPass" to "new-out", "outAuth" to "1")
    @Test fun manualCreationBuildsDefaultsAndLegacyEditsKeepSecondaryUnknownFields() {
        val result = codec.manualAccount(null, manualDraft(), "account-uuid", "identity-uuid")
        assertNull(result.error)
        val root = EntryJsonText.parse(result.materialJson!!) as EntryObject
        val account = root["fairmail_account"] as EntryObject
        val ids = (root["fairmail_identities"] as EntryArray).values.map { it as EntryObject }
        assertEquals("\"Mail\"", account["name"]!!.json())
        assertEquals("\"imap.example.test\"", account["host"]!!.json())
        assertEquals("true", account["leave_on_server"]!!.json())
        assertEquals("15", account["poll_interval"]!!.json())
        assertEquals("[]", account["folders"]!!.json())
        assertEquals("\"alice@example.test\"", ids[0]["email"]!!.json())
        assertEquals("\"new-out\"", ids[0]["password"]!!.json())
        val edited = codec.manualAccount(source(), manualDraft() + mapOf("inPass" to "", "outPass" to ""), "a", "b")
        assertNull(edited.error)
        val changed = EntryJsonText.parse(edited.materialJson!!) as EntryObject
        assertEquals("9007199254740995", (changed["fairmail_account"] as EntryObject)["future"]!!.json())
        assertEquals("\"incoming\"", (changed["fairmail_account"] as EntryObject)["password"]!!.json())
        val senders = (changed["fairmail_identities"] as EntryArray).values.map { it as EntryObject }
        assertEquals(2, senders.size)
        assertEquals("\"outgoing\"", senders[0]["password"]!!.json())
        assertEquals("{\"n\":9007199254740997}", senders[0]["future"]!!.json())
        assertEquals("\"alias-secret\"", senders[1]["password"]!!.json())
        assertEquals("EmailAccountDraftResult(redacted)", result.toString())
    }
    @Test fun manualCreationRejectsInvalidConnectionInputsWithoutReturningMaterial() {
        for ((key, value) in listOf("address" to "invalid", "inPort" to "0", "outPort" to "65536",
            "inHost" to " ", "inProto" to "2", "outEnc" to "3", "inAuth" to "-1", "outAuth" to "word",
            "inPass" to "x".repeat(16385))) {
            assertNull(codec.manualAccount(null, manualDraft() + (key to value), "a", "b").materialJson, key)
        }
        assertNull(codec.manualAccount("[]", manualDraft(), "a", "b").materialJson)
    }

}
