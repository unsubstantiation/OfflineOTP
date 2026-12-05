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
data class HardwareCopyStrings(
    val title: String = "Copy OTP seed to security key",
    val chooseNote: String = "Choose a compatible TOTP/HOTP entry. Hidden and filtered-out entries are included. Other types or unsupported names/parameters are omitted.",
    val empty: String = "No compatible entries.",
    val passwordLabel: String = "OATH password (optional; not FIDO PIN)",
    val transportNotice: String = DEFAULT_HARDWARE_COPY_NOTICE,
    val confirm: String = "Export seed to connected key",
    val dismiss: String = "Close"
)
