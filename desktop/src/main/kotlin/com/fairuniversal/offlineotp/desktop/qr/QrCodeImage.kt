package com.fairuniversal.offlineotp.desktop.qr

import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import com.fairuniversal.offlineotp.Database.Entry

/**
 * Renders an entry as a QR code, the desktop counterpart of Android's `menu_popup_show_qr_code`.
 *
 * Android hides that action for notes, SSH keys, password entries (single and archive) and email
 * accounts because those have no `otpauth://` form; [payloadFor] applies the same rule here so the
 * desktop menu can hide the item for exactly the same entries. The image work itself is
 * compile-checked in the sandbox (the zxing stubs never encode pixels); the real-pixel round trip
 * runs against zxing-core under Gradle, like [ZxingQrDecoder].
 *
 * The shared QR contract — error correction level L (zxing's default; the phone passes it
 * explicitly to CoreImage) and zxing's 4-module quiet zone. The matrix zxing emits therefore
 * already carries the blank border every scannable code needs; nothing downstream has to re-add
 * it, and the iPhone pads CoreImage's bare matrix by the same four modules.
 */
object QrCodeImage {

    /**
     * The `otpauth://` payload for [entry], or null when the entry cannot be encoded (notes, SSH
     * keys, passwords, password archives and email accounts), or when the URI itself is invalid.
     */
    fun payloadFor(entry: Entry): String? {
        // The kind rule is shared with Android's popup, so neither client can offer a code the
        // other refuses for the same entry.
        if (!entry.hasOtpUri()) return null
        return try {
            entry.toUriString().takeIf { it.isNotBlank() }
        } catch (_: IllegalArgumentException) {
            // A secret that cannot form a URI is reported as "no QR code" rather than a crash.
            null
        } catch (_: IllegalStateException) {
            null
        }
    }

    /** Compact `'1'`/`'0'` square module grid for Compose `QrCodeDialog` rendering. */
    data class Matrix(val size: Int, val bits: String) {
        override fun toString(): String = "Matrix(size=$size, redacted)"
    }

    /**
     * Encodes [payload] into a square `'1'`/`'0'` bit matrix suitable for the shared
     * Compose `QrCodeDialog(title, matrixSize, matrixBits, ...)` overload.
     */
    fun matrixFor(payload: String): Matrix {
        if (payload.isEmpty()) throw IllegalArgumentException("empty QR payload")
        val matrix = QRCodeWriter().encode(payload, BarcodeFormat.QR_CODE, 0, 0)
        val width = matrix.getWidth()
        val height = matrix.getHeight()
        if (width <= 0 || height <= 0) throw IllegalStateException("empty QR matrix")
        val side = maxOf(width, height)
        val chars = StringBuilder(side * side)
        for (y in 0 until side) {
            for (x in 0 until side) {
                val dark = x < width && y < height && matrix.get(x, y)
                chars.append(if (dark) '1' else '0')
            }
        }
        return Matrix(side, chars.toString())
    }

}
