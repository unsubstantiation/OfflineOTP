package com.fairuniversal.offlineotp.Utilities

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.os.PersistableBundle
import com.fairuniversal.offlineotp.R

/**
 * The phone's binding for the shared [ExpiringClipboard] lease.
 *
 * The rule (expire after [ExpiringClipboard.DEFAULT_TIMEOUT_MILLIS], clear only when the clipboard
 * still holds this app's own value, drop the reference either way) is not restated here; this file
 * only supplies the platform: the existing main-loop [HandlerTimerScheduler] for the timer, and a
 * clipboard port that keeps marking clips sensitive.
 *
 * One lease per process, because the scrub has to outlive whichever activity made the copy. The
 * port is retargeted on every copy so a lease never keeps writing to a stale clipboard — that also
 * lets the sandbox checks drive more than one stub host in a single process.
 *
 * Best effort, as documented: Android 10+ may refuse a clipboard write from a background app, so
 * the expiry can fail. [ExpiringClipboard] drops its reference regardless, and no phone string
 * promises the clipboard will be cleared.
 */
internal object ClipboardLease {
    private var lease: ExpiringClipboard? = null
    private var port: AndroidPort? = null

    @Synchronized
    fun of(context: Context): ExpiringClipboard {
        // Method call, not the property syntax: it resolves on the real Java Context too.
        val app = context.getApplicationContext() ?: context
        val manager = app.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        port?.let { existing ->
            existing.retarget(app, manager)
            lease?.let { return it }
        }
        val created = AndroidPort(app, manager)
        val createdLease = ExpiringClipboard(HandlerTimerScheduler(), created)
        port = created
        lease = createdLease
        return createdLease
    }

    private class AndroidPort(private var context: Context,
                              private var clipboard: ClipboardManager) : ExpiringClipboard.Port {
        fun retarget(context: Context, clipboard: ClipboardManager) {
            this.context = context; this.clipboard = clipboard
        }
        override fun read(): String? =
            clipboard.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.text?.toString()
        override fun write(text: String) {
            val clip = ClipData.newPlainText(context.getString(R.string.label_clipboard_content), text)
            val extras = PersistableBundle()
            extras.putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true)
            clip.description.extras = extras
            clipboard.setPrimaryClip(clip)
        }
        /** Android has a real clear since API 28; an empty clip would still be a clip. */
        override fun clear() { clipboard.clearPrimaryClip() }
    }
}
