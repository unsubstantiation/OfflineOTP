package com.fairuniversal.offlineotp.ui.unlock

/**
 * Wording for the shared FIDO2 PRF unlock form.
 *
 * Every string in this dialog used to live in the parameter list — one title literal and six defaults — which is
 * why it had no visible literal at all and six hidden ones: nothing was inside a `ForestText(...)` call for the narrow
 * pattern to find. The parameters stay, because the Android host passes its own transport paragraph and its own
 * button wording, but they are now nullable overrides with this value behind them.
 *
 * [busyNotice] is one message, not the two concatenated halves it used to be (`"…Cancel abandons this attempt:
 * the PIN is " + "discarded…"`). A translation cannot be asked to join a sentence at a fixed point.
 *
 * [cancelBusy] exists because a key that is never touched must not trap the user: while a wait is in flight the
 * dismiss button offers "Cancel attempt" instead of "Back to password", and both must be translatable.
 */
data class HardwareUnlockStrings(
    val title: String = "Unlock with security key",
    val transportNotice: String = "Connect the FIDO2 PRF key enrolled for this data directory. PC/SC transport is required. Enter its FIDO PIN if needed and touch the key when prompted. This does not enroll a new key; password unlock remains available.",
    val pinLabel: String = "FIDO PIN (optional)",
    val confirm: String = "Unlock with enrolled key",
    val dismiss: String = "Back to password",
    val cancelBusy: String = "Cancel attempt",
    val busyNotice: String = "Waiting for security key… Cancel abandons this attempt: the PIN is discarded, nothing is unlocked, and password unlock stays available."
)
