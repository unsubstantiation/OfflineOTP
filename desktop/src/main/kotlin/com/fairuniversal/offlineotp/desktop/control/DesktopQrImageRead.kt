package com.fairuniversal.offlineotp.desktop.control

import com.fairuniversal.offlineotp.Utilities.BoundedInputReader
import com.fairuniversal.offlineotp.Utilities.InputPolicy
import com.fairuniversal.offlineotp.Utilities.JvmOperationLock
import com.fairuniversal.offlineotp.domain.OperationHandoff
import com.fairuniversal.offlineotp.desktop.qr.ZxingQrDecoder
import java.awt.image.BufferedImage
import java.io.File
import java.util.concurrent.Executor
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

/** Worker-only image reading, with secret result ownership until explicit UI consumption. */
class DesktopQrImageRead(
    private val worker: Executor,
    private val dispatch: (Runnable) -> Unit,
    private val changed: () -> Unit,
    private val decode: (File) -> String? = ::readImage,
    private val decodeImage: (BufferedImage) -> String? = { ZxingQrDecoder().decode(it) }
) {
    private class Decoded(val text: String?) {
        override fun toString() = "DecodedQr(redacted)"
    }
    private class Work(private val cleanupAction: () -> Unit) {
        private val handoff = OperationHandoff<Unit, Decoded>(Unit, JvmOperationLock(), wipe = {})
        private val state = AtomicInteger(NEW)
        private val cleaned = AtomicBoolean(false)

        /** Take the input once and mark the decoder as running before any image cleanup can race it. */
        fun start(): Boolean {
            if (handoff.take() == null) { cancel(); return false }
            if (!state.compareAndSet(NEW, RUNNING)) { cleanup(); return false }
            if (handoff.isCanceled()) {
                state.set(DONE)
                cleanup()
                return false
            }
            return true
        }
        fun active() = !handoff.isCanceled()
        fun offer(value: String?) = handoff.offer(Decoded(value))
        fun take(): String? = handoff.takeResult()?.text
        fun finish() {
            state.set(DONE)
            cleanup()
        }
        fun cancel() {
            handoff.cancel()
            // A running decoder owns cleanup until its finally block. A queued decoder is cleaned here.
            if (state.compareAndSet(NEW, CANCELED)) cleanup()
        }
        private fun cleanup() {
            if (cleaned.compareAndSet(false, true)) cleanupAction()
        }

        private companion object {
            const val NEW = 0
            const val RUNNING = 1
            const val DONE = 2
            const val CANCELED = 3
        }
    }
    private var work: Work? = null
    private var text: String? = null
    private var closed = false
    private var preparing = false
    var busy = false
        private set
    var failed = false
        private set
    val ready: Boolean get() = text != null

    fun clear() {
        work?.cancel(); work = null; text = null; busy = false; failed = false
        changed()
    }
    fun close() { closed = true; clear() }
    fun take(): String? = text.also { text = null; changed() }

    fun submit(file: File, active: () -> Boolean): Boolean = submitCapture(active) { decode(file) }

    /** Shared worker/result ownership for file decoding and native camera capture. */
    fun submitCapture(active: () -> Boolean, capture: (permitted: () -> Boolean) -> String?): Boolean =
        submit(active, capture) {}

    /**
     * Decode a locally captured bitmap without a temporary file. The bitmap is released exactly once,
     * including when cancellation wins before the worker starts or the session is closed mid-decode.
     */
    fun submitImage(image: BufferedImage, active: () -> Boolean): Boolean {
        val cleaned = AtomicBoolean(false)
        val cleanupAction: () -> Unit = {
            if (cleaned.compareAndSet(false, true)) image.flush()
        }
        val accepted = submit(active, { permitted ->
            if (!permitted()) null else decodeImage(image)
        }, cleanupAction)
        if (!accepted) cleanupAction()
        return accepted
    }

    private fun submit(
        active: () -> Boolean,
        capture: (permitted: () -> Boolean) -> String?,
        cleanup: () -> Unit
    ): Boolean {
        if (preparing) return false
        preparing = true
        try {
            fun authorized() = try { active() } catch (_: Exception) { false }
            if (closed || busy || !authorized() || closed || busy) return false
            clear()
            if (closed || busy || !authorized() || closed || busy) return false
            val task = Work(cleanup); work = task; busy = true; changed()
            try {
                worker.execute {
                    if (!task.start()) return@execute
                    if (!task.active()) { task.finish(); return@execute }
                    val decoded = try {
                        capture { task.active() }?.takeIf { it.isNotBlank() && it.length <= InputPolicy.MAX_URI_CHARS }
                    } catch (_: Exception) {
                        null
                    } finally {
                        // This also releases a bitmap when authorization is revoked during decoding.
                        task.finish()
                    }
                    if (!task.offer(decoded)) return@execute
                    try { dispatch(Runnable {
                        if (closed || work !== task) { task.cancel(); return@Runnable }
                        val allowed = authorized()
                        // Native authority checks can synchronously retire or replace the task.
                        if (closed || work !== task) { task.cancel(); return@Runnable }
                        if (!allowed) { task.cancel(); clear(); return@Runnable }
                        work = null; busy = false; text = task.take(); failed = text == null; changed()
                    }) } catch (_: Exception) { task.cancel() }
                }
            } catch (_: Exception) {
                task.cancel()
                if (work === task) { work = null; busy = false; failed = true; changed() }
            }
            return true
        } finally { preparing = false }
    }

    companion object {
        private fun readImage(file: File): String? {
            val bytes = file.inputStream().use { BoundedInputReader.read(it, BoundedInputReader.MAX_DOCUMENT_BYTES) }
            return try { ZxingQrDecoder().decode(bytes) } finally { bytes.fill(0) }
        }
    }
}
