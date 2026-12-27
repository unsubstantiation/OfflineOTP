package com.fairuniversal.offlineotp.desktop.qr

import com.fairuniversal.offlineotp.Utilities.InputPolicy
import java.awt.Color
import java.awt.Point
import java.awt.Rectangle
import java.awt.Robot
import java.awt.image.BufferedImage

/**
 * One-shot screen capture and local region cropping for the desktop host.
 *
 * The full-screen snapshot is only a selector aid. It is never passed to ZXing: [crop] maps the
 * selected display rectangle into image pixels, applies the shared decoded-image limits, and copies
 * just that region into a new bitmap. Callers own and must release both bitmaps.
 */
object ScreenRegionQrCapture {
    /** Capture the current desktop screen once. Unsupported/headless/denied capture returns null. */
    fun capture(bounds: Rectangle): BufferedImage? {
        if (bounds.width <= 0 || bounds.height <= 0) return null
        return try {
            Robot().createScreenCapture(bounds)
        } catch (_: Exception) {
            // Robot is unavailable in headless sessions and may be denied by the desktop session.
            null
        }
    }

    /** Normalize a drag in either direction and clamp it to the display bounds. */
    fun normalize(start: Point, end: Point, bounds: Rectangle): Rectangle? {
        if (bounds.width <= 0 || bounds.height <= 0) return null
        val left = minOf(start.x.toLong(), end.x.toLong()).coerceAtLeast(bounds.x.toLong())
        val top = minOf(start.y.toLong(), end.y.toLong()).coerceAtLeast(bounds.y.toLong())
        val right = maxOf(start.x.toLong(), end.x.toLong()).coerceAtMost(bounds.x.toLong() + bounds.width.toLong())
        val bottom = maxOf(start.y.toLong(), end.y.toLong()).coerceAtMost(bounds.y.toLong() + bounds.height.toLong())
        if (right <= left || bottom <= top) return null
        return Rectangle(left.toInt(), top.toInt(), (right - left).toInt(), (bottom - top).toInt())
    }

    /** Crop in image-pixel coordinates. */
    fun crop(image: BufferedImage, region: Rectangle): BufferedImage? =
        crop(image, region, Rectangle(0, 0, image.width, image.height))

    /**
     * Crop a display-coordinate [region] from [image], accounting for HiDPI scaling between the
     * selector's logical bounds and the captured bitmap. The returned bitmap is independent of
     * [image], so the full-screen snapshot can be released immediately afterwards.
     */
    fun crop(image: BufferedImage, region: Rectangle, displayBounds: Rectangle): BufferedImage? {
        if (image.width <= 0 || image.height <= 0 || displayBounds.width <= 0 || displayBounds.height <= 0) return null
        val selected = intersect(region, displayBounds) ?: return null
        val imageBounds = Rectangle(0, 0, image.width, image.height)
        val displayX = selected.x.toLong() - displayBounds.x.toLong()
        val displayY = selected.y.toLong() - displayBounds.y.toLong()
        val left = floorDiv(displayX * image.width.toLong(), displayBounds.width.toLong())
        val top = floorDiv(displayY * image.height.toLong(), displayBounds.height.toLong())
        val right = ceilDiv((displayX + selected.width.toLong()) * image.width.toLong(),
            displayBounds.width.toLong())
        val bottom = ceilDiv((displayY + selected.height.toLong()) * image.height.toLong(),
            displayBounds.height.toLong())
        val pixelRegion = intersect(
            Rectangle(left.toInt(), top.toInt(), (right - left).toInt(), (bottom - top).toInt()), imageBounds
        ) ?: return null
        if (!InputPolicy.validImage(pixelRegion.width, pixelRegion.height)) return null

        val cropped = BufferedImage(pixelRegion.width, pixelRegion.height, BufferedImage.TYPE_INT_RGB)
        val graphics = cropped.createGraphics()
        try {
            graphics.color = Color.WHITE
            graphics.fillRect(0, 0, cropped.width, cropped.height)
            graphics.drawImage(image, 0, 0, cropped.width, cropped.height,
                pixelRegion.x, pixelRegion.y, pixelRegion.x + pixelRegion.width, pixelRegion.y + pixelRegion.height, null)
        } finally {
            graphics.dispose()
        }
        return cropped
    }

    private fun intersect(region: Rectangle, bounds: Rectangle): Rectangle? {
        if (region.width <= 0 || region.height <= 0 || bounds.width <= 0 || bounds.height <= 0) return null
        val left = maxOf(region.x.toLong(), bounds.x.toLong())
        val top = maxOf(region.y.toLong(), bounds.y.toLong())
        val right = minOf(region.x.toLong() + region.width.toLong(), bounds.x.toLong() + bounds.width.toLong())
        val bottom = minOf(region.y.toLong() + region.height.toLong(), bounds.y.toLong() + bounds.height.toLong())
        if (right <= left || bottom <= top) return null
        return Rectangle(left.toInt(), top.toInt(), (right - left).toInt(), (bottom - top).toInt())
    }

    private fun floorDiv(value: Long, divisor: Long): Long =
        value / divisor - if (value % divisor != 0L && value < 0L) 1L else 0L

    private fun ceilDiv(value: Long, divisor: Long): Long = -floorDiv(-value, divisor)
}
