package com.fairuniversal.offlineotp.ui.vault

/**
 * Wording for the shared "copy an app account to a hardware key" dialog.
 *
 * [transportNotice], [confirm] and [dismiss] are the defaults a host overrides when its platform can say
 * something more precise: Android names the real transports (USB or NFC) in its own `hardware_copy_warning`
 * resource and uses "OK"/"Cancel" for the buttons, so the dialog takes each as a nullable override and falls
 * back to this value. The long notice is not duplicated here — [DEFAULT_HARDWARE_COPY_NOTICE] stays the one
 * English copy of it, because it is also part of this module's public surface.
 *
 * The three messages that were hardcoded here — the title, the picker note and the "OATH password" field label —
 * had no counterpart in the Android resources at all, so a localized device showed an English title above
 * translated buttons.
 */
/**
 * The transfer paragraph. It lives here rather than in the dialog because it *is* a value's default: the census
 * counts prose in shared files outside `*Strings.kt`, and a sentence that only a value can render belongs with
 * the value (same move as `SSHBOSS_PLAIN_WARNING` in chunk 10ai).
 */
const val DEFAULT_HARDWARE_COPY_NOTICE =
    "This exports the secret seed to the first connected PC/SC OATH key. Connect only the intended key. Touch is required for future calculations. Existing hardware credentials with the same ID are refused, not overwritten. The vault copy remains. HOTP copies start at the stored counter and can diverge if both copies are used. Cancellation cannot undo an issued device write."

data class HardwareCopyStrings(
    val title: String = "Copy OTP seed to security key",
    val chooseNote: String = "Choose a compatible TOTP/HOTP entry. Hidden and filtered-out entries are included. Other types or unsupported names/parameters are omitted.",
    val empty: String = "No compatible entries.",
    val passwordLabel: String = "OATH password (optional; not FIDO PIN)",
    val transportNotice: String = DEFAULT_HARDWARE_COPY_NOTICE,
    val confirm: String = "Export seed to connected key",
    val dismiss: String = "Close"
)
