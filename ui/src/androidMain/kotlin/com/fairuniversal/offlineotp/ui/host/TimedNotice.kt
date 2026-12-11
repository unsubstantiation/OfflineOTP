package com.fairuniversal.offlineotp.ui.host

import android.os.Handler
import android.os.Looper

import com.fairuniversal.offlineotp.ui.vault.SharedFeedback

/**
 * The one thing the shared notice timer needs from a host page: a revision-scoped notice it can
 * later dismiss. Implemented by every page that renders a banner (vault, settings, backup, about).
 */
interface NoticePage {
    fun showNotice(message: String): Long
    fun dismissNotice(revision: Long)
}

/**
 * Single home for the timed Compose notice. Shows [message] on [page] now and dismisses it after
 * [SharedFeedback.DURATION_MS]; any pending expiry is cancelled before a new one is armed, so a
 * stale timer from an earlier message can never dismiss the current one.
 *
 * Hosts keep their own "may I show" guards (session generation, finishing state); this owns only
 * the timer. [clear] stays public for teardown paths (vault lock, activity destroy).
 */
class TimedNotice(private val handler: Handler = Handler(Looper.getMainLooper())) {
    private var pending: Runnable? = null

    fun clear() {
        pending?.let(handler::removeCallbacks)
        pending = null
    }

    fun show(page: NoticePage, message: String) {
        clear()
        val revision = page.showNotice(message)
        val expiry = Runnable { page.dismissNotice(revision) }
        pending = expiry
        handler.postDelayed(expiry, SharedFeedback.DURATION_MS)
    }
}
