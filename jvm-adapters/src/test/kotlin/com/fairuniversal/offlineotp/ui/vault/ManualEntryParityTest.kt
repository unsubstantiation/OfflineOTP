package com.fairuniversal.offlineotp.ui.vault

import com.fairuniversal.offlineotp.Database.Entry
import com.fairuniversal.offlineotp.Database.VaultJson
import com.fairuniversal.offlineotp.domain.EntryDocumentCodec
import com.fairuniversal.offlineotp.domain.EntryDraftCodec
import org.junit.Assert.assertEquals
import org.junit.Test

/** Exercises the production JVM editor and the portable submission used by the iOS host. */
class ManualEntryParityTest {
    @Test fun manualEditRetainsOrClearsOptionalSecretsAndRejectsConflictsOnBothPaths() {
        val codec = EntryDraftCodec()
        val source = codec.create("MOTP", mapOf("label" to "entry", "secret" to "1234abcd",
            "pin" to "1234", "hiddenLabel" to "hidden"), "Default", true, 1).json!!
        val original = VaultJson.stringToEntries(source).single()
        try {
            data class Case(val clearPin: Boolean = false, val pin: String = "",
                            val clearLabel: Boolean = false, val label: String = "",
                            val clearSsh: Boolean = false, val accepted: Boolean)
            val cases = listOf(
                Case(accepted = true), Case(clearPin = true, accepted = true),
                Case(clearLabel = true, accepted = true),
                Case(clearPin = true, pin = "replacement", accepted = false),
                Case(clearLabel = true, label = "replacement", accepted = false),
                Case(clearSsh = true, accepted = false)
            )
            for (case in cases) {
                val input = ManualEntryInput.fromEntry(original).copy(clearPin = case.clearPin, pin = case.pin,
                    clearHiddenLabel = case.clearLabel, hiddenLabel = case.label, clearSshPassword = case.clearSsh)
                val jvm = try { input.build(original) } catch (_: IllegalArgumentException) { null }
                val portable = codec.submit(source, "MOTP", mapOf("label" to "entry", "pin" to case.pin,
                    "hiddenLabel" to case.label, "clearPin" to case.clearPin.toString(),
                    "clearHiddenLabel" to case.clearLabel.toString(), "clearSshPassword" to case.clearSsh.toString()),
                    "Default", "Default", null, true, 2).json
                val other = portable?.let { VaultJson.stringToEntries(it).single() }
                try {
                    assertEquals(case.accepted, jvm != null)
                    assertEquals(case.accepted, other != null)
                    if (jvm != null && other != null) {
                        assertEquals(jvm.getSecretEncoded(), other.getSecretEncoded())
                        assertEquals(jvm.getPin(), other.getPin())
                        assertEquals(jvm.getHiddenLabel(), other.getHiddenLabel())
                    }
                } finally { jvm?.destroy(); other?.destroy() }
            }
        } finally { original.destroy() }
    }

    @Test fun otpTransitionsAndOpaqueMetadataMatchAcrossBothEditors() {
        val source = """[{"type":"TOTP","label":"entry","issuer":"GitHub","secret":"JBSWY3DPEHPK3PXP","thumbnail":"Google","last_used":9007199254740993,"used_frequency":7,"details_visible":true,"future":{"value":9007199254740995}}]"""
        val original = VaultJson.stringToEntries(source).single()
        val codec = EntryDraftCodec()
        try {
            data class Case(val type: Entry.OTPType, val secret: String, val accepted: Boolean)
            for (case in listOf(Case(Entry.OTPType.TOTP, "", true),
                Case(Entry.OTPType.HOTP, "", false), Case(Entry.OTPType.HOTP, "JBSWY3DPEHPK3PXP", true),
                Case(Entry.OTPType.NOTE, "note", false))) {
                val input = ManualEntryInput.fromEntry(original).copy(type = case.type, secret = case.secret,
                    timing = if (case.type == Entry.OTPType.HOTP) "7" else "30")
                val jvm = try { input.build(original) } catch (_: IllegalArgumentException) { null }
                val portable = codec.submit(source, case.type.name, mapOf("label" to "entry", "issuer" to "GitHub",
                    "secret" to case.secret, "counter" to "7", "period" to "30"),
                    "Google", "GitHub", null, true, 2).json
                val other = portable?.let { VaultJson.stringToEntries(it).single() }
                try {
                    assertEquals(case.accepted, jvm != null)
                    assertEquals(case.accepted, other != null)
                    if (jvm != null && other != null) {
                        assertEquals(jvm.getType(), other.getType())
                        assertEquals(jvm.getSecretEncoded(), other.getSecretEncoded())
                        assertEquals(jvm.getCounter(), other.getCounter())
                        assertEquals(jvm.getThumbnailName(), other.getThumbnailName())
                        fun fields(json: String): Map<String, String> {
                            val doc = EntryDocumentCodec().decode(json).document!!
                            return try { doc.entries.single().fields().mapValues { it.value.json() } }
                            finally { doc.destroy() }
                        }
                        val a = fields(VaultJson.entriesToString(listOf(jvm)))
                        val b = fields(portable!!)
                        for (key in listOf("future", "last_used", "used_frequency", "details_visible"))
                            assertEquals(a[key], b[key])
                    }
                } finally { jvm?.destroy(); other?.destroy() }
            }
        } finally { original.destroy() }
    }


    @Test fun steamEditsPreserveSelectedAlgorithmAndCreationUsesCanonicalParameters() {
        val source = """[{"type":"STEAM","label":"entry","issuer":"Steam","secret":"JBSWY3DPEHPK3PXP","digits":5,"period":45,"algorithm":"SHA512"}]"""
        val original = VaultJson.stringToEntries(source).single()
        try {
            val input = ManualEntryInput.fromEntry(original).copy(timing = "60")
            val jvm = input.build(original)
            val codec = EntryDraftCodec()
            val edited = codec.submit(source, "STEAM", mapOf("label" to "entry", "issuer" to "Steam",
                "digits" to "5", "period" to "60", "algorithm" to "SHA512"),
                "Default", "Default", null, true, 2).json!!
            val portable = VaultJson.stringToEntries(edited).single()
            try {
                assertEquals(jvm.getAlgorithm(), portable.getAlgorithm())
                assertEquals(jvm.getPeriod(), portable.getPeriod())
                assertEquals(jvm.getSecretEncoded(), portable.getSecretEncoded())
            } finally { jvm.destroy(); portable.destroy() }
            val created = codec.submit(null, "STEAM", mapOf("label" to "entry", "secret" to "JBSWY3DPEHPK3PXP",
                "digits" to "invalid", "period" to "invalid", "algorithm" to "SHA512"),
                "Default", "Default", null, false, 2).json!!
            val fresh = VaultJson.stringToEntries(created).single()
            try {
                assertEquals(5, fresh.getDigits())
                assertEquals(30, fresh.getPeriod())
                assertEquals("SHA1", fresh.getAlgorithm().name)
            } finally { fresh.destroy() }
        } finally { original.destroy() }
    }

    @Test fun noteAndSshEditsDoNotDiscardHiddenMetadata() {
        val codec = EntryDraftCodec()
        val note = """[{"type":"NOTE","label":"entry","secret":"OBZGS5TBOQ","hidden_label":"keep"}]"""
        val noteInput = VaultJson.stringToEntries(note).single()
        try {
            val jvm = ManualEntryInput.fromEntry(noteInput).build(noteInput)
            val portable = codec.submit(note, "NOTE", mapOf("label" to "entry"), "Default", "Default", null, true, 2).json!!
            val other = VaultJson.stringToEntries(portable).single()
            try { assertEquals("keep", jvm.getHiddenLabel()); assertEquals(jvm.getHiddenLabel(), other.getHiddenLabel()) }
            finally { jvm.destroy(); other.destroy() }
        } finally { noteInput.destroy() }
        val ssh = codec.create("SSH_KEY", mapOf("label" to "entry", "publicKey" to "public", "privateKey" to "private"),
            "Default", true, 1).json!!.dropLast(2) + ",\"hidden_label\":\"keep\"}]"
        val sshInput = VaultJson.stringToEntries(ssh).single()
        try {
            val jvm = ManualEntryInput.fromEntry(sshInput).copy(publicKey = "public").build(sshInput)
            val portable = codec.submit(ssh, "SSH_KEY", mapOf("label" to "entry", "publicKey" to "public"),
                "Default", "Default", null, true, 2).json!!
            val other = VaultJson.stringToEntries(portable).single()
            try { assertEquals("keep", jvm.getHiddenLabel()); assertEquals(jvm.getHiddenLabel(), other.getHiddenLabel()) }
            finally { jvm.destroy(); other.destroy() }
        } finally { sshInput.destroy() }
    }

    @Test fun sshKeysAreRetainedOrReplacedIndependentlyAcrossEditors() {
        val codec = EntryDraftCodec()
        val source = codec.create("SSH_KEY", mapOf("label" to "entry", "publicKey" to "old public\n",
            "privateKey" to "old private\n", "sshPassword" to "old password"), "Default", true, 1).json!!
        val original = VaultJson.stringToEntries(source).single()
        try {
            data class Case(val publicKey: String, val privateKey: String, val password: String,
                            val clear: Boolean, val expectedPublic: String, val expectedPrivate: String, val expectedPassword: String)
            val cases = listOf(
                Case("", "", "", false, "old public\n", "old private\n", "old password"),
                Case("new public\n", "", "", false, "new public\n", "old private\n", "old password"),
                Case("", "new private\n", "new password", false, "old public\n", "new private\n", "new password"),
                Case("", "", "", true, "old public\n", "old private\n", "")
            )
            for (case in cases) {
                val input = ManualEntryInput.fromEntry(original).copy(publicKey = case.publicKey,
                    secret = case.privateKey, sshPassword = case.password, clearSshPassword = case.clear)
                val jvm = input.build(original)
                val json = codec.submit(source, "SSH_KEY", mapOf("label" to "entry", "publicKey" to case.publicKey,
                    "privateKey" to case.privateKey, "sshPassword" to case.password, "clearSshPassword" to case.clear.toString()),
                    "Default", "Default", null, true, 2).json!!
                val portable = VaultJson.stringToEntries(json).single()
                try {
                    for (entry in listOf(jvm, portable)) {
                        assertEquals(case.expectedPublic, entry.getSshKeys().publicKey)
                        assertEquals(case.expectedPrivate, entry.getSshKeys().privateKey)
                        assertEquals(case.expectedPassword, entry.getSshConnection()?.password.orEmpty())
                    }
                } finally { jvm.destroy(); portable.destroy() }
            }
        } finally { original.destroy() }
    }

    @Test fun unicodeWhitespaceIsNormalizedOnlyForOtpSecretsOnBothPaths() {
        val spaced = "JBSW\u00a0Y3DP\u2009EHPK\u20283PXP"
        val jvm = ManualEntryInput(type = Entry.OTPType.TOTP, label = "entry", secret = spaced).build()
        val json = EntryDraftCodec().submit(null, "TOTP", mapOf("label" to "entry", "secret" to spaced,
            "digits" to "6", "period" to "30"), "Default", "Default", null, false, 1).json!!
        val portable = VaultJson.stringToEntries(json).single()
        try { assertEquals(jvm.getSecretEncoded(), portable.getSecretEncoded()) }
        finally { jvm.destroy(); portable.destroy() }
    }

}
