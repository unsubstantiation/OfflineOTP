package com.fairuniversal.offlineotp.desktop.qr

import java.awt.Point
import java.awt.Rectangle
import java.awt.image.BufferedImage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ScreenRegionQrCaptureTest {
    @Test fun dragNormalizationHandlesEitherDirectionAndClampsToTheDisplay() {
        val bounds = Rectangle(10, 20, 100, 80)
        assertEquals(Rectangle(20, 30, 40, 50),
            ScreenRegionQrCapture.normalize(Point(60, 80), Point(20, 30), bounds))
        assertEquals(Rectangle(10, 20, 20, 30),
            ScreenRegionQrCapture.normalize(Point(-100, -100), Point(30, 50), bounds))
        assertNull(ScreenRegionQrCapture.normalize(Point(200, 200), Point(300, 300), bounds))
        assertNull(ScreenRegionQrCapture.normalize(Point(30, 40), Point(30, 40), bounds))
    }

    @Test fun cropCopiesPixelsInsteadOfRetainingTheFullSnapshot() {
        val source = BufferedImage(4, 4, BufferedImage.TYPE_INT_RGB)
        for (y in 0 until 4) for (x in 0 until 4) source.setRGB(x, y, 0xFF000000.toInt() or (x * 16 + y))
        val cropped = ScreenRegionQrCapture.crop(source, Rectangle(1, 1, 2, 2))
        checkNotNull(cropped)
        assertEquals(2, cropped.width)
        assertEquals(2, cropped.height)
        assertEquals(source.getRGB(1, 1), cropped.getRGB(0, 0))
        assertEquals(source.getRGB(2, 2), cropped.getRGB(1, 1))
        cropped.setRGB(0, 0, 0)
        assertTrue("the crop must not share the source raster", source.getRGB(1, 1) != 0)
        assertNull(ScreenRegionQrCapture.crop(source, Rectangle(20, 20, 2, 2)))
        assertNull(ScreenRegionQrCapture.crop(source, Rectangle(0, 0, 0, 2)))
    }

    @Test fun cropMapsLogicalSelectionThroughHiDpiBitmapScale() {
        val source = BufferedImage(8, 8, BufferedImage.TYPE_INT_RGB)
        for (y in 0 until 8) for (x in 0 until 8) source.setRGB(x, y, 0xFF000000.toInt() or (x * 8 + y))
        val cropped = ScreenRegionQrCapture.crop(source, Rectangle(1, 1, 2, 2), Rectangle(0, 0, 4, 4))
        checkNotNull(cropped)
        assertEquals(4, cropped.width)
        assertEquals(4, cropped.height)
        assertEquals(source.getRGB(2, 2), cropped.getRGB(0, 0))
        assertEquals(source.getRGB(5, 5), cropped.getRGB(3, 3))
    }
}
