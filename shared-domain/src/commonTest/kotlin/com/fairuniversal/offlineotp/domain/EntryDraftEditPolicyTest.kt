package com.fairuniversal.offlineotp.domain

import kotlin.test.Test
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.test.assertFalse
import kotlin.test.assertEquals

class EntryDraftEditPolicyTest {
    private fun permits(previous: String? = "MOTP", kind: String = "MOTP", secret: String = "",
                        clearPin: Boolean = false, pin: String = "", clearSsh: Boolean = false,
                        ssh: String = "", clearLabel: Boolean = false, label: String = "") =
        EntryDraftEditPolicy.permits(previous, kind, secret, clearPin, pin, clearSsh, ssh, clearLabel, label)

    @Test fun manualEntryKindsAndNumericParsingAreSharedAcrossAdapters() {
        assertEquals(listOf("TOTP", "HOTP", "MOTP", "STEAM", "NOTE", "SSH_KEY"),
            EntryDraftCodec().offerableKinds())
        assertEquals(6, EntryDraftEditPolicy.parseInteger(" 6 "))
        assertNull(EntryDraftEditPolicy.parseInteger("6.5"))
        assertNull(EntryDraftEditPolicy.parseInteger("2147483648"))
        assertEquals(Long.MAX_VALUE, EntryDraftEditPolicy.parseCounter(" ${Long.MAX_VALUE} "))
        assertNull(EntryDraftEditPolicy.parseCounter("9223372036854775808"))
    }

    @Test fun transitionAndRemovalAdmission() {
        assertTrue(permits(clearPin = true, clearLabel = true))
        assertFalse(permits(previous = null, clearPin = true))
        assertFalse(permits(clearPin = true, pin = "replacement"))
        assertFalse(permits(clearSsh = true))
        assertFalse(permits(clearLabel = true, label = "replacement"))
        assertFalse(permits(previous = "NOTE", kind = "NOTE", clearLabel = true))
        assertFalse(permits(previous = "SSH_KEY", kind = "SSH_KEY", clearLabel = true))
        assertTrue(permits(previous = "SSH_KEY", kind = "SSH_KEY", clearSsh = true))
        assertFalse(permits(previous = "TOTP", kind = "HOTP"))
        assertTrue(permits(previous = "TOTP", kind = "HOTP", secret = "JBSWY3DPEHPK3PXP"))
        assertFalse(permits(previous = "TOTP", kind = "NOTE", secret = "note"))
        assertEquals(EntryKindTransitionFailure.UNSUPPORTED,
            EntryDraftEditPolicy.transitionFailure("TOTP", "NOTE", ""))
        assertEquals(EntryKindTransitionFailure.SECRET_REQUIRED,
            EntryDraftEditPolicy.transitionFailure("TOTP", "HOTP", "  "))
        assertNull(EntryDraftEditPolicy.transitionFailure("TOTP", "HOTP", "seed"))
    }

    @Test fun portableSubmissionRejectsConflictingAndInapplicableRemoval() {
        val codec = EntryDraftCodec()
        val old = codec.create("MOTP", mapOf("label" to "test", "secret" to "1234abcd", "pin" to "1234"),
            "Default", true, 1).json!!
        fun submit(fields: Map<String, String>) = codec.submit(old, "MOTP", mapOf("label" to "test") + fields,
            "Default", "Default", null, true, 2).json
        assertNotNull(submit(mapOf("clearPin" to "true")))
        assertNull(submit(mapOf("clearPin" to "true", "pin" to "replacement")))
        assertNull(submit(mapOf("clearSshPassword" to "true")))
        assertNull(submit(mapOf("clearHiddenLabel" to "true", "hiddenLabel" to "replacement")))
        assertNull(codec.submit(null, "MOTP", mapOf("label" to "test", "secret" to "1234abcd", "clearPin" to "true"),
            "Default", "Default", null, false, 2).json)
    }

    @Test fun steamAndHiddenMetadataSurvivePortableEditorRoundTrips() {
        val codec = EntryDraftCodec()
        fun field(document: String, name: String): String? {
            val parsed = EntryDocumentCodec().decode(document).document!!
            return try { parsed.entries.single().field(name)?.json() } finally { parsed.destroy() }
        }
        val steam = codec.create("STEAM", mapOf("label" to "entry", "secret" to "JBSWY3DPEHPK3PXP",
            "digits" to "5", "timing" to "45", "algorithm" to "SHA512"), "Default", true, 1).json!!
        val editedSteam = codec.submit(steam, "STEAM", mapOf("label" to "entry", "digits" to "5", "period" to "60"),
            "Default", "Default", null, true, 2).json!!
        assertEquals("\"SHA512\"", field(editedSteam, "algorithm"))
        assertEquals("60", field(editedSteam, "period"))
        val createdSteam = codec.submit(null, "STEAM", mapOf("label" to "entry", "secret" to "JBSWY3DPEHPK3PXP",
            "digits" to "invalid", "period" to "invalid", "algorithm" to "SHA512"),
            "Default", "Default", null, false, 2).json!!
        assertEquals("5", field(createdSteam, "digits"))
        assertEquals("\"SHA1\"", field(createdSteam, "algorithm"))
        val note = codec.create("NOTE", mapOf("label" to "entry", "secret" to "note", "hiddenLabel" to "keep"),
            "Default", true, 1).json!!
        val editedNote = codec.submit(note, "NOTE", mapOf("label" to "entry"), "Default", "Default", null, true, 2).json!!
        assertEquals("\"keep\"", field(editedNote, "hidden_label"))
        val ssh = codec.create("SSH_KEY", mapOf("label" to "entry", "publicKey" to "public", "privateKey" to "private"),
            "Default", true, 1).json!!.dropLast(2) + ",\"hidden_label\":\"keep\"}]"
        val editedSsh = codec.submit(ssh, "SSH_KEY", mapOf("label" to "entry", "publicKey" to "public"),
            "Default", "Default", null, true, 2).json!!
        assertEquals("\"keep\"", field(editedSsh, "hidden_label"))
    }

    @Test fun sharedParameterPolicyOnlyCanonicalizesNewSteamEntries() {
        assertEquals(EntryDraftParameters("5", "30", "SHA1"),
            EntryDraftEditPolicy.parameters("STEAM", true, "bad", "bad", "SHA512"))
        val entered = EntryDraftParameters("5", "60", "SHA512")
        assertEquals(entered, EntryDraftEditPolicy.parameters("STEAM", false, "5", "60", "SHA512"))
        assertEquals(entered, EntryDraftEditPolicy.parameters("TOTP", true, "5", "60", "SHA512"))
        assertFalse(EntryDraftEditPolicy.parameters("TOTP", true, "sensitive", "60", "SHA1").toString().contains("sensitive"))
    }

    @Test fun portableEditorRetainsVerbatimSshKeysAndAcceptsWhitespaceOnlyNoteReplacement() {
        val codec = EntryDraftCodec()
        val publicKey = "  public key\n"
        val privateKey = "private key\n\n"
        val ssh = codec.submit(null, "SSH_KEY", mapOf("label" to "key", "publicKey" to publicKey,
            "privateKey" to privateKey), "Default", "Default", null, false, 1).json!!
        val edited = codec.submit(ssh, "SSH_KEY", mapOf("label" to "key"),
            "Default", "Default", null, true, 2).json!!
        fun secret(document: String): ByteArray {
            val record = EntryDocumentCodec().decode(document).document!!
            return try { InterchangeEncoding.unbase32((record.entries.single().field("secret") as EntryText).value) }
            finally { record.destroy() }
        }
        val bytes = secret(edited)
        try { assertEquals(listOf(publicKey, privateKey), CredentialMaterialCodec().sshDecode(bytes)!!.values) }
        finally { bytes.fill(0) }
        val note = codec.submit(null, "NOTE", mapOf("label" to "note", "secret" to "text"),
            "Default", "Default", null, false, 1).json!!
        val editedNote = codec.submit(note, "NOTE", mapOf("label" to "note", "secret" to "   "),
            "Default", "Default", null, true, 2).json!!
        val noteBytes = secret(editedNote)
        try { assertEquals("   ", noteBytes.decodeToString()) } finally { noteBytes.fill(0) }
    }

    @Test fun materialPlanDecidesRetentionWithoutOwningOrEagerlyReadingSecrets() {
        fun plan(previous: String?, kind: String, empty: Boolean = true,
                 clearPin: Boolean = false, clearPassword: Boolean = false, clearLabel: Boolean = false) =
            EntryDraftEditPolicy.materialPlan(previous, kind, empty, empty, empty, empty, empty, empty,
                clearPin, clearPassword, clearLabel)
        val edit = plan("MOTP", "MOTP")
        assertEquals(EntryDraftFieldSource.PREVIOUS, edit.secret)
        assertEquals(EntryDraftFieldSource.PREVIOUS, edit.pin)
        assertEquals(EntryDraftFieldSource.PREVIOUS, edit.hiddenLabel)
        val cleared = plan("MOTP", "MOTP", clearPin = true, clearLabel = true)
        assertEquals(EntryDraftFieldSource.EMPTY, cleared.pin)
        assertEquals(EntryDraftFieldSource.EMPTY, cleared.hiddenLabel)
        val changed = plan("TOTP", "MOTP")
        assertEquals(EntryDraftFieldSource.ENTERED, changed.secret)
        assertEquals(EntryDraftFieldSource.ENTERED, changed.pin)
        assertEquals(EntryDraftFieldSource.PREVIOUS, changed.hiddenLabel)
        val creation = plan(null, "SSH_KEY")
        assertEquals(EntryDraftFieldSource.ENTERED, creation.privateKey)
        assertEquals(EntryDraftFieldSource.ENTERED, creation.publicKey)
        val ssh = plan("SSH_KEY", "SSH_KEY", clearPassword = true)
        assertEquals(EntryDraftFieldSource.PREVIOUS, ssh.privateKey)
        assertEquals(EntryDraftFieldSource.PREVIOUS, ssh.publicKey)
        assertEquals(EntryDraftFieldSource.EMPTY, ssh.sshPassword)
        val replacement = plan("SSH_KEY", "SSH_KEY", empty = false)
        assertEquals(EntryDraftFieldSource.ENTERED, replacement.privateKey)
        assertEquals(EntryDraftFieldSource.ENTERED, replacement.publicKey)
        var reads = 0
        fun previous(): String { reads++; return "stored" }
        assertEquals("entered", EntryDraftFieldSource.ENTERED.resolve("entered", ::previous))
        assertEquals("", EntryDraftFieldSource.EMPTY.resolve("entered", ::previous))
        assertEquals(0, reads)
        assertEquals("stored", EntryDraftFieldSource.PREVIOUS.resolve("entered", ::previous))
        assertEquals(1, reads)
        assertFalse(edit.toString().contains("stored"))
    }

    @Test fun credentialWhitespaceNormalizationIsSharedAndNeverTouchesFreeText() {
        val value = "A\u00a0B\u2009C\u2028D\n"
        for (kind in listOf("TOTP", "HOTP", "STEAM", "MOTP"))
            assertEquals("ABCD", EntryDraftEditPolicy.sanitizeSecret(kind, value))
        for (kind in listOf("NOTE", "SSH_KEY"))
            assertEquals(value, EntryDraftEditPolicy.sanitizeSecret(kind, value))
    }

}
