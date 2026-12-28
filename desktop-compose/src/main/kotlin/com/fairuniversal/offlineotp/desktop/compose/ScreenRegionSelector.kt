package com.fairuniversal.offlineotp.desktop.compose

import com.fairuniversal.offlineotp.desktop.qr.ScreenRegionCaptureSession
import com.fairuniversal.offlineotp.desktop.qr.ScreenRegionOverlay
import com.fairuniversal.offlineotp.desktop.qr.ScreenRegionQrCapture
import com.fairuniversal.offlineotp.desktop.qr.ScreenRegionSelector
import java.awt.Canvas
import java.awt.Color
import java.awt.Cursor
import java.awt.EventQueue
import java.awt.Frame
import java.awt.Graphics
import java.awt.Graphics2D
import java.awt.GraphicsConfiguration
import java.awt.Point
import java.awt.Rectangle
import java.awt.Toolkit
import java.awt.Window
import java.awt.event.KeyAdapter
import java.awt.event.KeyEvent
import java.awt.event.MouseAdapter
import java.awt.event.MouseEvent
import java.awt.event.WindowAdapter
import java.awt.event.WindowEvent
import java.awt.image.BufferedImage

/** Hide the app and its owned dialogs only for the snapshot; restore their exact visibility after. */
internal class WindowVisibilityGuard(private val root: Window) {
    private var hidden: List<Pair<Window, Boolean>> = emptyList()

    fun hide() {
        restore()
        val windows = mutableListOf<Window>()
        collect(root, windows)
        hidden = windows.map { it to it.isVisible }
        windows.forEach { if (it.isVisible) it.isVisible = false }
        // The Robot grab runs right after this on the same thread. Composited desktops (Windows
        // DWM, macOS, GNOME/Mutter) retire the hidden windows on their own frame clock, so an
        // immediate capture could still bake the app's own dialog into the snapshot — exactly the
        // "screenshot isn't working" report. Flush pending paints and give the compositor one
        // bounded beat to drop them before the caller grabs pixels.
        runCatching { Toolkit.getDefaultToolkit().sync() }
        try { Thread.sleep(SETTLE_MILLIS) } catch (_: InterruptedException) { Thread.currentThread().interrupt() }
    }

    fun restore() {
        val previous = hidden
        hidden = emptyList()
        previous.forEach { (window, visible) ->
            if (window.isDisplayable() && window.isVisible != visible) window.isVisible = visible
        }
    }

    private fun collect(window: Window, output: MutableList<Window>) {
        output += window
        window.ownedWindows.forEach { collect(it, output) }
    }

    private companion object {
        /** Bounded compositor settle; long enough to retire the hidden windows, short enough to feel instant. */
        const val SETTLE_MILLIS = 200L
    }
}

/**
 * A lightweight AWT selector over the captured snapshot. No Swing component or second Compose
 * application window is introduced; the snapshot is disposed by [ScreenRegionCaptureSession] after selection.
 *
 * The window opens immediately and the pointer works from the first frame. The snapshot is fitted
 * and dimmed once, on a worker thread, into the layers [ScreenRegionOverlay] paints; every paint is
 * then a 1:1 blit inside the repaint clip, and a drag repaints only the union of the old and the new
 * rectangle. That ordering matters: painting the scaled, dimmed snapshot per frame made each drag
 * frame take seconds on a large or remote desktop, which left the window showing a rolling grey band
 * with no rectangle following the pointer — reported as "the drag does nothing, then it crashes".
 * Until the layers land the window already shows the instructions, and if they cannot be built at
 * all (a snapshot too large for the surface) the selection still draws, crops and decodes.
 */
internal class AwtScreenRegionSelector(
    bounds: Rectangle,
    private val snapshot: BufferedImage,
    private val onRegion: (Rectangle?) -> Unit
) : ScreenRegionSelector {
    private val frame = Frame(FRAME_TITLE)
    private val canvas = object : Canvas() {
        override fun paint(graphics: Graphics) = draw(graphics)
        override fun update(graphics: Graphics) = paint(graphics)
    }
    private var anchor: Point? = null
    private var selection: Rectangle? = null
    private var overlay: ScreenRegionOverlay? = null

    /** False until the first, cheap paint has put the instructions on screen. */
    private var showSnapshot = false
    @Volatile private var closed = false

    init {
        frame.bounds = bounds
        frame.isUndecorated = true
        frame.isResizable = false
        frame.isAlwaysOnTop = true
        frame.background = Color.BLACK
        frame.layout = null
        canvas.bounds = Rectangle(0, 0, bounds.width, bounds.height)
        canvas.cursor = Cursor.getPredefinedCursor(Cursor.CROSSHAIR_CURSOR)
        canvas.isFocusable = true
        frame.add(canvas)

        val mouse = object : MouseAdapter() {
            override fun mousePressed(event: MouseEvent) {
                if (closed) return
                if (event.button == MouseEvent.BUTTON3) {
                    // An undecorated full-screen window has no close button, so the mouse needs its
                    // own way out even when the key focus was never granted.
                    finish(null)
                    return
                }
                // Only the primary button draws; anything else leaves the anchor unset and is
                // ignored by the drag and release arms below.
                if (event.button != MouseEvent.BUTTON1) return
                anchor = event.point
                changeSelection(null)
                canvas.requestFocusInWindow()
            }
            override fun mouseDragged(event: MouseEvent) {
                if (closed) return
                val start = anchor ?: return
                changeSelection(ScreenRegionQrCapture.normalize(start, event.point, displayBounds()))
            }
            override fun mouseReleased(event: MouseEvent) {
                if (closed) return
                val start = anchor ?: return
                anchor = null
                val region = ScreenRegionQrCapture.normalize(start, event.point, displayBounds())
                if (region == null) {
                    // A click or a sub-pixel jitter never drew a visible rectangle; ending the
                    // session here looked like a dead drag. Keep the selector open so the drag can
                    // be retried — Esc (or the window close) remains the way to cancel.
                    changeSelection(null)
                    return
                }
                // A release that drew a rectangle ends this one-shot selector with that rectangle.
                finish(region)
            }
        }
        canvas.addMouseListener(mouse)
        canvas.addMouseMotionListener(mouse)
        // The same handlers on the window: a platform that hands the press to the heavyweight
        // frame instead of its canvas child still draws the rectangle, at the same coordinates the
        // canvas would have reported (the canvas sits at the frame's origin).
        frame.addMouseListener(mouse)
        frame.addMouseMotionListener(mouse)

        val keys = object : KeyAdapter() {
            override fun keyPressed(event: KeyEvent) {
                when (event.keyCode) {
                    KeyEvent.VK_ESCAPE -> finish(null)
                    // Enter captures only a drawn rectangle; with none, the selector stays open
                    // instead of silently cancelling the whole capture.
                    KeyEvent.VK_ENTER -> selection?.let(::finish)
                }
            }
        }
        canvas.addKeyListener(keys)
        frame.addKeyListener(keys)
        frame.addWindowListener(object : WindowAdapter() {
            override fun windowClosing(event: WindowEvent) { finish(null) }
        })

        frame.isVisible = true
        frame.toFront()
        EventQueue.invokeLater {
            if (!closed) runCatching {
                frame.requestFocus()
                canvas.requestFocusInWindow()
            }
        }
        // One cheap paint first — the instructions and nothing else — so the selector is readable
        // while a whole-screen blit is still the next thing the event thread has to do.
        EventQueue.invokeLater {
            if (!closed) {
                showSnapshot = true
                canvas.repaint()
            }
        }
        // Read on the event thread; the worker only needs the surface the layers are built for.
        buildOverlay(bounds, try { frame.graphicsConfiguration } catch (_: Exception) { null })
    }

    override fun close() {
        if (closed) return
        closed = true
        anchor = null
        selection = null
        val layers = overlay
        overlay = null
        frame.isVisible = false
        frame.dispose()
        layers?.discard()
    }

    private fun displayBounds() = Rectangle(0, 0, canvas.width, canvas.height)

    /**
     * Fit the snapshot once, off the event thread, so neither the first paint nor a drag pays for
     * scaling the whole screen. The window is already usable meanwhile: the instructions are its
     * own paint, and the pointer does not wait for the layers.
     */
    private fun buildOverlay(bounds: Rectangle, configuration: GraphicsConfiguration?) {
        val thread = Thread({
            val built = try {
                ScreenRegionOverlay(snapshot, HINTS, bounds.width, bounds.height, configuration)
            } catch (_: Throwable) {
                // Out of memory on a very large desktop, or a refused surface: the instructions and
                // the rectangle stay, and the crop below still comes from the snapshot itself.
                null
            } ?: return@Thread
            EventQueue.invokeLater {
                if (closed) built.discard() else {
                    overlay = built
                    canvas.repaint()
                }
            }
        }, "OfflineOTP QR capture overlay")
        thread.isDaemon = true
        thread.start()
    }

    /** Move the rectangle and repaint only the pixels the old and the new one can touch. */
    private fun changeSelection(next: Rectangle?) {
        val previous = selection
        if (previous == next) return
        selection = next
        val dirty = ScreenRegionOverlay.dirtyArea(previous, next, displayBounds()) ?: return
        canvas.repaint(dirty.x, dirty.y, dirty.width, dirty.height)
    }

    private fun finish(region: Rectangle?) {
        if (closed) return
        closed = true
        anchor = null
        selection = null
        val layers = overlay
        overlay = null
        frame.isVisible = false
        frame.dispose()
        layers?.discard()
        onRegion(region)
    }

    private fun draw(graphics: Graphics) {
        val layered = (graphics as? Graphics2D)?.create() as? Graphics2D ?: return
        try {
            val ready = overlay
            if (ready != null) {
                ready.paint(layered, selection)
            } else {
                // The layers are still being fitted, or could not be fitted at all: show the
                // snapshot itself at 1:1 — no scaling, no compositing — so the screen is on view
                // from the first frame instead of arriving after the whole capture is recomposited.
                val area = layered.clipBounds ?: Rectangle(0, 0, canvas.width, canvas.height)
                layered.color = Color.BLACK
                layered.fillRect(area.x, area.y, area.width, area.height)
                if (showSnapshot) layered.drawImage(snapshot, 0, 0, null)
                ScreenRegionOverlay.paintChrome(layered, selection, HINTS)
            }
        } catch (_: Exception) {
            // A paint that throws would leave the selector half drawn and read as a freeze. The
            // next repaint is allowed to try again instead of the window being torn down by it.
        } finally {
            layered.dispose()
        }
    }

    private companion object {
        const val FRAME_TITLE = "OfflineOTP QR capture"

        /** The selector's instructions, in the words this surface has always used. */
        val HINTS = listOf(
            "Drag around the QR code; release to capture. Esc cancels.",
            "Enter captures the current rectangle."
        )
    }
}
