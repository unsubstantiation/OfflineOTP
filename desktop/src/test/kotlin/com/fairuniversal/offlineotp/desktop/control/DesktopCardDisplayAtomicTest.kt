package com.fairuniversal.offlineotp.desktop.control

import com.fairuniversal.offlineotp.Utilities.PreferencesExport
import com.fairuniversal.offlineotp.desktop.storage.DesktopStorage
import com.fairuniversal.offlineotp.ui.portable.*
import java.nio.file.Files
import org.junit.Assert.assertTrue
import org.junit.Assert.assertFalse
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DesktopCardDisplayAtomicTest {
    private fun selection() = PortableCardDisplaySelection(PortableCardLayout.COMPACT, true, false, 2,
        false, PortableLabelDisplay.MULTILINE, false, 20, false, PortableTapMode.COPY,
        PortableTapMode.REVEAL, true, 60, 48, true, true)

    @Test fun completeSelectionReopensAndInvalidValuesDoNotPartiallyWrite() {
        val dir = Files.createTempDirectory("card-atomic-").toFile()
        try {
            val storage = DesktopStorage.open(dir); val controller = VaultController(storage)
            storage.preferences.putString("auth_salt", "synthetic-preserved")
            assertTrue(controller.trySaveCardDisplaySelection(selection()))
            val file = java.io.File(dir, DesktopStorage.SETTINGS_FILE)
            val before = file.readBytes()
            assertFalse(controller.trySaveCardDisplaySelection(selection().copy(labelSizeSp = 99)))
            assertFalse(controller.trySaveCardDisplaySelection(selection().copy(tokenGroupSize = 4)))
            assertFalse(controller.trySaveCardDisplaySelection(selection().copy(thumbnailSizeDp = 97)))
            assertFalse(controller.trySaveCardDisplaySelection(selection().copy(tapToRevealTimeoutSeconds = 601)))
            assertTrue(before.contentEquals(file.readBytes()))
            val reopened = VaultController(DesktopStorage.open(dir))
            assertEquals(20, reopened.savedLabelSizeSp()); assertEquals(48, reopened.savedThumbnailSizeDp())
            assertEquals(PortableTapMode.COPY, reopened.savedTapSingle()); assertEquals(60, reopened.savedTapToRevealTimeoutSeconds())
            assertTrue(reopened.savedHideIssuer()); assertTrue(reopened.savedMinimizeOnCopy())
            assertEquals("synthetic-preserved", storage.preferences.getString("auth_salt", ""))
            assertTrue(controller.trySaveCardDisplaySelection(selection().copy(tokenGroupSize = null)))
            assertNull(controller.savedTokenGroupSize())
        } finally { dir.deleteRecursively() }
    }
    @Test fun diskFailureLeavesCachedSelectionUnchanged() {
        val dir = Files.createTempDirectory("card-atomic-failure-").toFile()
        try {
            val controller = VaultController(DesktopStorage.open(dir))
            assertTrue(controller.trySaveCardDisplaySelection(selection()))
            dir.deleteRecursively(); dir.writeText("block writes")
            assertFalse(controller.trySaveCardDisplaySelection(selection().copy(hideIssuer = false, labelSizeSp = 14)))
            assertTrue(controller.savedHideIssuer()); assertEquals(20, controller.savedLabelSizeSp())
        } finally { dir.deleteRecursively() }
    }
    @Test fun savingTheDialogKeepsAnImportedGestureThisHostCannotPerform() {
        // A preferences document from the phone stores `copy_background`: copy the code and step aside.
        // The desktop can only copy, but saving its display dialog must not replace the token with
        // `COPY` — that would take the phone's gesture away the next time the same vault opens there.
        val dir = Files.createTempDirectory("tap-token-").toFile()
        try {
            val storage = DesktopStorage.open(dir)
            storage.preferences.putString(PreferencesExport.UI_TAP_SINGLE, "copy_background")
            storage.preferences.putString(PreferencesExport.UI_TAP_DOUBLE, "SEND_KEYSTROKES")
            val controller = VaultController(storage)
            assertEquals(PortableTapMode.COPY, controller.savedTapSingle())
            assertEquals(PortableTapMode.COPY, controller.savedTapDouble())
            assertTrue(controller.trySaveCardDisplaySelection(selection().copy(
                tapSingle = PortableTapMode.COPY, tapDouble = PortableTapMode.COPY)))
            assertEquals("copy_background", storage.preferences.getString(PreferencesExport.UI_TAP_SINGLE, ""))
            assertEquals("SEND_KEYSTROKES", storage.preferences.getString(PreferencesExport.UI_TAP_DOUBLE, ""))
            // Choosing something else is a real change and replaces the stored gesture.
            assertTrue(controller.trySaveCardDisplaySelection(selection().copy(
                tapSingle = PortableTapMode.REVEAL, tapDouble = PortableTapMode.REVEAL)))
            assertEquals("REVEAL", storage.preferences.getString(PreferencesExport.UI_TAP_SINGLE, ""))
            assertEquals("REVEAL", storage.preferences.getString(PreferencesExport.UI_TAP_DOUBLE, ""))
            assertEquals(PortableTapMode.REVEAL, VaultController(DesktopStorage.open(dir)).savedTapSingle())
        } finally { dir.deleteRecursively() }
    }

    @Test fun aStoredLabelSizeIsReadThroughTheSharedRule() {
        // The setting is either 0 ("no explicit size") or a size in the supported band; an imported or
        // older value outside the band is clamped, as the phone and the iPhone now read it, instead of
        // being thrown away.
        val dir = Files.createTempDirectory("label-size-").toFile()
        try {
            val storage = DesktopStorage.open(dir)
            val controller = VaultController(storage)
            val key = PreferencesExport.UI_LABEL_SIZE_SP
            for ((stored, read) in listOf(0 to 0, 18 to 18, 14 to 14, 7 to 12, 99 to 24, -3 to 0)) {
                storage.preferences.putInt(key, stored)
                assertEquals("stored $stored", read, controller.savedLabelSizeSp())
            }
        } finally { dir.deleteRecursively() }
    }

    @Test fun atomicCallbackUsesOneBatchAndChecksLifetimeAfterCommit() {
        val state = DesktopVaultState(javax.crypto.spec.SecretKeySpec(ByteArray(32), "AES"))
        var fail = true; var batches = 0; var applied = 0
        val editor = DesktopLayoutSettings(state, { selection() }, writeSelection = { batches++; !fail })
        try {
            editor.open(); val request = editor.pending!!
            assertFalse(editor.submit(request, selection(), { true }) { applied++ })
            assertTrue(request.failed); assertEquals(1, batches); assertEquals(0, applied)
            fail = false
            assertTrue(editor.submit(request, selection(), { true }) { applied++ })
            assertEquals(2, batches); assertEquals(1, applied)
            assertFalse(editor.submit(request, selection(), { true }) { applied++ })
            assertEquals(2, batches)
        } finally { editor.close(); state.lock() }
    }
    @Test fun autoLockBatchReopensTogetherAndKeepsOldPolicyOnFailedWrite() {
        val dir = Files.createTempDirectory("lock-atomic-failure-").toFile()
        try {
            val controller = VaultController(DesktopStorage.open(dir))
            assertTrue(controller.trySaveAutoLockSettings(45, true))
            val reopened = VaultController(DesktopStorage.open(dir))
            assertEquals(45, reopened.savedInactivityLockSeconds()); assertTrue(reopened.savedRelockOnBackground())
            assertFalse(controller.trySaveAutoLockSettings(-1, false))
            dir.deleteRecursively(); dir.writeText("block writes")
            assertFalse(controller.trySaveAutoLockSettings(0, false))
            assertEquals(45, controller.savedInactivityLockSeconds()); assertTrue(controller.savedRelockOnBackground())
        } finally { dir.deleteRecursively() }
    }

}
