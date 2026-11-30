package com.fairuniversal.offlineotp.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertFalse

/** Portable record assembly/mutation cases also run on Native, not only the JVM model seam. */
class EntryEditingTest {
    private val drafts = EntryDraftCodec()
    private fun create(kind: String, fields: Map<String, String>) = drafts.create(kind,
        mapOf("label" to "test", "secret" to "JBSWY3DPEHPK3PXP") + fields, emptyList(), "Default", true, 42)
    private fun submit(source: String?, kind: String, fields: Map<String, String>) = drafts.submit(source, kind,
        mapOf("label" to "edited") + fields, listOf("one"), "Default", "Default", null, true, 99)

    @Test fun editorSubmissionRetainsBlankSecretsAndHonorsExplicitClears() {
        val source = create("MOTP", mapOf("secret" to "1234abcd", "pin" to "1234", "hiddenLabel" to "hidden")).json!!
        val retained = submit(source, "MOTP", emptyMap()).json!!
        fun text(json: String, name: String): String? {
            val document = EntryDocumentCodec().decode(json).document!!
            return try { (document.entries.single().field(name) as? EntryText)?.value } finally { document.destroy() }
        }
        assertEquals(text(source, "secret"), text(retained, "secret"))
        assertEquals("1234", text(retained, "pin"))
        assertEquals("hidden", text(retained, "hidden_label"))
        val cleared = submit(source, "MOTP", mapOf("clearPin" to "true", "clearHiddenLabel" to "true")).json!!
        assertNull(text(cleared, "pin"))
        assertNull(text(cleared, "hidden_label"))
        val note = create("NOTE", mapOf("secret" to "private note")).json!!
        assertEquals(text(note, "secret"), text(submit(note, "NOTE", emptyMap()).json!!, "secret"))
        val ssh = create("SSH_KEY", mapOf("publicKey" to "public", "privateKey" to "private", "sshHost" to "example.test",
            "sshPassword" to "ssh-secret")).json!!
        val edited = submit(ssh, "SSH_KEY", mapOf("publicKey" to "public", "sshHost" to "example.test")).json!!
        assertEquals(text(ssh, "secret"), text(edited, "secret"))
        assertEquals("ssh-secret", text(edited, "ssh_password"))
        assertNull(text(submit(ssh, "SSH_KEY", mapOf("publicKey" to "public", "sshHost" to "example.test", "clearSshPassword" to "true")).json!!, "ssh_password"))
    }

    @Test fun editorSubmissionRejectsUnsupportedTypeChangesAndRequiresNewOtpSecret() {
        val source = create("TOTP", emptyMap()).json!!
        assertNull(submit(source, "NOTE", mapOf("secret" to "note")).json)
        assertNull(submit(source, "HOTP", emptyMap()).json)
        val changed = submit(source, "HOTP", mapOf("secret" to "JBSWY3DPEHPK3PXP", "counter" to "9007199254740993")).json!!
        val parsed = EntryDocumentCodec().decode(changed).document!!
        try { assertEquals("9007199254740993", parsed.entries.single().field("counter")?.json()) }
        finally { parsed.destroy() }
        assertNull(submit("[]", "TOTP", emptyMap()).json)
        assertNull(submit("invalid", "TOTP", emptyMap()).json)
    }

    @Test fun editorSubmissionPreservesOpaqueMetadataAndExactUsage() {
        val source = """[{"type":"TOTP","label":"old","secret":"JBSWY3DPEHPK3PXP","thumbnail":"Custom","last_used":9007199254740993,"used_frequency":7,"future":{"n":9007199254740995},"details_visible":true}]"""
        val edited = submit(source, "TOTP", emptyMap()).json!!
        val parsed = EntryDocumentCodec().decode(edited).document!!
        try {
            val record = parsed.entries.single()
            assertEquals("9007199254740993", record.field("last_used")?.json())
            assertEquals("7", record.field("used_frequency")?.json())
            assertEquals("{\"n\":9007199254740995}", record.field("future")?.json())
            assertEquals("\"Custom\"", record.field("thumbnail")?.json())
            assertEquals("true", record.field("details_visible")?.json())
        } finally { parsed.destroy() }
    }

    @Test fun pinAndCounterPatchesPreserveEveryUnrelatedField() {
        val codec = EntryMutationCodec()
        fun fields(json: String): Map<String, String> {
            val document = EntryDocumentCodec().decode(json).document!!
            return try { document.entries.single().fields().mapValues { it.value.json() } }
            finally { document.destroy() }
        }
        val motp = create("MOTP", mapOf("secret" to "1234abcd", "pin" to "old", "hiddenLabel" to "concealed")).json!!
            .dropLast(2) + ",\"future\":{\"n\":9007199254740995},\"details_visible\":true}]"
        val originalPin = fields(motp)
        val patchedPin = codec.setPin(motp, "replacement-pin").json!!
        assertEquals(originalPin - "pin", fields(patchedPin) - "pin")
        assertEquals("\"replacement-pin\"", fields(patchedPin)["pin"])
        val clearedPin = codec.setPin(patchedPin, "").json!!
        assertNull(fields(clearedPin)["pin"])
        assertEquals(originalPin - "pin", fields(clearedPin))
        assertNull(codec.setPin(motp, "x".repeat(129)).json)
        assertNotNull(codec.setPin(motp, "x".repeat(128)).json)
        val hotp = """[{"type":"HOTP","label":"test","secret":"JBSWY3DPEHPK3PXP","counter":7,"last_used":9007199254740993,"used_frequency":3,"future":{"n":9007199254740995},"details_visible":true}]"""
        val originalCounter = fields(hotp)
        for (counter in listOf(0L, 9007199254740993L, Long.MAX_VALUE - 1)) {
            val changed = fields(codec.setCounter(hotp, counter).json!!)
            assertEquals(originalCounter - "counter", changed - "counter")
            assertEquals(counter.toString(), changed["counter"])
        }
        assertNull(codec.setCounter(hotp, -1).json)
        assertNull(codec.setCounter(hotp, Long.MAX_VALUE).json)
        assertNull(codec.setCounter(motp, 1).json)
        assertNull(codec.setPin(hotp, "pin").json)
        assertEquals(originalPin, fields(motp))
        assertEquals(originalCounter, fields(hotp))
    }

    @Test fun otpParameterPatchesRejectMalformedAndMultiEntryDocuments() {
        val codec = EntryMutationCodec()
        val entry = create("MOTP", mapOf("secret" to "1234abcd")).json!!.removePrefix("[").removeSuffix("]")
        for (bad in listOf("[]", "invalid", "{}", "[$entry,$entry]")) {
            assertEquals(EntryMutationFailure.INVALID_DOCUMENT, codec.setPin(bad, "pin").error)
            assertEquals(EntryMutationFailure.INVALID_DOCUMENT, codec.setCounter(bad, 1).error)
        }
    }

    @Test fun draftsRespectKindSpecificParametersAndUnicodeBounds() {
        assertNotNull(create("TOTP", emptyMap()).json)
        assertNotNull(create("NOTE", mapOf("secret" to "🔐".repeat(200))).json)
        assertNull(create("NOTE", mapOf("secret" to "🔐".repeat(201))).json)
        assertEquals(EntryDraftFailure.DIGITS_NOT_A_NUMBER, create("TOTP", mapOf("digits" to "bad")).error)
        assertEquals(EntryDraftFailure.KIND_NOT_OFFERABLE, create("EMAIL", emptyMap()).error)
        assertEquals(listOf("a", "b"), drafts.cleanedTags(listOf(" a ", "", "b", "a")))
    }
    @Test fun editsRetainUnknownValuesAndConcealment() {
        val source = """[{"type":"TOTP","label":"test","secret":"JBSWY3DPEHPK3PXP","last_used":9007199254740993,"future":{"large":9007199254740995}}]"""
        val result = drafts.preservingMetadata(source, create("TOTP", emptyMap()).json!!, "Default", null, true)
        val document = EntryDocumentCodec().decode(result.json!!).document!!
        try {
            assertEquals(9007199254740993, document.entries.single().metadata.lastUsed)
            assertEquals("{\"large\":9007199254740995}", document.entries.single().field("future")?.json())
            assertFalse(document.entries.single().fields().containsKey("details_visible"))
        } finally { document.destroy() }
    }
    @Test fun hotpAndUsageExhaustionNeverProduceCandidates() {
        val source = """[{"type":"HOTP","label":"test","secret":"JBSWY3DPEHPK3PXP","counter":9223372036854775806}]"""
        val result = EntryMutationCodec().recordUse(source, 42, true)
        assertNull(result.json)
        assertEquals(EntryMutationFailure.COUNTER_EXHAUSTED, result.error)
        assertNotNull(EntryMutationCodec().markImported(source, 42).json)
    }
    @Test fun recordPatchesPreserveOpaqueFieldsExactNumbersAndUnrelatedMaterial() {
        val codec = EntryMutationCodec()
        val source = """[{"type":"HOTP","label":"test","secret":"JBSWY3DPEHPK3PXP","counter":9007199254740993,"future":{"n":9007199254740995}}]"""
        fun fields(json: String): Map<String, String> {
            val document = EntryDocumentCodec().decode(json).document!!
            return try { document.entries.single().fields().mapValues { it.value.json() } }
            finally { document.destroy() }
        }
        val original = fields(source)
        val tags = listOf(" a ", "é", "e\u0301", "a", "a")
        val tagged = codec.setTags(source, tags).json!!
        val thumb = codec.setThumbnail(tagged, "Default").json!!
        val revealed = codec.setDetailsVisible(thumb, true).json!!
        assertEquals("true", fields(revealed)["details_visible"])
        val concealed = fields(codec.setDetailsVisible(revealed, false).json!!)
        assertNull(concealed["details_visible"])
        for ((name, value) in original) assertEquals(value, concealed[name])
        assertEquals("Default", concealed["thumbnail"]?.removeSurrounding("\""))
        val doc = EntryDocumentCodec().decode(tagged).document!!
        try { assertEquals(tags, doc.entries.single().metadata.tags) } finally { doc.destroy() }
        assertNull(codec.setTags(source, List(33) { "a" }).json)
        assertNull(codec.setTags(source, listOf("x".repeat(129))).json)
        for (bad in listOf("[]", "not json", source.dropLast(1) + ",{}]")) {
            assertNull(codec.setTags(bad, emptyList()).json)
            assertNull(codec.setThumbnail(bad, "Default").json)
            assertNull(codec.setDetailsVisible(bad, true).json)
        }
    }

    @Test fun replacementsRetainOpaqueOriginalValuesButUseEditedKnownFields() {
        val codec = EntryMutationCodec()
        val original = """[{"type":"HOTP","label":"old","secret":"JBSWY3DPEHPK3PXP","counter":9007199254740993,"last_used":42,"details_visible":true,"future":{"n":9007199254740995},"nullable":null}]"""
        val replacement = """[{"type":"TOTP","label":"edited","secret":"MZXW6YTBOI","last_used":7,"future":"collision","new_field":[true,9007199254740997]}]"""
        val result = codec.replacing(original, replacement)
        assertNull(result.error)
        val parsed = EntryDocumentCodec().decode(result.json!!).document!!
        try {
            val fields = parsed.entries.single().fields().mapValues { it.value.json() }
            assertEquals("\"edited\"", fields["label"])
            assertEquals("\"TOTP\"", fields["type"])
            assertEquals("\"MZXW6YTBOI\"", fields["secret"])
            assertEquals("7", fields["last_used"])
            assertNull(fields["details_visible"])
            assertNull(fields["counter"])
            assertEquals("{\"n\":9007199254740995}", fields["future"])
            assertEquals("null", fields["nullable"])
            assertEquals("[true,9007199254740997]", fields["new_field"])
        } finally { parsed.destroy() }
        for (bad in listOf("[]", "{}", "invalid", original.dropLast(1) + ",{}]")) {
            val badOriginal = codec.replacing(bad, replacement)
            val badReplacement = codec.replacing(original, bad)
            assertEquals(EntryMutationFailure.INVALID_DOCUMENT, badOriginal.error)
            assertEquals(EntryMutationFailure.INVALID_DOCUMENT, badReplacement.error)
            assertNull(badOriginal.json)
            assertNull(badReplacement.json)
        }
        assertNotNull(codec.recordUse(original, 43, true).json)
    }

    @Test fun emailAssemblyKeepsMultipleIdentitiesAndUnknownFieldsWithExactNumbers() {
        val account = """{"name":" Mail ","protocol":0,"host":"imap.example.test","port":993,"encryption":2,"auth_type":1,"user":"alice","password":"incoming","future":{"n":9007199254740995}}"""
        val identity = """{"email":"alice@example.test","host":"smtp.example.test","port":465,"encryption":2,"auth_type":1,"user":"alice","password":"outgoing","future_id":[true,null]}"""
        val identities = "[$identity,${identity.replace("alice@example.test", "alias@example.test")}]"
        val result = drafts.email(account, identities, listOf(" work ", "work", ""), "Default", 9007199254740997)
        assertNull(result.error)
        val document = EntryDocumentCodec().decode(result.json!!).document!!
        try {
            val record = document.entries.single()
            assertEquals(EntryRecordKind.EMAIL, record.parameters.kind)
            assertEquals(" Mail ", record.metadata.label)
            assertEquals("alice@example.test", record.metadata.issuer)
            assertEquals(listOf("work"), record.metadata.tags)
            assertEquals(9007199254740997, record.metadata.lastUsed)
            assertEquals(0L, record.metadata.usedFrequency)
            val material = InterchangeEncoding.unbase32((record.field("secret") as EntryText).value)
            try {
                val root = EntryJsonText.parse(material.decodeToString()) as EntryObject
                assertEquals(EntryJsonText.parse(account).json(), root["fairmail_account"]!!.json())
                assertEquals(EntryJsonText.parse(identities).json(), root["fairmail_identities"]!!.json())
            } finally { material.fill(0) }
        } finally { document.destroy() }
        val fallback = drafts.email(account.replace(" Mail ", " "), "[$identity]", emptyList(), "Default", 0)
        val decoded = EntryDocumentCodec().decode(fallback.json!!).document!!
        try { assertEquals("alice@example.test", decoded.entries.single().metadata.label) } finally { decoded.destroy() }
        assertNotNull(drafts.email(account.replace("\"protocol\":0", "\"pop\":false"),
            "[${identity.replace("\"encryption\":2", "\"starttls\":true")}]", emptyList(), "Default", 0).json)
        for (bad in listOf("[]", "null", "invalid", account.replace("993", "0"))) {
            assertNull(drafts.email(bad, identities, emptyList(), "Default", 0).json)
        }
        for (bad in listOf("[]", "{}", "invalid", "[${identity.replace("alice@example.test", "invalid")}]")) {
            assertNull(drafts.email(account, bad, emptyList(), "Default", 0).json)
        }
        assertNull(drafts.email(account, identities, List(33) { "tag-$it" }, "Default", 0).json)
    }

    @Test fun swiftBoundarySeedSnapshotsAreOwnedAndUserLockRevokesAuthority() {
        val seed = byteArrayOf(1, 2, 3)
        val value = PortableOtp(EntryRecordKind.TOTP, seed, 30, 6, 0, "", "",
            EntryRecordAlgorithm.SHA1, emptyList())
        val snapshot = value.secretBytesSnapshot()
        snapshot[0] = 9
        assertEquals(1.toByte(), value.copySecret()[0])
        value.destroy()
        assertEquals(9.toByte(), snapshot[0])
        snapshot.fill(0)
        val session = SessionAuthority()
        val ticket = session.beginUnlock()
        assertNull(session.activate(ticket, false))
        val unlocked = session.generation
        val locked = session.lockByUser()
        assertEquals(unlocked + 1, locked)
        assertEquals(SessionLockReason.EXPLICIT, session.reason)
        assertEquals(SessionPhase.LOCKED, session.phase)
        assertFalse(session.isUnlocked(unlocked))
    }

}
