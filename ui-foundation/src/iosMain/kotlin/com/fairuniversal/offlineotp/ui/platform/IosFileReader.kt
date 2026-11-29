@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package com.fairuniversal.offlineotp.ui.platform

import com.fairuniversal.offlineotp.domain.EntryDocumentCodec
import com.fairuniversal.offlineotp.domain.FileReadDelivery
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.convert
import kotlinx.cinterop.usePinned
import platform.Foundation.*
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_main_queue
import platform.darwin.dispatch_queue_create
import platform.posix.EINTR
import platform.posix.O_RDONLY
import platform.posix.close
import platform.posix.errno
import platform.posix.open
import platform.posix.read

/** Main-thread owner; worker reads and security-scoped access are entirely Kotlin/Native.
 * Callback bytes are borrowed for the callback duration only and wiped immediately afterward.
 * Call cancel when the owning screen/session retires. Stale/replaced work never calls presentation.
 */
class IosFileReader {
    private class Work(maxBytes: Int, callback: (ByteArray?) -> Unit) {
        private val lock = NSLock()
        private val delivery = FileReadDelivery(maxBytes)
        private var callback: ((ByteArray?) -> Unit)? = callback
        fun active(): Boolean { lock.lock(); return try { delivery.active } finally { lock.unlock() } }
        fun offer(bytes: ByteArray?): Boolean { lock.lock(); return try { delivery.offer(bytes) } finally { lock.unlock() } }
        fun cancel() { lock.lock(); try { delivery.cancel(); callback = null } finally { lock.unlock() } }
        fun deliver() {
            lock.lock()
            val bytes: ByteArray?
            val consumer: ((ByteArray?) -> Unit)?
            try {
                if (!delivery.active) return
                consumer = callback; callback = null; bytes = delivery.take()
            } finally { lock.unlock() }
            try { consumer?.invoke(bytes) } finally { bytes?.fill(0) }
        }
    }
    private val worker = dispatch_queue_create("OfflineOTP.file-import", null)
    private var work: Work? = null
    fun cancel() { work?.cancel(); work = null }
    fun start(url: NSURL, maxBytes: Int, completion: (ByteArray?) -> Unit) {
        cancel()
        if (maxBytes !in 1..EntryDocumentCodec.MAX_BYTES) { completion(null); return }
        val task = Work(maxBytes, completion); work = task
        dispatch_async(worker) {
            if (!task.active()) return@dispatch_async
            val granted = url.startAccessingSecurityScopedResource()
            val bytes = try { boundedRead(url, maxBytes, task) }
                finally { if (granted) url.stopAccessingSecurityScopedResource() }
            if (!task.offer(bytes)) return@dispatch_async
            dispatch_async(dispatch_get_main_queue()) {
                if (work !== task) { task.cancel() } else { work = null; task.deliver() }
            }
        }
    }
    private fun boundedRead(url: NSURL, maxBytes: Int, task: Work): ByteArray? {
        val path = url.path ?: return null
        val fd = open(path, O_RDONLY)
        if (fd < 0) return null
        val storage = ByteArray(maxBytes + 1)
        try {
            var count = 0
            while (task.active()) {
                val size = minOf(64 * 1024, storage.size - count)
                val got = storage.usePinned { read(fd, it.addressOf(count), size.convert()).toInt() }
                if (got < 0) { if (errno == EINTR) continue else return null }
                if (got == 0) return if (count == 0) null else storage.copyOf(count)
                count += got
                if (count > maxBytes) return null
            }
            return null
        } finally { storage.fill(0); close(fd) }
    }
}
