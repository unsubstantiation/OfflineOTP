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

    @Test fun selectorCanvasRegionIsCroppedThroughTheCaptureBoundsNotPixelBounds() {
        // The real selector reports rectangles in its canvas space — the capture bounds — while a
        // HiDPI Robot snapshot holds scale-folded pixels. The session must map the canvas region
        // through Rectangle(0, 0, bounds.width, bounds.height); mapping it through the bitmap's
        // own pixel size would grab the wrong area and look like a selection that does nothing.
        val bounds = Rectangle(0, 0, 400, 200)
        val scale = 2
        val source = TrackingImage(bounds.width * scale, bounds.height * scale)
        for (y in 0 until source.height) for (x in 0 until source.width)
            source.setRGB(x, y, 0xFF000000.toInt() or (x * 7 + y * 3))
        val selector = FakeSelector()
        var result: ScreenRegionCaptureResult? = null
        val session = ScreenRegionCaptureSession(
            capture = { source },
            selectorFactory = { _, _, callback -> selector.callback = callback; selector }
        )
        assertTrue(session.start(bounds, { true }) { result = it })
        // The drag the real AwtScreenRegionSelector reports: canvas space, normalized against the
        // selector's canvas rectangle, exactly as its mouse handlers do.
        selector.callback!!(ScreenRegionQrCapture.normalize(
            java.awt.Point(100, 40), java.awt.Point(200, 120),
            Rectangle(0, 0, bounds.width, bounds.height)))
        val captured = (result as ScreenRegionCaptureResult.Captured).image
        // A logical 100×80 rectangle at (100, 40) on a 2× bitmap: pixels (200, 80)–(400, 240).
        assertEquals(200, captured.width)
        assertEquals(160, captured.height)
        assertEquals(source.getRGB(200, 80), captured.getRGB(0, 0))
        assertEquals(source.getRGB(399, 239), captured.getRGB(199, 159))
        captured.flush()
        session.close()
    }
}
