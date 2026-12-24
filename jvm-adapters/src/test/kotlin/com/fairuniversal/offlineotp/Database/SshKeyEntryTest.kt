package com.fairuniversal.offlineotp.Database

import com.fairuniversal.offlineotp.domain.InterchangeEncoding
import com.fairuniversal.offlineotp.domain.SshEntryCodec
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import com.fairuniversal.offlineotp.Utilities.EncryptedBackupCodec
import com.fairuniversal.offlineotp.Utilities.SshKeyMaterial

class SshKeyEntryTest {
    private val publicKey = "ssh-ed25519 AAAAC3NzaC1lZDI1NTE5AAAA test@example\n"
    private val privateKey = "-----BEGIN OPENSSH PRIVATE KEY-----\n" + "X".repeat(4096) +
        "\n-----END OPENSSH PRIVATE KEY-----\n"
    private fun entry(pub: String = publicKey, priv: String = privateKey) =
        Entry.sshKey(pub, priv, "", "server")

    private fun connection() = SshEntryCodec().destination("example.com", 2222, "alice", "correct horse")!!

    @Test fun eitherOrBothFieldsRoundTripThroughEncryptedBackup() {
        for ((pub, priv) in listOf(publicKey to "", "" to privateKey, publicKey to privateKey)) {
            val original = entry(pub, priv)
            val json = VaultJson.entriesToString(listOf(original))
            val backup = EncryptedBackupCodec.seal("test-password", json)
            val restored = VaultJson.stringToEntries(EncryptedBackupCodec.open("test-password", backup)).single()
            assertEquals(Entry.OTPType.SSH_KEY, restored.getType())
            assertEquals(pub, restored.getSshKeys().publicKey)
            assertEquals(priv, restored.getSshKeys().privateKey)
            assertEquals(false,restored.toJSON().has("tags"))
            assertFalse(restored.updateOTP(false))
            assertFalse(restored.isTimeBased())
            assertFalse(restored.hasCopyableToken())
            try { restored.toUriString(); throw AssertionError("SSH key exported as OTP") }
            catch (_: IllegalArgumentException) { }
        }
    }

    @Test fun boundariesAndInvalidUnicodeAreRejectedWithoutChangingKeys() {
        assertEquals(SshKeyMaterial.MAX_KEY_BYTES, entry("x".repeat(SshKeyMaterial.MAX_KEY_BYTES), "").getSshKeys().publicKey.length)
        for ((pub, priv) in listOf("" to "", " " to "\n", "x".repeat(SshKeyMaterial.MAX_KEY_BYTES + 1) to "",
                "" to "🔐".repeat(SshKeyMaterial.MAX_KEY_BYTES / 4 + 1), "\uD800" to "")) {
            try { entry(pub, priv); throw AssertionError("invalid keys accepted") }
            catch (_: IllegalArgumentException) { }
        }
        val original = entry()
        assertEquals("SshKeyMaterial.Keys(redacted)", original.getSshKeys().toString())
    }

    private fun refused(json: JSONObject): Boolean =
        try { Entry(json).destroy(); false } catch (_: IllegalArgumentException) { true }

    @Test fun malformedOrTruncatedSshDocumentsFailClosed() {
        val invalid = listOf(byteArrayOf(0, 0, 0, 9), byteArrayOf(0, 0, 0, 1, 0xc3.toByte(), 0, 0, 0, 0),
            byteArrayOf(0, 0, 0, 0, 0, 0, 0, 0), ByteArray(SshKeyMaterial.MAX_ENCODED_BYTES + 1))
        for (bytes in invalid) {
            val json = JSONObject().put("type", "SSH_KEY").put("label", "server")
                .put("secret", InterchangeEncoding.base32(bytes))
            assertTrue(refused(json))
        }
    }

    @Test fun connectionFieldsSurviveTheEncryptedVaultAndBackup() {
        val original = Entry.sshKey(publicKey, privateKey, "work", "server", connection())
        val json = VaultJson.entriesToString(listOf(original))
        val backup = EncryptedBackupCodec.seal("test-password", json)
        val restored = VaultJson.stringToEntries(EncryptedBackupCodec.open("test-password", backup)).single()

        val details = restored.getSshConnection()!!
        assertEquals("example.com", details.host)
        assertEquals(2222, details.port)
        assertEquals("alice", details.username)
        assertEquals("correct horse", details.password)
        assertEquals("alice@example.com:2222", details.summary)
        // The previously existing fields are untouched by the new ones.
        assertEquals(publicKey, restored.getSshKeys().publicKey)
        assertEquals(privateKey, restored.getSshKeys().privateKey)
        assertEquals(false,restored.toJSON().has("tags"))
    }

    @Test fun connectionFieldsAreOptionalAndLeaveOlderDocumentsByteIdentical() {
        val withoutConnection = entry()
        assertFalse(withoutConnection.toJSON().has("ssh_host"))
        assertFalse(withoutConnection.toJSON().has("ssh_port"))
        assertFalse(withoutConnection.toJSON().has("ssh_username"))
        assertFalse(withoutConnection.toJSON().has("ssh_password"))
        // A document written without the fields parses back to "no connection" rather than blanks.
        val restored = Entry(withoutConnection.toJSON())
        assertNull(restored.getSshConnection())

        // Partial metadata is allowed: a host without a password is still stored.
        val hostOnly = Entry.sshKey(publicKey, privateKey, "", "server", SshEntryCodec().destination("example.com", 0, "", "")).toJSON()
        assertTrue(hostOnly.has("ssh_host"))
        assertFalse(hostOnly.has("ssh_port"))
        assertFalse(hostOnly.has("ssh_password"))
        val partial = Entry(hostOnly).getSshConnection()!!
        assertEquals("example.com", partial.host)
        assertEquals(0, partial.port)
        assertEquals("", partial.password)
    }

    @Test fun onlySshKeyEntriesCarryConnectionMetadata() {
        // Changing the type away from SSH_KEY drops the metadata instead of storing it on a TOTP.
        val key = Entry.sshKey(publicKey, privateKey, "", "server", connection())
        key.setType(Entry.OTPType.TOTP)
        assertNull(key.getSshConnection())

        // Non-SSH documents that carry the keys anyway are ignored, not applied.
        val json = JSONObject().put("type", "TOTP").put("label", "OTP").put("issuer", "Issuer")
            .put("secret", "JBSWY3DPEHPK3PXP").put("ssh_host", "example.com")
        val parsed = Entry(json)
        assertNull(parsed.getSshConnection())
        parsed.destroy()
    }

    @Test fun unusableConnectionDocumentsAreRejected() {
        fun document(host: Any?, port: Any?): JSONObject {
            val json = JSONObject().put("type", "SSH_KEY").put("label", "server")
                .put("secret", InterchangeEncoding.base32(SshKeyMaterial.encode(publicKey, privateKey)))
            if (host != null) json.put("ssh_host", host)
            if (port != null) json.put("ssh_port", port)
            return json
        }
        assertFalse(refused(document("example.com", 2222)))
        for (json in listOf(
            document("example.com", 0),                      // a stored port is never 0
            document("example.com", 65536),                  // above the port range
            document("example.com", 22.5),                   // not a whole number
            document("exam ple.com", 22),                    // whitespace in a host name
            document("h".repeat(SshEntryCodec.MAX_HOST_CHARS + 1), 22),
            document("example.com", null)                    // valid: port omitted
        ).dropLast(1)) {
            assertTrue("$json", refused(json))
        }
        assertFalse(refused(document("example.com", null)))
    }

    @Test fun entriesDifferingOnlyByConnectionTargetAreNotDuplicates() {
        val one = Entry.sshKey(publicKey, privateKey, "", "server",
            SshEntryCodec().destination("one.example.com", 22, "alice", ""))
        val two = Entry.sshKey(publicKey, privateKey, "", "server",
            SshEntryCodec().destination("two.example.com", 22, "alice", ""))
        val sameTargetDifferentPassword = Entry.sshKey(publicKey, privateKey, "", "server",
            SshEntryCodec().destination("one.example.com", 22, "alice", "other"))
        assertFalse(one == two)
        assertFalse(one.hashCode() == two.hashCode())
        // The password is not part of the identity, so the same key/target stays one entry.
        assertTrue(one == sameTargetDifferentPassword)
        assertEquals(one.hashCode(), sameTargetDifferentPassword.hashCode())
    }

}
