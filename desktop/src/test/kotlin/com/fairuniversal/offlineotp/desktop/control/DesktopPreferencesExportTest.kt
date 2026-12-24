package com.fairuniversal.offlineotp.desktop.control

import com.fairuniversal.offlineotp.Utilities.PreferencesExport
import com.fairuniversal.offlineotp.desktop.storage.DesktopStorage
import java.io.File
import java.nio.file.Files
import javax.crypto.spec.SecretKeySpec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DesktopPreferencesExportTest {
    private fun state() = DesktopVaultState(SecretKeySpec(ByteArray(32) { 1 }, "AES"))
    /*
     * `exportedFileContainsOnlyPortableCataloguedPreferences` was retired: it asserted that a vault
     * created, given an inactivity delay and a card layout, exports exactly three settings, and the
     * third was never written by anything. `PreferencesExport.export` writes the catalogued keys the
     * store actually holds — `DesktopPreferencesPort.read` answers null for an absent or empty value,
     * and creating a vault seeds no preference — so two is the whole of it. The count was wrong, not
     * the export, and the round-trip half of that test carried the same wrong number.
     *
     * What it proved that is still worth proving is below, without a count borrowed from the
     * catalogue: a real exported file carries no `auth_*` line, no vault password and no key the
     * catalogue does not name. That last part is the reason the test is not simply dropped —
     * `core`'s `PreferencesExportTest` proves the rule against a fake port, and this is the one place
     * that reads a file the desktop exporter actually wrote.
     */
    @Test fun anExportedFileCarriesNoSecretsOrUncataloguedKeys() {
        val dir = Files.createTempDirectory("compose-preferences-").toFile()
        val storage = DesktopStorage.open(dir); val controller = VaultController(storage)
        val loaded = controller.createVault("vault-password") as VaultController.Session.Loaded
        val state = DesktopVaultState(loaded.key); val worker = ManualExecutor(); val ui = ManualExecutor()
        val exporter = DesktopPreferencesExport(state, worker, ui::execute, controller::exportPreferences, {})
        try {
            controller.trySaveAutoLockSettings(60, false)
            controller.trySaveCardDisplaySelection(DesktopLayoutSettings.snapshot(controller).copy(layout = com.fairuniversal.offlineotp.ui.portable.PortableCardLayout.COMPACT))
            storage.preferences.putString("secret_backup_password", "must-not-export")
            storage.preferences.putString("unknown", "also-not-exported")
            val target = File(dir, "prefs.json")
            assertTrue(exporter.submit(target) { true }); worker.run(); ui.run()
            assertEquals(PlaintextExportStatus.SAVED, exporter.status)
            val text = target.readText()
            assertFalse(text.contains("auth_")); assertFalse(text.contains("must-not-export"))
            assertFalse(text.contains("also-not-exported")); assertFalse(text.contains("vault-password"))
        } finally { exporter.close(); state.lock(); dir.deleteRecursively() }
    }

    @Test fun canceledQueuedAndLateWorkCannotPublishSuccessAndBuffersAreWiped() {
        val state = state(); val worker = ManualExecutor(); val ui = ManualExecutor(); var writes = 0
        var bytes = byteArrayOf(1, 2)
        val exporter = DesktopPreferencesExport(state, worker, ui::execute,
            { PreferencesExport.Export(bytes, 1, emptyList()) }, {}, { _, _ -> writes++ })
        try {
            exporter.submit(File("unused")) { true }; exporter.dismiss(); worker.run()
            assertEquals(0, writes); assertTrue(bytes.all { it == 0.toByte() })
            bytes = byteArrayOf(3, 4)
            exporter.submit(File("unused")) { true }; worker.run()
            assertEquals(1, writes); assertTrue(bytes.all { it == 0.toByte() })
            exporter.close(); ui.run(); assertTrue(exporter.status == null)
            assertFalse(exporter.submit(File("unused")) { true })
        } finally { exporter.close(); state.lock() }
    }
    @Test fun failedWritesAndExpiredSnapshotsAreCleanedWithoutSuccess() {
        val state = state(); val worker = ManualExecutor(); val ui = ManualExecutor(); var active = true; var expire = false
        var bytes = byteArrayOf(7)
        val exporter = DesktopPreferencesExport(state, worker, ui::execute, {
            if (expire) active = false
            PreferencesExport.Export(bytes, 1, emptyList())
        }, {}, { _, _ -> throw java.io.IOException("private path") })
        try {
            exporter.submit(File("unused")) { active }; worker.run(); ui.run()
            assertEquals(PlaintextExportStatus.FAILED, exporter.status)
            assertTrue(bytes.all { it == 0.toByte() })
            bytes = byteArrayOf(8); expire = true
            exporter.dismiss() // the user closes the FAILED dialog before retrying, as in the UI
            assertFalse(exporter.submit(File("unused")) { active })
            assertTrue(bytes.all { it == 0.toByte() }); assertTrue(worker.tasks.isEmpty())
            assertTrue(exporter.status == null) // a lost-currency hand-off leaves no FAILED dialog
        } finally { exporter.close(); state.lock() }
    }
}
