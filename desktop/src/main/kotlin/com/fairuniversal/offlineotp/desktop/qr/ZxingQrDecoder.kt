package com.fairuniversal.offlineotp.desktop.qr

import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.ReaderException
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader
import com.fairuniversal.offlineotp.Utilities.BoundedInputReader
import com.fairuniversal.offlineotp.Utilities.InputPolicy
import com.fairuniversal.offlineotp.Utilities.QrImageDecoder

import java.io.ByteArrayInputStream
import java.util.EnumMap
import java.util.Vector
import javax.imageio.ImageIO
import javax.imageio.ImageReader

/**
 * [QrImageDecoder] backed by zxing-core over a JDK `ImageIO` bitmap. It reproduces the Android
 * `ScanQRCodeFromFile` policy: reject oversize documents before decoding, validate pixel
 * dimensions with the shared [InputPolicy.validImage], and try a normal QR decode followed by a
 * TRY_HARDER pass, returning null when no code is found. File input is bounded before decoding;
 * an in-memory bitmap uses the same [InputPolicy.validImage] check for screen-region captures.
 *
 * The class is compile-verified in the sandbox against narrow zxing stubs; the real-pixel round
 * trip runs under the Gradle build that declares zxing-core. The pre-reader rejection branches are
 * covered headlessly because they return before any zxing call.
 */
class ZxingQrDecoder : QrImageDecoder {

    override fun decode(imageBytes: ByteArray): String? {
        if (imageBytes.isEmpty() || imageBytes.size > BoundedInputReader.MAX_DOCUMENT_BYTES) return null

        // Read the header dimensions first and reject oversize images before the full bitmap is
        // decoded, matching Android's inJustDecodeBounds pre-check in ScanQRCodeFromFile.
        val image = readBoundedImage(imageBytes) ?: return null
        return decode(image)
    }

    /** Decode an already bounded in-memory image, used by the local screen-region crop path. */
    fun decode(image: java.awt.image.BufferedImage): String? {
        val width = image.width
        val height = image.height
        if (!InputPolicy.validImage(width, height)) return null
        return try {
            val pixels = IntArray(width * height)
            image.getRGB(0, 0, width, height, pixels, 0, width)

            val source = RGBLuminanceSource(width, height, pixels)
            val bitmap = BinaryBitmap(HybridBinarizer(source))
            val reader = QRCodeReader()

            val formats = Vector<BarcodeFormat>().apply { add(BarcodeFormat.QR_CODE) }
            val hints = EnumMap<DecodeHintType, Any>(DecodeHintType::class.java).apply {
                put(DecodeHintType.POSSIBLE_FORMATS, formats)
            }

            // First pass with the standard hints, then a TRY_HARDER retry, matching the Android helper.
            runCatching { reader.decode(bitmap, hints)?.getText() }
                .getOrNull()
                ?.let { return it }

            val harder = EnumMap<DecodeHintType, Any>(hints).apply {
                put(DecodeHintType.TRY_HARDER, true)
            }
            try {
                reader.decode(bitmap, harder).getText()
            } catch (error: ReaderException) {
                null
            }
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Resolves the image through an [ImageReader] so the declared pixel dimensions are available
     * from the header before any pixel allocation. An unsupported or malformed container, or one
     * whose dimensions fail [InputPolicy.validImage], returns null rather than consuming memory.
     */
    private fun readBoundedImage(imageBytes: ByteArray): java.awt.image.BufferedImage? {
        val stream = ImageIO.createImageInputStream(ByteArrayInputStream(imageBytes)) ?: return null
        val readers: Iterator<ImageReader> = ImageIO.getImageReaders(stream)
        if (!readers.hasNext()) {
            stream.close()
            return null
        }
        val reader = readers.next()
        return try {
            reader.input = stream
            if (!InputPolicy.validImage(reader.getWidth(0), reader.getHeight(0))) return null
            reader.read(0)?.takeIf { InputPolicy.validImage(it.width, it.height) }
        } catch (_: Exception) {
            null
        } finally {
            runCatching { reader.dispose() }
            runCatching { stream.close() }
        }
    }
}
