package com.fairuniversal.offlineotp.desktop.qr

import java.awt.Rectangle
import java.awt.image.BufferedImage
import java.util.concurrent.atomic.AtomicBoolean

/** The result of one selector session. A captured bitmap is owned by the recipient. */
sealed interface ScreenRegionCaptureResult {
    class Captured(val image: BufferedImage) : ScreenRegionCaptureResult {
        override fun toString(): String = "ScreenRegionCaptureResult.Captured(redacted)"
    }
    object Cancelled : ScreenRegionCaptureResult
    object Failed : ScreenRegionCaptureResult
}

/** A native selector can be dismissed without delivering a late region callback. */
interface ScreenRegionSelector {
    fun close()
}

/**
 * Owns one full-screen snapshot and its selector. Only the selected, bounded crop is delivered.
 * Cancellation invalidates the callback generation and releases an unused snapshot; a running
 * decoder releases its own bitmap when it finishes.
 */
class ScreenRegionCaptureSession(
    private val capture: (Rectangle) -> BufferedImage?,
    private val selectorFactory: (Rectangle, BufferedImage, (Rectangle?) -> Unit) -> ScreenRegionSelector,
    private val beforeCapture: () -> Unit = {},
    private val afterCapture: () -> Unit = {}
) {
    /** A late callback and cancellation can both try to release the same snapshot. */
    private class SnapshotOwnership(val image: BufferedImage) {
        private val released = AtomicBoolean(false)
        fun release() {
            if (released.compareAndSet(false, true)) image.flush()
        }
    }

    private var selector: ScreenRegionSelector? = null
    private var pendingSnapshot: SnapshotOwnership? = null
    private var generation = 0L
    private var closed = false

    /** Start one capture. False means this session was not admitted; otherwise one result is delivered. */
    fun start(bounds: Rectangle, active: () -> Boolean, onResult: (ScreenRegionCaptureResult) -> Unit): Boolean {
        if (closed || selector != null || pendingSnapshot != null || !authorized(active)) return false
        val ticket = ++generation
        try {
            beforeCapture()
        } catch (_: Exception) {
            try { afterCapture() } catch (_: Exception) { }
            onResult(ScreenRegionCaptureResult.Failed)
            return true
        }
        val captured = try {
            capture(bounds)
        } catch (_: Exception) {
            null
        } finally {
            try { afterCapture() } catch (_: Exception) { }
        }
        if (ticket != generation || closed || !authorized(active)) {
            captured?.flush()
            return false
        }
        if (captured == null) {
            onResult(ScreenRegionCaptureResult.Failed)
            return true
        }

        val ownership = SnapshotOwnership(captured)
        pendingSnapshot = ownership
        fun releaseSnapshot() {
            ownership.release()
            if (pendingSnapshot === ownership) pendingSnapshot = null
        }
        var finished = false
        fun finish(region: Rectangle?) {
            if (finished || ticket != generation || closed) {
                releaseSnapshot()
                return
            }
            finished = true
            val activeSelector = selector
            selector = null
            try { activeSelector?.close() } catch (_: Exception) { }
            // Closing a selector may itself invoke a callback or cancellation. Never deliver after
            // either one has retired this capture generation.
            if (ticket != generation || closed) {
                releaseSnapshot()
                return
            }
            val authorized = authorized(active)
            val cropped = try {
                if (region == null || !authorized) null else ScreenRegionQrCapture.crop(
                    captured, region, Rectangle(0, 0, bounds.width, bounds.height))
            } catch (_: Exception) {
                null
            }
            releaseSnapshot()
            when {
                region == null || !authorized -> onResult(ScreenRegionCaptureResult.Cancelled)
                cropped == null -> onResult(ScreenRegionCaptureResult.Failed)
                else -> onResult(ScreenRegionCaptureResult.Captured(cropped))
            }
        }

        val created = try {
            selectorFactory(bounds, captured, ::finish)
        } catch (_: Exception) {
            releaseSnapshot()
            if (!finished && ticket == generation && !closed) {
                onResult(ScreenRegionCaptureResult.Failed)
            }
            return true
        }
        if (finished || ticket != generation || closed) {
            try { created.close() } catch (_: Exception) { }
            releaseSnapshot()
        } else selector = created
        return true
    }

    /** Dismiss the active selector without producing a result. Safe to call repeatedly. */
    fun cancel() {
        if (closed) return
        generation++
        val activeSelector = selector
        val ownership = pendingSnapshot
        selector = null
        pendingSnapshot = null
        try {
            activeSelector?.close()
        } catch (_: Exception) {
        } finally {
            ownership?.release()
        }
    }

    fun close() {
        if (closed) return
        cancel()
        closed = true
    }

    private fun authorized(active: () -> Boolean): Boolean = try { active() } catch (_: Exception) { false }
}
