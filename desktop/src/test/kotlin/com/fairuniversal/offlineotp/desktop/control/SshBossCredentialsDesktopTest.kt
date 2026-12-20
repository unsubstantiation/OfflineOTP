package com.fairuniversal.offlineotp.desktop.control

import com.fairuniversal.offlineotp.desktop.storage.DesktopStorage
import java.io.File
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SshBossCredentialsDesktopTest {
    private val vaultPass = "desktop-vault-password"

    @Test
    fun desktopRestoreUsesCurrentPortableBackupAndPersistsTheProjectedCredentials() {
        val dir = Files.createTempDirectory("offlineotp-sshboss-").toFile()
        val controller = VaultController(DesktopStorage.open(dir))
        val loaded = controller.createVault(vaultPass) as VaultController.Session.Loaded
        val state = DesktopVaultState(loaded.key)
        val backup = File("jvm-adapters/src/test/resources/sshboss-portable-v1.backup").readBytes()
        try {
            val restored = BackupCoordinator(controller, state).restoreEncrypted("backup-password", backup)
            assertEquals(2, restored)
            assertProjectedCredentials(state.entries())

            state.lock()
            val reopened = controller.openVault(vaultPass) as VaultController.Session.Loaded
            try { assertProjectedCredentials(reopened.entries) }
            finally { DesktopUnlockOperation.discard(reopened) }
        } finally {
            backup.fill(0)
            state.lock()
            dir.deleteRecursively()
        }
    }

    private fun assertProjectedCredentials(entries: List<com.fairuniversal.offlineotp.Database.Entry>) {
        assertEquals(2, entries.size)
        val key = entries.single { it.isSshKey() }
        val session = entries.single { it.isPassword() }
        assertTrue(key.getLabel().startsWith("Deploy key"))
        assertEquals("prod.example", key.getIssuer())
        val fields = session.getPasswordFields()
        assertEquals("alice", fields.value("username"))
        assertEquals("login-secret", fields.value("password"))
    }
}
