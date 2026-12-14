package com.fairuniversal.offlineotp.desktop.control

import com.fairuniversal.offlineotp.Utilities.BoundedInputReader
import com.fairuniversal.offlineotp.Utilities.InputPolicy
import com.fairuniversal.offlineotp.Utilities.JvmOperationLock
import com.fairuniversal.offlineotp.domain.OperationHandoff
import com.fairuniversal.offlineotp.desktop.qr.ZxingQrDecoder
import java.io.File
import java.util.concurrent.Executor

/** Worker-only image reading, with secret result ownership until explicit UI consumption. */
class DesktopQrImageRead(
    private val worker: Executor,
    private val dispatch: (Runnable) -> Unit,
    private val changed: () -> Unit,
    private val decode: (File) -> String? = ::readImage
) {
    private class Decoded(val text: String?) {
        override fun toString() = "DecodedQr(redacted)"
    }
    private class Work {
        private val handoff = OperationHandoff<Unit, Decoded>(Unit, JvmOperationLock(), wipe = {})
        fun start() = handoff.take() != null
        fun active() = !handoff.isCanceled()
        fun offer(value: String?) = handoff.offer(Decoded(value))
        fun take(): String? = handoff.takeResult()?.text
        fun cancel() { handoff.cancel() }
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
    fun submitCapture(active: () -> Boolean, capture: (permitted: () -> Boolean) -> String?): Boolean {
        if (preparing) return false
        preparing = true
        try {
            fun authorized() = try { active() } catch (_: Exception) { false }
            if (closed || busy || !authorized() || closed || busy) return false
            clear()
            if (closed || busy || !authorized() || closed || busy) return false
            val task = Work(); work = task; busy = true; changed()
            try {
                worker.execute {
                    if (!task.start() || !task.active()) return@execute
                    val decoded = try { capture { task.active() }?.takeIf { it.isNotBlank() && it.length <= InputPolicy.MAX_URI_CHARS } }
                        catch (_: Exception) { null }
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
