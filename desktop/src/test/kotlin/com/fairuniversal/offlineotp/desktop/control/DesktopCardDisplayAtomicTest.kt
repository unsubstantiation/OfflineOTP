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
            // The shared form always carries a concrete 0/2/3 group size, so a null in a
            // submitted selection is invalid and writes nothing; an unset stored value still
            // reads as null for the snapshot normalizer (never chosen means the default).
            assertFalse(controller.trySaveCardDisplaySelection(selection().copy(tokenGroupSize = null)))
            assertEquals(2, controller.savedTokenGroupSize())
            storage.preferences.putString(PreferencesExport.UI_SPLIT_GROUP_SIZE, "")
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
    @Test fun savingTheDialogStoresTheGestureTheUserChose() {
        // All five gestures are first-class tap modes on every host: an imported `copy_background`
        // or `SEND_KEYSTROKES` reads back as itself here, and the shared dialog offers every mode
        // (disabled only where the platform limits say this system cannot perform it). Saving
        // therefore stores the chosen mode's own name, plain COPY included.
        val dir = Files.createTempDirectory("tap-token-").toFile()
        try {
            val storage = DesktopStorage.open(dir)
            storage.preferences.putString(PreferencesExport.UI_TAP_SINGLE, "copy_background")
            storage.preferences.putString(PreferencesExport.UI_TAP_DOUBLE, "SEND_KEYSTROKES")
            val controller = VaultController(storage)
            assertEquals(PortableTapMode.COPY_BACKGROUND, controller.savedTapSingle())
            assertEquals(PortableTapMode.SEND_KEYSTROKES, controller.savedTapDouble())
            assertTrue(controller.trySaveCardDisplaySelection(selection().copy(
                tapSingle = PortableTapMode.COPY, tapDouble = PortableTapMode.COPY)))
            assertEquals("COPY", storage.preferences.getString(PreferencesExport.UI_TAP_SINGLE, ""))
            assertEquals("COPY", storage.preferences.getString(PreferencesExport.UI_TAP_DOUBLE, ""))
            // Choosing the specialised gestures stores them by name, and they reopen as themselves.
            assertTrue(controller.trySaveCardDisplaySelection(selection().copy(
                tapSingle = PortableTapMode.COPY_BACKGROUND, tapDouble = PortableTapMode.SEND_KEYSTROKES)))
            assertEquals("COPY_BACKGROUND", storage.preferences.getString(PreferencesExport.UI_TAP_SINGLE, ""))
            assertEquals("SEND_KEYSTROKES", storage.preferences.getString(PreferencesExport.UI_TAP_DOUBLE, ""))
            val reopened = VaultController(DesktopStorage.open(dir))
            assertEquals(PortableTapMode.COPY_BACKGROUND, reopened.savedTapSingle())
            assertEquals(PortableTapMode.SEND_KEYSTROKES, reopened.savedTapDouble())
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
