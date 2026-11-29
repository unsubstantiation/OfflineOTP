package com.fairuniversal.offlineotp.Utilities

import com.fairuniversal.offlineotp.domain.CredentialMaterialCodec
import com.fairuniversal.offlineotp.domain.EntryDocumentCodec
import com.fairuniversal.offlineotp.domain.EntryDraftCodec
import com.fairuniversal.offlineotp.domain.EntryDraftFailure
import com.fairuniversal.offlineotp.domain.EntryDraftResult
import com.fairuniversal.offlineotp.domain.EntryText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SharedEntryDraftTest {
    private val codec = EntryDraftCodec()
    private fun create(kind: String = "TOTP", extra: Map<String, String> = emptyMap(), tags: List<String> = emptyList()): EntryDraftResult =
        codec.create(kind, mapOf("issuer" to "Issuer", "label" to "alice", "secret" to "JBSWY3DPEHPK3PXP", "algorithm" to "SHA1") + extra,
            tags, "Default", true, 1700000000000)
    private fun fields(result: EntryDraftResult): Map<String, String> {
        assertNull(result.error)
        val document = EntryDocumentCodec().decode(result.json!!).document!!
        return try { document.entries.single().fields().mapValues { it.value.json() } } finally { document.destroy() }
    }
    @Test fun newOtpPreservesFieldShapeAndNormalizesOnlySubmittedFormValues() {
        val f = fields(create(extra = mapOf("secret" to "JBSW Y3DP\nEHPK 3PXP"), tags = listOf(" a ", "", "a", "b")))
        assertEquals("\"JBSWY3DPEHPK3PXP\"", f["secret"])
        assertEquals("1700000000000", f["last_used"])
        assertEquals("0", f["used_frequency"])
        assertEquals("30", f["period"])
        assertEquals("[\"a\",\"b\"]", f["tags"])
        assertFalse(f.containsKey("details_visible"))
        assertFalse(f.containsKey("counter"))
        assertNotNull(create(extra = mapOf("secret" to "JBSW\u0085Y3DP\u00a0EHPK3PXP")).json)
        assertEquals("9", fields(create("HOTP", mapOf("timing" to "9")))["counter"])
        assertFalse(fields(create("STEAM", mapOf("digits" to "5"))).containsKey("period"))
        assertEquals("60", fields(create("STEAM", mapOf("digits" to "5", "timing" to "60")))["period"])
    }
    @Test fun invalidNumbersAndSecretsHaveBoundedTypedErrorsAndNoOutput() {
        for ((extra, error) in listOf(
            mapOf("digits" to "bad") to EntryDraftFailure.DIGITS_NOT_A_NUMBER,
            mapOf("timing" to "bad") to EntryDraftFailure.PERIOD_NOT_A_NUMBER,
            mapOf("secret" to "bad!") to EntryDraftFailure.INVALID_SECRET,
            mapOf("digits" to "0") to EntryDraftFailure.INVALID_PARAMETERS,
            mapOf("secret" to "A".repeat(65545)) to EntryDraftFailure.INVALID_PARAMETERS
        )) {
            val result = create(extra = extra)
            assertEquals(error, result.error); assertNull(result.json)
            assertEquals("EntryDraftResult(redacted)", result.toString())
        }
        assertEquals(EntryDraftFailure.COUNTER_NOT_A_NUMBER, create("HOTP", mapOf("timing" to "9223372036854775808")).error)
        assertEquals(EntryDraftFailure.INVALID_PARAMETERS, create("HOTP", mapOf("timing" to Long.MAX_VALUE.toString())).error)
        for (kind in listOf("PASSWORD", "PASSWORD_ARCHIVE", "EMAIL", "unknown")) {
            assertEquals(EntryDraftFailure.KIND_NOT_OFFERABLE, create(kind).error)
        }
    }
    @Test fun notesUseCodepointBoundsAndRetainWhitespaceWhileMotpRequiresHex() {
        val note = " line one\n🔐 é "
        val f = fields(create("NOTE", mapOf("secret" to note, "digits" to "", "timing" to "")))
        assertEquals("\"" + org.apache.commons.codec.binary.Base32().encodeAsString(note.toByteArray()) + "\"", f["secret"])
        assertNotNull(create("NOTE", mapOf("secret" to "🔐".repeat(200))).json)
        assertNull(create("NOTE", mapOf("secret" to "🔐".repeat(201))).json)
        assertEquals(EntryDraftFailure.TITLE_REQUIRED, create("NOTE", mapOf("label" to "   ")).error)
        assertEquals(EntryDraftFailure.INVALID_SECRET, create("MOTP", mapOf("secret" to "zzzz")).error)
        val motp = fields(create("MOTP", mapOf("secret" to "01 ab", "pin" to "1234", "digits" to "")))
        assertEquals("\"1234\"", motp["pin"])
        assertFalse(motp.containsKey("period"))
    }
    @Test fun sshDraftUsesSharedFramingAndRejectsInvalidConnectionBeforePublication() {
        val extra = mapOf("secret" to "private", "publicKey" to " public ", "sshHost" to " host ", "sshUsername" to " user ", "sshPort" to "2222", "sshPassword" to " p ")
        val result = create("SSH_KEY", extra)
        val f = fields(result)
        assertEquals("\"host\"", f["ssh_host"])
        assertEquals("\" p \"", f["ssh_password"])
        assertEquals("2222", f["ssh_port"])
        val material = org.apache.commons.codec.binary.Base32().decode(f.getValue("secret").trim('"'))
        val decoded = CredentialMaterialCodec().sshDecode(material)!!
        assertEquals(listOf("public", "private"), decoded.values)
        material.fill(0)
        assertEquals(EntryDraftFailure.INVALID_SSH_PORT, create("SSH_KEY", extra + ("sshPort" to "0")).error)
        assertEquals(EntryDraftFailure.INVALID_SSH_CONNECTION, create("SSH_KEY", extra + ("sshHost" to "bad host")).error)
        assertEquals(EntryDraftFailure.SSH_KEY_REQUIRED, create("SSH_KEY", mapOf("secret" to " ")).error)
        assertEquals(EntryDraftFailure.INVALID_SECRET, create("SSH_KEY", extra + ("privateKey" to "a\u0000b")).error)
    }
    @Test fun editPreservesOpaqueExtensionsExactUsagePrivacyAndCustomArtwork() {
        val old = """[{"type":"TOTP","label":"old","secret":"JBSWY3DPEHPK3PXP","last_used":9007199254740993,"used_frequency":9223372036854775806,"details_visible":true,"thumbnail":"custom","future":{"integer":9007199254740993,"nested":[null,true]}}]"""
        val replacement = create().json!!
        val edited = fields(codec.preservingMetadata(old, replacement, "Default", null, true))
        assertEquals("9007199254740993", edited["last_used"])
        assertEquals("9223372036854775806", edited["used_frequency"])
        assertEquals("true", edited["details_visible"])
        assertEquals("\"custom\"", edited["thumbnail"])
        assertEquals("{\"integer\":9007199254740993,\"nested\":[null,true]}", edited["future"])
        assertEquals("\"alice\"", edited["label"])
        assertEquals("\"new\"", fields(codec.preservingMetadata(old, replacement, "Default", "new", false))["thumbnail"])
        val hidden = old.replace("\"details_visible\":true,", "")
        assertFalse(fields(codec.preservingMetadata(hidden, replacement, "Default", null, true)).containsKey("details_visible"))
        assertEquals(EntryDraftFailure.INVALID_PARAMETERS, codec.preservingMetadata("[]", replacement, "Default", null, true).error)
        assertEquals(EntryDraftFailure.INVALID_PARAMETERS, codec.preservingMetadata(old, "not json", "Default", null, true).error)
    }
}
