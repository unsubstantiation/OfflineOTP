package com.fairuniversal.offlineotp.ui.vault

/**
 * How long a transient notice stays on screen — the same on every build.
 *
 * Each host keeps its own notice state, because a notice belongs to a screen's lifetime and a host has
 * to be able to drop it when that screen goes away: Android publishes a revision from the Compose view
 * and dismisses only that revision, the desktop holds a `copyNotice` string beside the vault it belongs
 * to, and the iPhone stamps a `toastExpiry` date. That ownership is deliberate and stays.
 *
 * What is not a per-platform decision is the *lifetime*. It was 5 s on Android in four separate hosts,
 * 2.5 s on the iPhone, and on the desktop it waited for the next user action, so the same sentence —
 * and the same failure, since the notice channel carries errors too — vanished at three different
 * speeds. It is one number now, stated here, and each host reads it.
 */
object SharedFeedback {
    /** Lifetime of a transient notice, in milliseconds. */
    const val DURATION_MS = 5_000L

    /**
     * The same lifetime for a host that schedules with a date rather than a duration.
     *
     * Kept as a property rather than arithmetic at each call site: the iPhone's host is Swift, and a
     * conversion there would be a second place for the number to be typed.
     */
    val durationSeconds: Double
        get() = DURATION_MS / 1_000.0
}
