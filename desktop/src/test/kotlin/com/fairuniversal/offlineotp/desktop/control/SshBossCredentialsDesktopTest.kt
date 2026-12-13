package com.fairuniversal.offlineotp.desktop.control

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import com.fairuniversal.offlineotp.Database.Entry
import com.fairuniversal.offlineotp.Utilities.SshBossCredentials
import com.fairuniversal.offlineotp.Utilities.SshConnection
import com.fairuniversal.offlineotp.desktop.storage.DesktopStorage
import java.nio.charset.StandardCharsets
import java.nio.file.Files

class SshBossCredentialsDesktopTest {
    private val vaultPass = "desktop-vault-password"

    @Test
    fun desktopBackupRestoreAndEntryEditorRoundTripSshBossVaultAndSessionsIni() {
        val dir = Files.createTempDirectory("offlineotp-sshboss-").toFile()
        val controller = VaultController(DesktopStorage.open(dir))
        val loaded = controller.createVault(vaultPass) as VaultController.Session.Loaded
        val state = DesktopVaultState(loaded.key)
        val editor = EntryEditor(controller, state)

        val ini = """
            [Core Router]
            protocol=ssh
            host=router.internal
            port=22
            username=admin
            password=router-pass
        """.trimIndent().toByteArray(StandardCharsets.UTF_8)

        val importedIni = SshBossCredentials.importBytes(ini)
        assertEquals(1, editor.importEntries(importedIni))

        val sshEntry = Entry.sshKey(
            "ssh-ed25519 AAAAC3NzaC1lZDI1NTE5AAAAIRouter admin@router.internal",
            "-----BEGIN OPENSSH PRIVATE KEY-----\ncm91dGVyLWtleQ==\n-----END OPENSSH PRIVATE KEY-----\n",
            "router.internal",
            "Router Key",
            arrayListOf("infra"),
            SshConnection.of("router.internal", 22, "admin", "router-pass")
        )
        assertTrue(editor.add(sshEntry))

        val exportedBytes = SshBossCredentials.exportVault(
            state.entries(),
            "sshboss-interchange-pass"
        )

        // Standard Desktop encrypted backup restore opens SSHBVLT2 files directly too!
        val dir2 = Files.createTempDirectory("offlineotp-sshboss-2-").toFile()
        val controller2 = VaultController(DesktopStorage.open(dir2))
        val loaded2 = controller2.createVault(vaultPass) as VaultController.Session.Loaded
        val state2 = DesktopVaultState(loaded2.key)
        assertEquals(
            2,
            BackupCoordinator(controller2, state2).restoreEncrypted(
                "sshboss-interchange-pass",
                exportedBytes
            )
        )
        val restoredEntries = state2.entries()
        assertEquals(2, restoredEntries.size)
        assertTrue(restoredEntries.any { it.isSshKey() && it.getLabel() == "Router Key" })
        assertTrue(restoredEntries.any { it.isPassword() && it.getLabel() == "Core Router" })
    }
}
