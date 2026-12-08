package com.fairuniversal.offlineotp.domain

/**
 * The clock the codes run on, stated once.
 *
 * Three numbers decide how a one-time code behaves on every build, and each of them used to be typed
 * wherever it was needed:
 *
 * * [PERIOD_SECONDS] — 30 s, the TOTP step, written in `TokenCalculator`, in the desktop's and the
 *   phone's global progress ring (`VaultProjection`) and three times in the iPhone's host
 *   (`ComposeVaultHost.swift`). It is also the period a stored entry defaults to, so it is the number
 *   the ring is drawing.
 * * [MOTP_STEP_SECONDS] — 10 s, the step an mOTP entry counts in; the iPhone's host picked it itself
 *   when building a card.
 * * [EXPIRY_WARNING_SECONDS] — 8 s, how long before rollover a code is drawn in the warning colour.
 *   Six files stated it: `Entry.EXPIRY_TIME`, `VaultUiState.expiringSeconds`, the phone's and the
 *   desktop's controllers, the iPhone's host — and, in the contract, `PortableCardPresentation` used a
 *   *different* window (5 s), so the iPhone's card turned red three seconds after the other two.
 *
 * The zero-versus-negative convention is part of the same rule: a host that has highlighting turned
 * off asks for [expiringSeconds] with `highlight = false` and gets -1, "never expiring", rather than
 * comparing a flag in three places.
 */
object OtpTiming {

    /** The TOTP step, in seconds. */
    const val PERIOD_SECONDS = 30

    /** The mOTP step, in seconds. */
    const val MOTP_STEP_SECONDS = 10

    /** How long before rollover a code is flagged as expiring, in seconds. */
    const val EXPIRY_WARNING_SECONDS = 8

    /**
     * The TOTP step as a number. A function rather than the constant alone because the Apple host
     * reads it through the framework, where a function is unambiguous.
     */
    fun periodSeconds(): Int = PERIOD_SECONDS

    /** The TOTP step in milliseconds, for the progress ring the vault draws. */
    fun periodMillis(): Long = PERIOD_SECONDS * 1000L

    /** The mOTP step in seconds, for a card that shows its own countdown. */
    fun motpStepSeconds(): Int = MOTP_STEP_SECONDS

    /** The expiry window in milliseconds, for a host that compares a remaining time. */
    fun warningMillis(): Long = EXPIRY_WARNING_SECONDS * 1000L

    /**
     * How many seconds before rollover count as expiring, or -1 when the user turned the highlight
     * off. Hosts pass a preference, never a number.
     */
    fun expiringSeconds(highlight: Boolean): Int = if (highlight) EXPIRY_WARNING_SECONDS else -1
}
