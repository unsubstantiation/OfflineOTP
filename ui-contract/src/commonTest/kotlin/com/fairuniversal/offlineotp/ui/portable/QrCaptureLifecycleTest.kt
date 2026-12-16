package com.fairuniversal.offlineotp.ui.portable

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class QrCaptureLifecycleTest {
    @Test fun admitsOneScannerAndOneResult() {
        val lifecycle = QrCaptureLifecycle()
        assertTrue(lifecycle.begin())
        assertFalse(lifecycle.begin())
        assertTrue(lifecycle.beginScanning())
        assertFalse(lifecycle.beginScanning())
        assertTrue(lifecycle.finish())
        assertTrue(lifecycle.closed)
        assertFalse(lifecycle.finish())
    }

    @Test fun pauseAllowsRestartButCancellationIsTerminal() {
        val lifecycle = QrCaptureLifecycle()
        assertTrue(lifecycle.begin())
        assertTrue(lifecycle.beginScanning())
        lifecycle.pauseScanning()
        assertTrue(lifecycle.beginScanning())
        lifecycle.cancel()
        assertFalse(lifecycle.beginScanning())
        assertFalse(lifecycle.finish())
    }
}
