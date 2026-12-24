package com.fairuniversal.offlineotp.desktop.control

import com.fairuniversal.offlineotp.Database.Entry
import com.fairuniversal.offlineotp.Database.VaultJson
import com.fairuniversal.offlineotp.Utilities.SshBossCredentials
import com.fairuniversal.offlineotp.domain.SshEntryCodec
import com.fairuniversal.offlineotp.ui.vault.ManualEntryInput
import java.io.File
import java.nio.file.Files
import javax.crypto.spec.SecretKeySpec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DesktopSshBossExportTest {
    private fun state() = DesktopVaultState(SecretKeySpec(ByteArray(32) { 1 }, "AES"))
    private fun password() = Entry.passwordFields("alice", "site", listOf("url" to "https://site", "username" to "alice", "password" to "private"))
    @Test fun plaintextRequiresDedicatedEncoderAndExplicitOptInAndExportsOnlySelectedIds() {
        val dir = Files.createTempDirectory("sshboss-selected-").toFile()
        val state = state(); val first = password(); val second = Entry.passwordFields("other", "site", listOf("url" to "sftp://other", "username" to "b", "password" to "second"))
        state.add(first); state.add(second)
        val worker = ManualExecutor(); val ui = ManualExecutor()
        val exporter = DesktopEncryptedExport(state, worker, ui::execute, {}, seal = DesktopSshBossExport::seal,
            snapshot = { DesktopSshBossExport.snapshot(state, setOf(second.getListId())) }, plainSeal = DesktopSshBossExport::plain)
        try {
            exporter.open(File(dir, "selected.json.aes")); val request = exporter.pending!!
            assertFalse(exporter.submit(request, "", ""))
            assertTrue(exporter.submit(request, "", "", plainText = true)); worker.run(); ui.run()
            assertFalse(File(dir, "selected.json.aes").exists())
            val plaintext = File(dir, "selected.json").readBytes()
            try {
                val document = com.fairuniversal.offlineotp.domain.SshBossInterchangeCodec()
                    .importDocument(String(plaintext, Charsets.UTF_8))
                val imported = VaultJson.stringToEntries(document)
                try { assertEquals("other", imported.single().getLabel()) } finally { imported.forEach { it.destroy() } }
                var rejectedAsBackup = false
                try {
                    val invalid = SshBossCredentials.importBytes(plaintext, null)
                    invalid.forEach { it.destroy() }
                } catch (_: Exception) { rejectedAsBackup = true }
                assertTrue(rejectedAsBackup)
            } finally { plaintext.fill(0) }
            val generic = DesktopEncryptedExport(state, worker, ui::execute, {})
            generic.open(File(dir, "forbidden.json"))
            assertFalse(generic.submit(generic.pending!!, "", "", plainText = true))
            assertTrue(worker.tasks.isEmpty()); generic.close()
            exporter.open(File(dir, "selected.json.aes"))
            assertTrue(exporter.submit(exporter.pending!!, "", "", plainText = true)); worker.run(); ui.run()
            assertEquals(DesktopEncryptedExport.Failure.EXISTS, exporter.pending!!.failure)
            exporter.dismiss(exporter.pending!!)
            exporter.open(File(dir, "cancelled.json.aes"))
            val cancelled = exporter.pending!!
            assertTrue(exporter.submit(cancelled, "", "", plainText = true))
            exporter.dismiss(cancelled); worker.run()
            assertFalse(File(dir, "cancelled.json").exists())
        } finally { exporter.close(); state.lock(); dir.deleteRecursively() }
    }

    @Test fun encryptedExportUsesDetachedCompatibleEntriesWithoutClaimingCurrentBackupImport() {
        val dir = Files.createTempDirectory("compose-sshboss-export-").toFile()
        val state = state(); val worker = ManualExecutor(); val ui = ManualExecutor()
        val credentials = password(); credentials.setDetailsVisible(false)
        state.add(credentials)
        state.add(Entry.sshKey("public", "private key", "server", "SSH", SshEntryCodec().destination("server", 2222, "alice", "ssh-password")))
        state.add(ManualEntryInput(secret = "JBSWY3DPEHPK3PXP").build())
        state.add(ManualEntryInput(type = Entry.OTPType.NOTE, label = "note", secret = "not exported").build())
        state.add(Entry.passwordArchive("archive.txt", "not exported".toByteArray()))
        state.ui().search("no matches")
        val exporter = DesktopEncryptedExport(state, worker, ui::execute, {}, seal = { password, document ->
            val detached = VaultJson.stringToEntries(document)
            try {
                assertEquals(2, detached.size)
                assertTrue(detached.all { it.isPassword() || it.isSshKey() })
                assertEquals("private", detached.single { it.isPassword() }.getPasswordFields().value("password"))
                assertEquals("alice", detached.single { it.isPassword() }.getLabel())
                assertEquals("private key", detached.single { it.isSshKey() }.getSshKeys().privateKey)
                assertEquals("ssh-password", detached.single { it.isSshKey() }.getSshConnection()!!.password)
            } finally { detached.forEach { it.destroy() } }
            DesktopSshBossExport.seal(password, document)
        }, snapshot = { DesktopSshBossExport.snapshot(state) })
        try {
            val target = File(dir, "sshboss.aes")
            exporter.open(target); val request = exporter.pending!!
            assertTrue(exporter.submit(request, "export-password", "export-password"))
            credentials.setLabel("changed after snapshot")
            worker.run(); assertFalse(exporter.saved); ui.run(); assertTrue(exporter.saved)
            assertEquals("changed after snapshot", credentials.getLabel())
            val bytes = target.readBytes()
            try {
                assertEquals("SSHBVLT2", String(bytes.copyOfRange(0, 8), Charsets.US_ASCII))
                assertFalse(SshBossCredentials.isEncryptedVault(bytes))
                var rejectedAsCurrentBackup = false
                try {
                    val invalid = SshBossCredentials.importBytes(bytes, "export-password")
                    invalid.forEach { it.destroy() }
                } catch (_: Exception) { rejectedAsCurrentBackup = true }
                assertTrue(rejectedAsCurrentBackup)
            } finally { bytes.fill(0) }
        } finally { exporter.close(); state.lock(); dir.deleteRecursively() }
    }
    @Test fun noCompatibleEntriesAndLockedStateCannotProduceSnapshot() {
        val state = state(); val worker = ManualExecutor(); val ui = ManualExecutor()
        state.add(ManualEntryInput(secret = "JBSWY3DPEHPK3PXP").build())
        val exporter = DesktopEncryptedExport(state, worker, ui::execute, {}, seal = DesktopSshBossExport::seal,
            snapshot = { DesktopSshBossExport.snapshot(state) })
        try {
            exporter.open(File("unused")); val request = exporter.pending!!
            assertFalse(exporter.submit(request, "p", "p"))
            assertEquals(DesktopEncryptedExport.Failure.EXPORT, request.failure)
            assertTrue(worker.tasks.isEmpty())
            state.lock(); var rejected = false
            try { DesktopSshBossExport.snapshot(state) } catch (_: IllegalStateException) { rejected = true }
            assertTrue(rejected)
        } finally { exporter.close(); state.lock() }
    }
    @Test fun existingFilesAreNeverOverwrittenAndCanceledWorkDoesNotWrite() {
        val dir = Files.createTempDirectory("compose-sshboss-existing-").toFile()
        val state = state(); state.add(password()); val worker = ManualExecutor(); val ui = ManualExecutor()
        val exporter = DesktopEncryptedExport(state, worker, ui::execute, {}, seal = DesktopSshBossExport::seal,
            snapshot = { DesktopSshBossExport.snapshot(state) })
        try {
            val target = File(dir, "exists.aes").apply { writeText("keep") }
            exporter.open(target); val request = exporter.pending!!
            exporter.submit(request, "p", "p"); worker.run(); ui.run()
            assertEquals(DesktopEncryptedExport.Failure.EXISTS, request.failure)
            assertEquals("keep", target.readText())
            exporter.dismiss(request)
            val canceled = File(dir, "canceled.aes")
            exporter.open(canceled); exporter.submit(exporter.pending!!, "p", "p"); exporter.close(); worker.run()
            assertFalse(canceled.exists())
        } finally { exporter.close(); state.lock(); dir.deleteRecursively() }
    }
    @Test fun encoderRejectsUnexpectedKindsRatherThanSilentlyDroppingThem() {
        val note = ManualEntryInput(type = Entry.OTPType.NOTE, label = "note", secret = "not a credential").build()
        try {
            var rejected = false
            try { DesktopSshBossExport.seal("p", VaultJson.entriesToString(listOf(note))) }
            catch (_: IllegalArgumentException) { rejected = true }
            assertTrue(rejected)
            assertTrue(note.getSecretSize() > 0)
        } finally { note.destroy() }
    }
}
