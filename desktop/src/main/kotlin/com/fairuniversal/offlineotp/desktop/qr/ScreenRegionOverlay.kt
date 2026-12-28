package com.fairuniversal.offlineotp.desktop.qr

import java.awt.BasicStroke
import java.awt.Color
import java.awt.Font
import java.awt.Graphics2D
import java.awt.GraphicsConfiguration
import java.awt.Rectangle
import java.awt.RenderingHints
import java.awt.Transparency
import java.awt.image.BufferedImage

/**
 * The selector's pixels, without the selector's window.
 *
 * Everything here is plain Java2D, so it runs — and is tested — under `java.awt.headless=true`; the
 * AWT frame that shows it stays in the host. The rule this class exists to keep is *one compositing
 * pass*: the snapshot is fitted and dimmed once, into two accelerated layers, when the overlay
 * opens. A repaint then blits one layer 1:1 inside the repaint clip, and a drag repaints only the
 * union of the old and the new rectangle ([dirtyArea]).
 *
 * The first draft instead re-scaled *and* re-dimmed the whole snapshot inside every `paint`. On a
 * large or remote desktop one such frame takes seconds: the window arrived as a rolling grey band,
 * the instructions only landed once the snapshot had finished blitting, the rectangle could never
 * keep up with the pointer, and the window looked crashed while the event queue filled with drags.
 *
 * @param lines the selector's instructions; the host owns the wording, this class only draws it.
 */
class ScreenRegionOverlay(
    source: BufferedImage,
    private val lines: List<String>,
    displayWidth: Int,
    displayHeight: Int,
    configuration: GraphicsConfiguration? = null
) {
    private val width: Int = displayWidth.coerceAtLeast(1)
    private val height: Int = displayHeight.coerceAtLeast(1)

    /** The display area the selector reports its rectangles in. */
    val bounds: Rectangle = Rectangle(0, 0, width, height)

    /** The snapshot fitted to the selector's window, undimmed: what a selection shows. */
    val bright: BufferedImage = compatible(width, height, configuration)

    /** [bright] under the reading dim: everything outside the selection. */
    val dimmed: BufferedImage = compatible(width, height, configuration)

    init {
        val brightGraphics = bright.createGraphics()
        try {
            brightGraphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                RenderingHints.VALUE_INTERPOLATION_BILINEAR)
            brightGraphics.setRenderingHint(RenderingHints.KEY_RENDERING,
                RenderingHints.VALUE_RENDER_SPEED)
            brightGraphics.drawImage(source, 0, 0, width, height, null)
        } finally {
            brightGraphics.dispose()
        }
        val dimGraphics = dimmed.createGraphics()
        try {
            dimGraphics.drawImage(bright, 0, 0, null)
            dimGraphics.color = DIMMER
            dimGraphics.fillRect(0, 0, width, height)
        } finally {
            dimGraphics.dispose()
        }
    }

    /**
     * Paint inside the caller's clip only. That clip is what makes a drag cheap: the window asks for
     * just the pixels [dirtyArea] named, so a pointer move costs the rectangle, not the screen.
     */
    fun paint(graphics: Graphics2D, selection: Rectangle?) {
        val area = graphics.clipBounds ?: bounds
        graphics.color = Color.BLACK
        graphics.fillRect(area.x, area.y, area.width, area.height)
        graphics.drawImage(dimmed, 0, 0, null)
        if (selection != null) {
            val shown = selection.intersection(bounds)
            if (!shown.isEmpty) {
                val previousClip = graphics.clip
                graphics.clipRect(shown.x, shown.y, shown.width, shown.height)
                graphics.drawImage(bright, 0, 0, null)
                graphics.clip = previousClip
            }
        }
        paintChrome(graphics, selection, lines)
    }

    /** Release both layers. Only call this once the window can no longer paint them. */
    fun discard() {
        bright.flush()
        dimmed.flush()
    }

    companion object {
        /** Drawn over everything outside the selection: the QR stays readable, the rest recedes. */
        val DIMMER: Color = Color(0, 0, 0, 150)

        /** Behind the instructions and the size readout, so both read over any content. */
        private val BANNER: Color = Color(0, 0, 0, 190)

        private val LABEL_FONT: Font = Font(Font.SANS_SERIF, Font.PLAIN, 14)

        private const val BORDER_WIDTH = 2
        private const val INSET = 12
        private const val GAP = 8

        /**
         * The pixels a change from [previous] to [next] can touch, or null when nothing moves.
         * Both rectangles are grown by the border and the readout that hang off them, then clamped
         * to the overlay: a pointer outside the window never asks for an unbounded repaint.
         */
        fun dirtyArea(previous: Rectangle?, next: Rectangle?, bounds: Rectangle): Rectangle? =
            listOfNotNull(previous, next)
                .map { outlined(it).intersection(bounds) }
                .filter { !it.isEmpty }
                .reduceOrNull { first, second -> first.union(second) }

        /**
         * The instructions and, while a rectangle is drawn, its border and size. Shared with the
         * window so the same words are on screen before the snapshot layers are ready.
         */
        fun paintChrome(graphics: Graphics2D, selection: Rectangle?, lines: List<String>) {
            graphics.font = LABEL_FONT
            val metrics = graphics.fontMetrics
            if (lines.isNotEmpty()) {
                val bannerWidth = lines.maxOf { metrics.stringWidth(it) } + INSET * 2
                val bannerHeight = metrics.height * lines.size + INSET
                graphics.color = BANNER
                graphics.fillRect(INSET, INSET, bannerWidth, bannerHeight)
                graphics.color = Color.WHITE
                lines.forEachIndexed { index, line ->
                    graphics.drawString(
                        line, INSET * 2, INSET * 2 + metrics.ascent + index * metrics.height
                    )
                }
            }
            if (selection == null) return
            graphics.color = Color.WHITE
            graphics.stroke = BasicStroke(BORDER_WIDTH.toFloat())
            graphics.drawRect(selection.x, selection.y, selection.width, selection.height)
            // The readout sits inside the rectangle, so it needs no extra repaint area of its own.
            val label = "${selection.width} × ${selection.height}"
            val labelWidth = metrics.stringWidth(label) + INSET
            val labelHeight = metrics.height + GAP / 2
            if (selection.width > labelWidth + GAP && selection.height > labelHeight + GAP) {
                val x = selection.x + GAP / 2
                val y = selection.y + selection.height - labelHeight - GAP / 2
                graphics.color = BANNER
                graphics.fillRect(x, y, labelWidth, labelHeight)
                graphics.color = Color.WHITE
                graphics.drawString(label, x + INSET / 2, y + metrics.ascent)
            }
        }

        private fun outlined(region: Rectangle): Rectangle {
            val touch = BORDER_WIDTH + 2
            return Rectangle(region.x - touch, region.y - touch,
                region.width + touch * 2, region.height + touch * 2)
        }

        private fun compatible(
            width: Int,
            height: Int,
            configuration: GraphicsConfiguration?
        ): BufferedImage = try {
            configuration?.createCompatibleImage(width, height, Transparency.OPAQUE)
                ?: BufferedImage(width, height, BufferedImage.TYPE_INT_RGB)
        } catch (_: Exception) {
            // A surface the graphics configuration refuses still gets a usable software raster.
            BufferedImage(width, height, BufferedImage.TYPE_INT_RGB)
        }
    }
}
