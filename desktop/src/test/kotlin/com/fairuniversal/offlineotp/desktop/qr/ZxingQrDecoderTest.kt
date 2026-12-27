/*
 * Copyright (c) 2026 unsubstantiation (fairuniversal.com)
 *
 * Headless vectors for the rejection branches of the zxing QR decoder. The real-pixel round trip
 * is in ZxingQrPixelRoundTripTest and runs under Gradle; this sandbox compiles the adapter through
 * stubs, but every guard that runs before the reader is exercisable here: empty input, oversized
 * documents and unreadable image bytes all return null rather than throwing.
 */
package com.fairuniversal.offlineotp.desktop.qr

import org.junit.Assert.assertNull
import org.junit.Test
import com.fairuniversal.offlineotp.Utilities.BoundedInputReader

class ZxingQrDecoderTest {

    private val decoder = ZxingQrDecoder()

    @Test
    fun emptyAndOversizedInputIsRejectedBeforeAnyDecode() {
        assertNull(decoder.decode(ByteArray(0)))
        assertNull(decoder.decode(ByteArray(BoundedInputReader.MAX_DOCUMENT_BYTES + 1)))
    }

    @Test
    fun nonImageBytesDecodeToNullInsteadOfThrowing() {
        // ImageIO cannot parse arbitrary bytes, and the adapter must surface that as a null result.
        assertNull(decoder.decode("this is definitely not an image".toByteArray()))
    }
}
