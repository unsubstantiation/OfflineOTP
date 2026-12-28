package com.fairuniversal.offlineotp.desktop.compose

import com.fairuniversal.offlineotp.desktop.qr.ScreenRegionCaptureSession
import com.fairuniversal.offlineotp.desktop.qr.ScreenRegionQrCapture
import com.fairuniversal.offlineotp.desktop.qr.ScreenRegionSelector
import java.awt.Canvas
import java.awt.Color
import java.awt.Cursor
import java.awt.EventQueue
import java.awt.Frame
import java.awt.Graphics
import java.awt.Graphics2D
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
 */
internal class AwtScreenRegionSelector(
    bounds: Rectangle,
    private val snapshot: BufferedImage,
    private val onRegion: (Rectangle?) -> Unit
) : ScreenRegionSelector {
    private val frame = Frame("OfflineOTP QR capture")
    private val canvas = object : Canvas() {
        override fun paint(graphics: Graphics) = draw(graphics)
        override fun update(graphics: Graphics) = paint(graphics)
    }
    private var anchor: Point? = null
    private var selection: Rectangle? = null
    private var finished = false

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
                if (finished) return
                anchor = event.point
                selection = null
                canvas.requestFocusInWindow()
                canvas.repaint()
            }
            override fun mouseDragged(event: MouseEvent) {
                val start = anchor ?: return
                selection = ScreenRegionQrCapture.normalize(start, event.point, displayBounds())
                canvas.repaint()
            }
            override fun mouseReleased(event: MouseEvent) {
                val start = anchor ?: return
                anchor = null
                val region = ScreenRegionQrCapture.normalize(start, event.point, displayBounds())
                if (region == null) {
                    // A click or a sub-pixel jitter never drew a visible rectangle; ending the
                    // session here looked like a dead drag. Keep the selector open so the drag can
                    // be retried — Esc (or the window close) remains the way to cancel.
                    selection = null
                    canvas.repaint()
                    return
                }
                // A release that drew a rectangle ends this one-shot selector with that rectangle.
                finish(region)
            }
        }
        canvas.addMouseListener(mouse)
        canvas.addMouseMotionListener(mouse)
        canvas.addKeyListener(object : KeyAdapter() {
            override fun keyPressed(event: KeyEvent) {
                when (event.keyCode) {
                    KeyEvent.VK_ESCAPE -> finish(null)
                    // Enter captures only a drawn rectangle; with none, the selector stays open
                    // instead of silently cancelling the whole capture.
                    KeyEvent.VK_ENTER -> selection?.let(::finish)
                }
            }
        })
        frame.addWindowListener(object : WindowAdapter() {
            override fun windowClosing(event: WindowEvent) { finish(null) }
        })
        frame.isVisible = true
        frame.toFront()
        EventQueue.invokeLater {
            if (!finished) canvas.requestFocusInWindow()
        }
        canvas.repaint()
    }

    override fun close() {
        if (finished) return
        finished = true
        frame.isVisible = false
        frame.dispose()
    }

    private fun displayBounds() = Rectangle(0, 0, canvas.width, canvas.height)

    private fun finish(region: Rectangle?) {
        if (finished) return
        finished = true
        anchor = null
        frame.isVisible = false
        frame.dispose()
        onRegion(region)
    }

    private fun draw(graphics: Graphics) {
        val g = graphics.create() as Graphics2D
        try {
            g.drawImage(snapshot, 0, 0, canvas.width, canvas.height, null)
            val selected = selection
            g.color = Color(0, 0, 0, 150)
            if (selected == null) {
                g.fillRect(0, 0, canvas.width, canvas.height)
            } else {
                g.fillRect(0, 0, canvas.width, selected.y)
                g.fillRect(0, selected.y + selected.height, canvas.width,
                    canvas.height - selected.y - selected.height)
                g.fillRect(0, selected.y, selected.x, selected.height)
                g.fillRect(selected.x + selected.width, selected.y,
                    canvas.width - selected.x - selected.width, selected.height)
            }
            if (selected != null) {
                g.color = Color.WHITE
                g.drawRect(selected.x, selected.y, selected.width, selected.height)
            }
            g.color = Color.WHITE
            g.drawString("Drag around the QR code; release to capture. Esc cancels.", 16, 28)
            g.drawString("Enter captures the current rectangle.", 16, 48)
        } finally {
            g.dispose()
        }
    }
}
