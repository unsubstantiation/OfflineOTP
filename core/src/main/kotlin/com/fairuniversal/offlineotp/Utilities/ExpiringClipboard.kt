package com.fairuniversal.offlineotp.Utilities

/**
 * UI-thread clipboard lease. Clearing is best effort and never erases a different current value.
 *
 * Shared by both JVM hosts. The desktop has always used this lease; the phone used to write a clip
 * and forget it, leaving a copied password, code or key on a clipboard that other apps can read
 * until the user copied something else or rebooted. The rule is one rule — [DEFAULT_TIMEOUT_MILLIS]
 * after the copy, clear only when the clipboard still holds exactly what this app put there, and
 * drop the reference either way — so it lives here rather than in a host.
 *
 * What it cannot promise, and does not claim in a host string: the platform may refuse a clipboard
 * write from a background app (Android 10+), the OS clipboard may be unavailable, and the user may
 * have replaced the clip with something that happens to be identical. The expiry callback is only
 * ever a best-effort scrub of this app's own value.
 */
class ExpiringClipboard(
    private val scheduler: ScreenTimerController.Scheduler,
    private val clipboard: Port,
    private val timeoutMillis: Long = DEFAULT_TIMEOUT_MILLIS
) : AutoCloseable {
    interface Port {
        fun read(): String?
        fun write(text: String)
        /**
         * Remove this app's clip. The default writes an empty string, which is how the desktop
         * clears; a platform with a dedicated clear (`ClipboardManager.clearPrimaryClip`) overrides
         * it instead of leaving an empty clip behind.
         */
        fun clear() { write("") }
    }
    companion object {
        /**
         * Thirty seconds, stated once for every host that copies a secret: this is an alias of
         * `ClipboardPolicy.EXPIRY_MILLIS` in `:shared-domain`, the same bound the native pasteboard
         * bridges take from `ClipboardPolicy.EXPIRY_SECONDS`.
         */
        const val DEFAULT_TIMEOUT_MILLIS = com.fairuniversal.offlineotp.domain.ClipboardPolicy.EXPIRY_MILLIS
    }
    init { require(timeoutMillis > 0) }
    private var secret: String? = null
    private var expiry: Runnable? = null
    private var closed = false

    fun copy(text: String): Boolean {
        if (closed) return false
        try { clipboard.write(text) } catch (_: Exception) { return false }
        expiry?.let(scheduler::remove)
        secret = text
        val callback = object : Runnable {
            override fun run() {
                if (closed || expiry !== this) return
                expiry = null
                clearMatchingValue()
            }
        }
        expiry = callback
        try { scheduler.postDelayed(callback, timeoutMillis) } catch (_: Exception) {
            expiry = null
            clearMatchingValue()
            return false
        }
        return true
    }

    private fun clearMatchingValue() {
        val expected = secret ?: return
        secret = null
        try {
            if (clipboard.read() == expected) clipboard.clear()
        } catch (_: Exception) {
            // An unavailable OS clipboard cannot be reliably cleared. Drop our reference anyway.
        }
    }

    override fun close() {
        if (closed) return
        closed = true
        expiry?.let(scheduler::remove)
        expiry = null
        clearMatchingValue()
    }
}
