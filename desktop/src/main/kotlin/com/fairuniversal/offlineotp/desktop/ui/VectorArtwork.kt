package com.fairuniversal.offlineotp.desktop.ui

import com.fairuniversal.offlineotp.ui.portable.PortableGradientStop
import com.fairuniversal.offlineotp.ui.portable.PortableLineCap
import com.fairuniversal.offlineotp.ui.portable.PortableLineJoin
import com.fairuniversal.offlineotp.ui.portable.PortablePathOp
import com.fairuniversal.offlineotp.ui.portable.PortableVectorBrush
import com.fairuniversal.offlineotp.ui.portable.PortableVectorDocument
import com.fairuniversal.offlineotp.ui.portable.PortableVectorNode
import java.awt.BasicStroke
import java.awt.Color
import java.awt.Graphics2D
import java.awt.LinearGradientPaint
import java.awt.Paint
import java.awt.RadialGradientPaint
import java.awt.RenderingHints
import java.awt.geom.AffineTransform
import java.awt.geom.Path2D
import java.awt.geom.Point2D
import java.awt.image.BufferedImage
import java.io.InputStream

/**
 * Rasterises the app's bundled Android vector drawables with Java2D.
 *
 * The parsing is not this file's: `PortableVectorDocument` in `:ui-contract` reads the XML and the
 * `pathData`, bounds the document (256 KiB, depth 16, 16 384 path operations) and hands back a
 * toolkit-free model. It used to be parsed here too, by a second XML parser with no bounds at all —
 * the same 466 bundled marks read by two readers, one of which could not say no to anything. What is
 * left here is the part that genuinely differs per build: Java2D drawing rather than a Compose
 * canvas or Android's own `VectorDrawable` rasteriser.
 *
 * Only bundled artwork is parsed, which is why no load path here takes a user's file.
 */
internal class VectorArtwork private constructor(private val document: PortableVectorDocument) {

    /** Rasterizes the artwork into a transparent [width] x [height] image, aspect-fit and centered. */
    fun render(width: Int, height: Int): BufferedImage {
        val image = BufferedImage(maxOf(width, 1), maxOf(height, 1), BufferedImage.TYPE_INT_ARGB)
        val g = image.createGraphics()
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
            g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY)
            g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE)
            val viewportWidth = document.viewportWidth
            val viewportHeight = document.viewportHeight
            if (viewportWidth > 0f && viewportHeight > 0f) {
                val scale = minOf(image.width / viewportWidth, image.height / viewportHeight)
                g.translate((image.width - viewportWidth * scale) / 2.0, (image.height - viewportHeight * scale) / 2.0)
                g.scale(scale.toDouble(), scale.toDouble())
            }
            paint(g, document.nodes)
        } finally {
            g.dispose()
        }
        return image
    }

    private fun paint(g: Graphics2D, children: List<PortableVectorNode>) {
        for (node in children) when (node) {
            is PortableVectorNode.Group -> {
                val saved = g.transform
                g.transform(node.transform())
                val clip = node.clipPaths
                    .map { VectorPaths.of(it, evenOdd = false) }
                    .reduceOrNull { combined, next -> combined.apply { append(next, false) } }
                if (clip != null) g.clip(clip)
                paint(g, node.children)
                g.transform = saved
            }
            is PortableVectorNode.Shape -> {
                if (node.ops.isEmpty()) continue
                val path = VectorPaths.of(node.ops, node.evenOdd)
                node.fill?.let { brush ->
                    g.paint = brush.paint(node.fillAlpha)
                    g.fill(path)
                }
                node.stroke?.let { brush ->
                    if (node.strokeWidth > 0f) {
                        g.paint = brush.paint(node.strokeAlpha)
                        g.stroke = BasicStroke(
                            node.strokeWidth,
                            when (node.lineCap) {
                                PortableLineCap.ROUND -> BasicStroke.CAP_ROUND
                                PortableLineCap.SQUARE -> BasicStroke.CAP_SQUARE
                                PortableLineCap.BUTT -> BasicStroke.CAP_BUTT
                            },
                            when (node.lineJoin) {
                                PortableLineJoin.ROUND -> BasicStroke.JOIN_ROUND
                                PortableLineJoin.BEVEL -> BasicStroke.JOIN_BEVEL
                                PortableLineJoin.MITER -> BasicStroke.JOIN_MITER
                            }
                        )
                        g.draw(path)
                    }
                }
            }
        }
    }

    /**
     * Android's `VGroup` composition: move by pivot + translate, rotate, scale, then move back by the
     * pivot. The shared model carries the six numbers; the transform is this build's to compose.
     */
    private fun PortableVectorNode.Group.transform(): AffineTransform {
        val transform = AffineTransform()
        transform.translate((pivotX + translateX).toDouble(), (pivotY + translateY).toDouble())
        if (rotation != 0f) transform.rotate(Math.toRadians(rotation.toDouble()))
        transform.scale(scaleX.toDouble(), scaleY.toDouble())
        transform.translate(-pivotX.toDouble(), -pivotY.toDouble())
        return transform
    }

    private fun PortableVectorBrush.paint(alpha: Float): Paint = when (this) {
        is PortableVectorBrush.Solid -> color(argb).withAlpha(alpha)
        is PortableVectorBrush.LinearGradient -> gradient(stops, alpha) { fractions, colors ->
            LinearGradientPaint(
                Point2D.Float(startX, startY), Point2D.Float(endX, endY), fractions, colors
            )
        }
        is PortableVectorBrush.RadialGradient -> gradient(stops, alpha) { fractions, colors ->
            RadialGradientPaint(Point2D.Float(centerX, centerY), radius, fractions, colors)
        }
    }

    /**
     * Java2D wants at least two stops and strictly increasing offsets; Android tolerates both, so a
     * mark that leans on either degrades to its last colour here instead of throwing.
     */
    private inline fun gradient(
        stops: List<PortableGradientStop>,
        alpha: Float,
        build: (FloatArray, Array<Color>) -> Paint
    ): Paint {
        val fractions = ArrayList<Float>()
        val colors = ArrayList<Color>()
        for (stop in stops.sortedBy { it.offset }) {
            val fraction = stop.offset.coerceIn(0f, 1f)
            if (fractions.isNotEmpty() && fraction <= fractions.last()) continue
            fractions.add(fraction)
            colors.add(color(stop.argb).withAlpha(alpha))
        }
        if (colors.size < 2) return colors.lastOrNull() ?: Color(0, 0, 0, 0)
        return try {
            build(fractions.toFloatArray(), colors.toTypedArray())
        } catch (invalid: IllegalArgumentException) {
            colors.last()
        }
    }

    companion object {
        /** Parses [input] as one of the app's bundled `<vector>` documents; null when it is not one. */
        fun parse(input: InputStream): VectorArtwork? =
            parse(input.readBytes().decodeToString())

        /** Parses [xml]; the shared reader decides what a usable document is. */
        fun parse(xml: String): VectorArtwork? =
            PortableVectorDocument.parse(xml)?.let(::VectorArtwork)

        /** Convenience for the loader: rasterize [input] at [size] x [size] or return null. */
        fun render(input: InputStream, size: Int): BufferedImage? = parse(input)?.render(size, size)
    }
}

/** ARGB (`#AARRGGBB`, as the shared model stores it) to a Java2D colour. */
private fun color(argb: Long): Color = Color(
    ((argb shr 16) and 0xFF).toInt(),
    ((argb shr 8) and 0xFF).toInt(),
    (argb and 0xFF).toInt(),
    ((argb shr 24) and 0xFF).toInt()
)

private fun Color.withAlpha(alpha: Float): Color {
    val scaled = (this.alpha * alpha.coerceIn(0f, 1f)).toInt().coerceIn(0, 255)
    return Color(red, green, blue, scaled)
}

/**
 * The shared path model as a Java2D path, so the desktop draws the operations `:ui-contract` read.
 *
 * Public to the module because the desktop's own tests assert the reader's arc and shorthand
 * handling through it rather than through a second parser.
 */
internal object VectorPaths {
    fun of(ops: List<PortablePathOp>, evenOdd: Boolean): Path2D {
        val path = Path2D.Double(if (evenOdd) Path2D.WIND_EVEN_ODD else Path2D.WIND_NON_ZERO)
        for (op in ops) when (op) {
            is PortablePathOp.MoveTo -> path.moveTo(op.x.toDouble(), op.y.toDouble())
            is PortablePathOp.LineTo -> path.lineTo(op.x.toDouble(), op.y.toDouble())
            is PortablePathOp.QuadTo -> path.quadTo(
                op.x1.toDouble(), op.y1.toDouble(), op.x2.toDouble(), op.y2.toDouble()
            )
            is PortablePathOp.CubicTo -> path.curveTo(
                op.x1.toDouble(), op.y1.toDouble(), op.x2.toDouble(), op.y2.toDouble(),
                op.x3.toDouble(), op.y3.toDouble()
            )
            PortablePathOp.Close -> path.closePath()
        }
        return path
    }
}
