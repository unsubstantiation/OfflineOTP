package com.fairuniversal.offlineotp.ui.host

/**
 * The one thing the shared notice timer needs from a host page: a revision-scoped notice it can
 * later dismiss. Implemented by every page that renders a banner (vault, settings, backup, about),
 * including the shared vault view host, so the timer never needs an Android-only type.
 */
interface NoticePage {
    fun showNotice(message: String): Long
    fun dismissNotice(revision: Long)
}
