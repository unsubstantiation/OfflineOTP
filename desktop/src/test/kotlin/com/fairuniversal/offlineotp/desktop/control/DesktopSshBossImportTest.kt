package com.fairuniversal.offlineotp.desktop.control

import com.fairuniversal.offlineotp.Database.Entry
import com.fairuniversal.offlineotp.Utilities.SshBossCredentials
import com.fairuniversal.offlineotp.desktop.storage.DesktopStorage
import java.io.File
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DesktopSshBossImportTest {
    private fun fixture() = File("jvm-adapters/src/test/resources/sshboss-portable-v1.backup").readBytes()

    private fun harness(test: (File, VaultController, DesktopVaultState) -> Unit) {
        val dir = Files.createTempDirectory("compose-sshboss-").toFile()
        val controller = VaultController(DesktopStorage.open(dir))
        val loaded = controller.createVault("vault-password") as VaultController.Session.Loaded
        val state = DesktopVaultState(loaded.key)
        try { test(dir, controller, state) } finally { state.lock(); dir.deleteRecursively() }
    }

    @Test fun currentPortableBackupIsPreviewedAndOnlyConfirmedEntriesPersist() = harness { dir, controller, state ->
        val source = File(dir, "current.sshboss").apply { writeBytes(fixture()) }
        val worker = ManualExecutor(); val ui = ManualExecutor()
        val importer = DesktopSshBossImport(state, worker, ui::execute, {}, EntryEditor(controller, state)::importEntries)
        try {
            importer.open(source); val request = importer.pending!!
            assertTrue(importer.submit(request, DesktopSshBossImport.Input("backup-password")) { true })
            worker.run(); ui.run()
            assertFalse(request.failed)
            assertEquals(2, request.count)
            assertEquals(2, request.choiceLabels.size)
            assertTrue(state.entries().isEmpty())
            assertTrue(importer.confirm(request) { true })
            assertEquals(2, state.entries().size)
            assertTrue(state.entries().any { it.isSshKey() && it.getIssuer() == "prod.example" })
            assertTrue(state.entries().any {
                it.isPassword() && it.getPasswordFields().value("password") == "login-secret"
            })
        } finally { importer.close() }
    }

    @Test fun wrongPasswordAndMasterKeyFileAreRejectedAndCorrectPasswordCanRetry() = harness { dir, controller, state ->
        val source = File(dir, "current.sshboss").apply { writeBytes(fixture()) }
        val unusedKey = File(dir, "sessions.key")
        val worker = ManualExecutor(); val ui = ManualExecutor()
        val importer = DesktopSshBossImport(state, worker, ui::execute, {}, EntryEditor(controller, state)::importEntries)
        try {
            importer.open(source); val request = importer.pending!!
            importer.submit(request, DesktopSshBossImport.Input("wrong")) { true }; worker.run(); ui.run()
            assertTrue(request.failed); assertTrue(request.count == null); assertTrue(state.entries().isEmpty())

            importer.submit(request, DesktopSshBossImport.Input("backup-password", unusedKey)) { true }
            worker.run(); ui.run()
            assertTrue(request.failed); assertTrue(request.count == null); assertTrue(state.entries().isEmpty())

            importer.submit(request, DesktopSshBossImport.Input("backup-password")) { true }
            worker.run(); ui.run()
            assertFalse(request.failed); assertEquals(2, request.count)
            importer.dismiss(request)
            assertTrue(state.entries().isEmpty())
        } finally { importer.close() }
    }

    @Test fun selectionImportsOnlyTheConfirmedCategoryAndRejectsStaleChoices() = harness { dir, controller, state ->
        val source = File(dir, "current.sshboss").apply { writeBytes(fixture()) }
        val worker = ManualExecutor(); val ui = ManualExecutor()
        val importer = DesktopSshBossImport(state, worker, ui::execute, {}, EntryEditor(controller, state)::importEntries)
        try {
            importer.open(source); val request = importer.pending!!
            importer.submit(request, DesktopSshBossImport.Input("backup-password")) { true }
            worker.run(); ui.run()
            val labels = request.choiceLabels
            assertEquals(2, labels.size)
            assertFalse(importer.confirmSelected(request, emptySet()) { true })
            assertFalse(importer.confirmSelected(request, setOf(99)) { true })
            assertTrue(state.entries().isEmpty())
            assertTrue(importer.confirmSelected(request, setOf(0)) { true })
            assertEquals(1, state.entries().size)
            val selected = state.entries().single()
            val selectedLabel = com.fairuniversal.offlineotp.ui.portable.SshBossCandidatePresentation.label(
                if (selected.isSshKey()) "SSH_KEY" else "PASSWORD", selected.getIssuer(), selected.getLabel())
            assertEquals(labels[0], selectedLabel)
            assertFalse(importer.confirmSelected(request, setOf(1)) { true })
        } finally { importer.close() }
    }

    @Test fun canceledQueuedInputsAndLateDecodedResultsAreDiscarded() = harness { dir, controller, state ->
        val worker = ManualExecutor(); val ui = ManualExecutor(); var decodes = 0
        val entries = arrayListOf(Entry.passwordFields("Session", "host", listOf(
            "url" to "sftp://host", "username" to "alice", "password" to "secret")))
        val entry = entries.single()
        val importer = DesktopSshBossImport(state, worker, ui::execute, {}, EntryEditor(controller, state)::importEntries,
            decode = { _, _ -> decodes++; entries })
        try {
            importer.open(File(dir, "unused")); val old = importer.pending!!
            importer.submit(old, DesktopSshBossImport.Input("never-read")) { true }; importer.dismiss(old); worker.run()
            assertEquals(0, decodes)
            importer.open(File(dir, "unused")); val current = importer.pending!!
            assertFalse(importer.submit(old, DesktopSshBossImport.Input("stale")) { true })
            importer.submit(current, DesktopSshBossImport.Input("secret")) { true }; worker.run()
            importer.close(); ui.run()
            assertEquals(1, decodes)
            assertEquals(0, entry.getSecretSize()); assertTrue(entries.isEmpty()); assertTrue(state.entries().isEmpty())
        } finally { importer.close() }
    }
}
