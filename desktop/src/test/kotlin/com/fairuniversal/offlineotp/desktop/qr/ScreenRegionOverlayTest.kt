package com.fairuniversal.offlineotp.desktop.qr

import java.awt.Rectangle
import java.awt.image.BufferedImage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The selector's pixels, checked headless. The failure these guard is reported as "no rectangle is
 * ever created": when the whole snapshot is re-fitted and re-dimmed inside every paint, one drag
 * frame costs seconds and the rectangle never catches up with the pointer.
 */
class ScreenRegionOverlayTest {
    private fun solid(width: Int, height: Int, rgb: Int) =
        BufferedImage(width, height, BufferedImage.TYPE_INT_RGB).apply {
            for (y in 0 until height) for (x in 0 until width) setRGB(x, y, 0xFF000000.toInt() or rgb)
        }

    private fun surface(width: Int, height: Int) =
        BufferedImage(width, height, BufferedImage.TYPE_INT_RGB)

    private fun red(image: BufferedImage, x: Int, y: Int) = (image.getRGB(x, y) shr 16) and 0xFF

    @Test fun theSelectionStaysClearAndEverythingElseIsDimmed() {
        val overlay = ScreenRegionOverlay(solid(8, 8, 0xFFFFFF), emptyList(), 8, 8)
        val painted = surface(8, 8)
        val graphics = painted.createGraphics()
        overlay.paint(graphics, Rectangle(2, 2, 4, 4))
        graphics.dispose()

        // Inside the rectangle the snapshot is shown as captured.
        assertEquals(255, red(painted, 4, 4))
        // Outside it carries the reading dim: white under a 150/255 black veil.
        val corner = red(painted, 0, 0)
        assertTrue("outside the selection must be dimmed, was $corner", corner in 100..110)
        val above = red(painted, 4, 0)
        assertTrue("everything but the selection is dimmed, was $above", above in 100..110)
    }

    @Test fun theRectangleIsOutlinedSoItCannotBeMissed() {
        val overlay = ScreenRegionOverlay(solid(240, 160, 0xFFFFFF), emptyList(), 240, 160)
        val painted = surface(240, 160)
        val graphics = painted.createGraphics()
        overlay.paint(graphics, Rectangle(10, 20, 200, 120))
        graphics.dispose()

        // A white border on all four edges of the rectangle.
        assertTrue(red(painted, 10, 20) >= 240)
        assertTrue(red(painted, 209, 20) >= 240)
        assertTrue(red(painted, 10, 139) >= 240)
        assertTrue(red(painted, 209, 139) >= 240)
        // And the size readout, which hangs inside the rectangle: a drag never repaints outside it.
        var readout = false
        for (y in 120..135) for (x in 14..70) if (red(painted, x, y) < 100) readout = true
        assertTrue("the size readout is drawn inside the rectangle", readout)
    }

    @Test fun theInstructionsAreDrawnWithoutAnySnapshotLayer() {
        val painted = surface(320, 120)
        val graphics = painted.createGraphics()
        ScreenRegionOverlay.paintChrome(graphics, null, listOf("Drag around the QR code."))
        graphics.dispose()

        // The banner behind the words: proof the window shows instructions before the layers land.
        assertTrue(red(painted, 13, 13) < 100)
        assertEquals(0, painted.getRGB(300, 110) and 0xFFFFFF)
    }

    @Test fun theSnapshotIsFittedToTheDisplaySizeOnce() {
        val source = solid(16, 8, 0xFFFFFF)
        for (y in 0 until 8) for (x in 0 until 8) source.setRGB(x, y, 0xFFFF0000.toInt())
        val overlay = ScreenRegionOverlay(source, emptyList(), 8, 8)

        assertEquals(8, overlay.bright.width)
        assertEquals(8, overlay.bright.height)
        assertEquals(Rectangle(0, 0, 8, 8), overlay.bounds)
        // Left half red, right half white — already fitted before any paint is asked for.
        assertEquals(255, red(overlay.bright, 1, 4))
        assertEquals(0, overlay.bright.getRGB(1, 4) and 0xFF)
        assertEquals(255, overlay.bright.getRGB(7, 4) and 0xFF)
    }

    @Test fun aPaintTouchesOnlyThePixelsInsideItsClip() {
        // The window asks for the rectangle a drag moved, never for the whole screen; anything the
        // clip excludes keeps whatever was already on screen.
        val overlay = ScreenRegionOverlay(solid(64, 64, 0xFFFFFF), emptyList(), 64, 64)
        val painted = solid(64, 64, 0x00FF00)
        val graphics = painted.createGraphics()
        graphics.clipRect(10, 10, 8, 8)
        overlay.paint(graphics, Rectangle(10, 10, 8, 8))
        graphics.dispose()

        assertEquals(0x00FF00, painted.getRGB(0, 0) and 0xFFFFFF)
        assertEquals(0x00FF00, painted.getRGB(63, 63) and 0xFFFFFF)
        assertEquals(0x00FF00, painted.getRGB(9, 10) and 0xFFFFFF)
        assertEquals(0x00FF00, painted.getRGB(18, 10) and 0xFFFFFF)
    }

    @Test fun aDragDirtiesTheOldAndNewRectanglesOnly() {
        val bounds = Rectangle(0, 0, 1920, 1080)
        val first = Rectangle(100, 100, 20, 20)
        val second = Rectangle(300, 300, 40, 40)

        assertNull(ScreenRegionOverlay.dirtyArea(null, null, bounds))
        val started = ScreenRegionOverlay.dirtyArea(null, first, bounds)!!
        assertTrue(started.contains(first))
        val moved = ScreenRegionOverlay.dirtyArea(first, second, bounds)!!
        assertTrue(moved.contains(first))
        assertTrue(moved.contains(second))
        // A drag costs its own rectangles, not the screen.
        assertTrue("a drag repainted ${moved.width}x${moved.height} of the display",
            moved.width * moved.height < bounds.width * bounds.height / 10)
        assertNull("a rectangle outside the overlay dirties nothing",
            ScreenRegionOverlay.dirtyArea(Rectangle(5000, 5000, 10, 10), null, bounds))
    }

    @Test fun aSelectionIsClampedToTheOverlay() {
        val overlay = ScreenRegionOverlay(solid(32, 32, 0xFFFFFF), emptyList(), 32, 32)
        val painted = surface(32, 32)
        val graphics = painted.createGraphics()
        // A drag released past the edge of the window must not throw or paint outside.
        overlay.paint(graphics, Rectangle(-40, -40, 200, 200))
        graphics.dispose()
        assertEquals(255, red(painted, 31, 31))
        assertEquals(0xFFFFFF, painted.getRGB(16, 16) and 0xFFFFFF)
    }
}
