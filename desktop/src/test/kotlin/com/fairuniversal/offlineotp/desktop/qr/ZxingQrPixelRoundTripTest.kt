package com.fairuniversal.offlineotp.desktop.qr

import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import javax.imageio.ImageIO

/**
 * Exercises the declared zxing-core implementation, not the compile-only sandbox stand-ins.
 * The sandbox marks its writer so this test can be reported as skipped there; Gradle resolves the
 * real library and executes the same PNG encode -> bounded ImageIO read -> ZXing decode path.
 */
class ZxingQrPixelRoundTripTest {

    @Test
    fun realZxingRoundTripsQrPngAndRejectsMalformedImage() {
        assumeTrue(
            "Requires real zxing-core; the sandbox writer does not encode pixels",
            hasRealZxingWriter(),
        )
        val payloads = listOf(
            "otpauth://totp/CCP:123456?secret=3KJPWL4V4MSKDPD6",
            "otpauth-migration://offline?data=ChYKA%2BD7%2FxIFYWxpY2UaACAAKAAwADgAEAIYASAAKAA%3D",
        )
        for (payload in payloads) {
            val matrix = QRCodeWriter().encode(payload, BarcodeFormat.QR_CODE, 320, 320)
            val image = BufferedImage(matrix.getWidth(), matrix.getHeight(), BufferedImage.TYPE_INT_RGB)
            for (y in 0 until matrix.getHeight()) {
                for (x in 0 until matrix.getWidth()) {
                    image.setRGB(x, y, if (matrix.get(x, y)) 0xff000000.toInt() else 0xffffffff.toInt())
                }
            }
            val png = ByteArrayOutputStream()
            assertTrue("PNG encoder unavailable", ImageIO.write(image, "png", png))
            assertEquals(payload, ZxingQrDecoder().decode(png.toByteArray()))
            assertEquals(payload, ZxingQrDecoder().decode(image))
            val cropped = checkNotNull(ScreenRegionQrCapture.crop(image,
                java.awt.Rectangle(0, 0, image.width, image.height)))
            assertEquals(payload, ZxingQrDecoder().decode(cropped))
            cropped.flush()
        }
        assertNull(ZxingQrDecoder().decode(byteArrayOf(1, 2, 3, 4)))
    }

    private fun hasRealZxingWriter(): Boolean = try {
        QRCodeWriter::class.java.getDeclaredField("sandboxStub")
        false
    } catch (_: NoSuchFieldException) {
        true
    }
}
