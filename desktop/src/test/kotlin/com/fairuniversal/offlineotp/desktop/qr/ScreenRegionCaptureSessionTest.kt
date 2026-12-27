package com.fairuniversal.offlineotp.desktop.qr

import java.awt.Rectangle
import java.awt.image.BufferedImage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ScreenRegionCaptureSessionTest {
    private class TrackingImage(width: Int, height: Int) : BufferedImage(width, height, TYPE_INT_RGB) {
        var flushed = false
        var flushes = 0
        override fun flush() {
            flushed = true
            flushes++
            super.flush()
        }
    }

    private class FakeSelector : ScreenRegionSelector {
        var callback: ((Rectangle?) -> Unit)? = null
        var closed = false
        override fun close() { closed = true }
    }

    @Test fun selectionDeliversAnIndependentCropAndReleasesTheSnapshot() {
        val source = TrackingImage(4, 4)
        val selector = FakeSelector()
        var result: ScreenRegionCaptureResult? = null
        var before = 0
        var after = 0
        val session = ScreenRegionCaptureSession(
            capture = { source },
            selectorFactory = { _, _, callback -> selector.callback = callback; selector },
            beforeCapture = { before++ }, afterCapture = { after++ }
        )
        assertTrue(session.start(Rectangle(0, 0, 4, 4), { true }) { result = it })
        assertEquals(1, before)
        assertEquals(1, after)
        assertNull(result)
        selector.callback!!(Rectangle(1, 1, 2, 2))
        val captured = result as ScreenRegionCaptureResult.Captured
        assertEquals(2, captured.image.width)
        assertEquals(2, captured.image.height)
        assertTrue(captured.image !== source)
        assertTrue(source.flushed)
        assertEquals(1, source.flushes)
        assertTrue(selector.closed)
        selector.callback!!(Rectangle(0, 0, 1, 1))
        assertEquals(1, source.flushes)
        captured.image.flush()
        session.close()
    }

    @Test fun cancellationReleasesSnapshotAndInvalidatesLateSelection() {
        val source = TrackingImage(4, 4)
        val selector = FakeSelector()
        var result: ScreenRegionCaptureResult? = null
        val session = ScreenRegionCaptureSession(
            capture = { source },
            selectorFactory = { _, _, callback -> selector.callback = callback; selector }
        )
        assertTrue(session.start(Rectangle(0, 0, 4, 4), { true }) { result = it })
        session.cancel()
        assertTrue(selector.closed)
        assertTrue(source.flushed)
        assertNull(result)
        selector.callback!!(Rectangle(0, 0, 2, 2))
        assertNull(result)
        assertEquals(1, source.flushes)
        session.close()
        assertFalse(session.start(Rectangle(0, 0, 4, 4), { true }) { result = it })
    }

    @Test fun captureAndCropFailuresAreDistinctFromCancellation() {
        val selector = FakeSelector()
        var result: ScreenRegionCaptureResult? = null
        val failedCapture = ScreenRegionCaptureSession(
            capture = { null },
            selectorFactory = { _, _, _ -> error("selector must not open") }
        )
        assertTrue(failedCapture.start(Rectangle(0, 0, 4, 4), { true }) { result = it })
        assertTrue(result === ScreenRegionCaptureResult.Failed)
        failedCapture.close()

        val source = TrackingImage(4, 4)
        result = null
        val failedCrop = ScreenRegionCaptureSession(
            capture = { source },
            selectorFactory = { _, _, callback -> selector.callback = callback; selector }
        )
        assertTrue(failedCrop.start(Rectangle(0, 0, 4, 4), { true }) { result = it })
        selector.callback!!(Rectangle(20, 20, 2, 2))
        assertTrue(result === ScreenRegionCaptureResult.Failed)
        assertTrue(source.flushed)
        failedCrop.close()

        result = null
        val cancelled = ScreenRegionCaptureSession(
            capture = { TrackingImage(4, 4) },
            selectorFactory = { _, _, callback -> selector.callback = callback; selector }
        )
        assertTrue(cancelled.start(Rectangle(0, 0, 4, 4), { true }) { result = it })
        selector.callback!!(null)
        assertTrue(result === ScreenRegionCaptureResult.Cancelled)
        cancelled.close()
    }

    @Test fun inactiveSessionDoesNotCaptureOrOpenSelector() {
        var captures = 0
        val session = ScreenRegionCaptureSession(
            capture = { captures++; TrackingImage(4, 4) },
            selectorFactory = { _, _, _ -> error("selector must not open") }
        )
        var result: ScreenRegionCaptureResult? = null
        assertFalse(session.start(Rectangle(0, 0, 4, 4), { false }) { result = it })
        assertEquals(0, captures)
        assertNull(result)
        session.close()
    }
}
