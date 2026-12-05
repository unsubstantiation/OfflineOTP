package com.fairuniversal.offlineotp.ui.vault

/**
 * The timeout numbers, presentation only: never rounds or changes a stored timeout.
 *
 * [label] is the English wording for one timeout row, and it is the **default** of
 * `AutoLockStrings.durationLabel` rather than a second copy of it: a host with resources maps that formatter
 * to its own strings (Android to `plurals`), and a host without them — the desktop window, Kotlin/Native —
 * gets this. The dialog itself never calls it, so a translated row can no longer be bypassed by accident.
 */
object AutoLockOptions {
    const val DEFAULT_SECONDS = 600
    val seconds = listOf(0, 30, 60, 120, 300, DEFAULT_SECONDS, 900)
    fun including(current: Int): List<Int> = (seconds + current.coerceAtLeast(0)).distinct()
    fun label(seconds: Int): String = when {
        seconds <= 0 -> "Disabled"
        seconds == 60 -> "1 minute"
        seconds % 60 == 0 -> "${seconds / 60} minutes"
        seconds == 1 -> "1 second"
        else -> "$seconds seconds"
    }
}
