package com.fairuniversal.offlineotp.Utilities

import com.fairuniversal.offlineotp.Database.Entry
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/** Current backup ingress. Retired INI/BackupBundle/SSHBVLT2 import tests are replaced, not retained
 * as compatibility promises. Credential-interchange primitives/export have separate shared tests. */
class SshBossCredentialsTest {
    private fun fixture() = requireNotNull(javaClass.getResourceAsStream("/sshboss-portable-v1.backup")).use { it.readBytes() }

    @Test fun independentCategoryBackupImportsOnlySessionsAndKeysThroughJvmAdapter() {
        val wire = fixture(); val original = wire.copyOf()
        val entries = SshBossCredentials.importBytes(wire, "backup-password")
        try {
            assertEquals(2, entries.size)
            val key = entries.single { it.isSshKey() }
            val session = entries.single { it.isPassword() }
            assertTrue(key.getLabel().startsWith("Deploy key"))
            assertEquals("prod.example", key.getIssuer())
            val fields = session.getPasswordFields()
            assertEquals("alice", fields.value("username"))
            assertEquals("login-secret", fields.value("password"))
            val data = fields.value(SshBossCredentials.SESSION_JSON_COLUMN)
            for (secret in listOf("proxy-secret", "jump-secret", "private-key-passphrase", "jump-key-passphrase"))
                assertTrue(data.contains(secret))
            assertFalse(data.contains("DO-NOT-IMPORT")); assertFalse(data.contains("IGNORED-"))
            assertEquals(key.getLabel(), fields.value(SshBossCredentials.SSH_KEY_LABEL_COLUMN))
            assertEquals(key.getLabel(), fields.value(SshBossCredentials.TUNNEL_KEY_LABEL_COLUMN))
            assertArrayEquals(original, wire)
        } finally { entries.forEach { it.destroy() }; wire.fill(0); original.fill(0) }
    }
    @Test fun oldFormatsMissingPasswordWrongPasswordAndTamperingNeverImportPartially() {
        val wire = fixture()
        val rejected = listOf("SSHBVLT2".toByteArray(), "[session]\npassword=secret".toByteArray(),
            "[]".toByteArray(), "{\"version\":1,\"sessions_ini\":\"x\"}".toByteArray(), wire.copyOf(62))
        for (input in rejected) assertRejected { SshBossCredentials.importBytes(input, "backup-password") }
        assertRejected { SshBossCredentials.importBytes(wire) }
        assertRejected { SshBossCredentials.importBytes(wire, "wrong-password") }
        assertRejected { SshBossCredentials.importBytes(wire, "backup-password", ByteArray(32)) }
        for (offset in listOf(8, 19, 35, 47, wire.lastIndex)) {
            val changed = wire.copyOf(); changed[offset] = (changed[offset].toInt() xor 1).toByte()
            assertRejected { SshBossCredentials.importBytes(changed, "backup-password") }
        }
        assertTrue(SshBossCredentials.isEncryptedVault(wire))
        assertFalse(SshBossCredentials.needsSessionMasterKey(wire))
    }
    @Test fun credentialExportRemainsSeparateFromTheCurrentBackupImporter() {
        val entry = Entry.passwordFields("Session", "prod.example", listOf("url" to "sftp://prod.example:22", "username" to "alice", "password" to "secret"))
        try {
            val exported = SshBossCredentials.exportPlain(listOf(entry))
            try {
                val document = com.fairuniversal.offlineotp.domain.SshBossInterchangeCodec().importDocument(exported.toString(Charsets.UTF_8))
                assertTrue(document.contains("Session"))
                assertRejected { SshBossCredentials.importBytes(exported) }
            } finally { exported.fill(0) }
        } finally { entry.destroy() }
    }
    private fun assertRejected(block: () -> List<Entry>) {
        try {
            val entries = block(); entries.forEach { it.destroy() }
        } catch (_: Exception) { return }
        fail("Expected complete backup rejection")
    }
}
