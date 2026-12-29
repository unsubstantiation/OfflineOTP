package com.fairuniversal.offlineotp.domain

/**
 * How much picture a build may decode, stated once.
 *
 * The phone refuses an image before decoding it (`ScanQRCodeFromFile`), the desktop refuses every
 * candidate before handing it to a reader (`ZxingQrDecoder`), and both used to read the numbers from
 * `InputPolicy` in `:jvm-adapters`. The iPhone's reader is Kotlin in `:ui-foundation` and could not reach
 * `:jvm-adapters`, so it applied no bound at all — a 12 000-pixel photograph was refused by two builds and
 * decoded by the third.
 *
 * The rule lives here, where every build can see it, and `InputPolicy.validImage` delegates rather
 * than keeping a second copy.
 */
object ImageLimits {
    /** Longer side, in pixels. */
    const val MAX_DIMENSION = 8192

    /**
     * Total decoded pixels; `dimension²` alone would admit 67 million. Sized so an ordinary phone
     * photograph (about 12 MP) and a high-resolution screenshot are readable, while still bounding
     * the decoded bitmap (about 64 MB as ARGB_8888).
     */
    const val MAX_PIXELS = 16_000_000L

    /** True when an image of this size may be decoded. */
    fun valid(width: Int, height: Int): Boolean =
        width > 0 && height > 0 && width <= MAX_DIMENSION && height <= MAX_DIMENSION &&
            width.toLong() * height <= MAX_PIXELS
}
