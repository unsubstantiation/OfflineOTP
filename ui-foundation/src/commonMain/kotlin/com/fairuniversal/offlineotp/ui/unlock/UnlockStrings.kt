package com.fairuniversal.offlineotp.ui.unlock

/**
 * Native-exportable wording; no Entry, Java, storage or host-session dependency.
 *
 * This value already existed for the four strings the screen started with. Chunk 10z added the rest of the
 * screen's chrome here rather than starting a second value beside it: one screen, one value. The first four
 * members keep their order and defaults — the first was named `appTitle`, which is what it always held on the
 * phone — and [message] precedes only the enrolment label appended in chunk C15, so a positional
 * construction keeps meaning what it meant.
 *
 * [title] is the screen's heading, not the app's name. The phone always passed its own activity title here — which
 * is `auth_activity_title`, "Authenticate" — while the desktop passed the app name and the iPhone passed the
 * default, so the same lock screen had three headings and only one of them said what the screen wanted. The
 * default is now that heading, and a host that translates it still passes its own value. The app's name is the
 * window/launcher title on every host, which is where it belongs.
 *
 * [message] is the line under the heading. It was Android-only (a host parameter with no default), so the same
 * locked vault showed "Authenticate to start OfflineOTP." on the phone and nothing on the desktop or the iPhone.
 *
 * [securityKeyUnlockAction] is the security-key button's label on every host: the phone's
 * `hardware_unlock_button` sentence, resolved by [UnlockWordingResolver] where a locale carries
 * one. [biometricEnrollLabel] names the lock screen's enrolment checkbox (chunk C15), declared
 * after [message] so the positional constructions above keep their meaning.
 */
data class UnlockStrings(
    val title: String = "Authenticate",
    val passwordLabel: String = "Password",
    val unlockAction: String = "Unlock",
    val unlocking: String = "Unlocking…",
    val securityKeyUnlockAction: String = "Unlock with security key",
    /** Declared last so the four positional constructions above keep their meaning. */
    val message: String = "Authenticate to start OfflineOTP.",
    val biometricEnrollLabel: String = "Enable Biometric Unlock"
) {
    /**
     * The quick-unlock button's label when the host names its key (the iPhone names Face ID or
     * Touch ID). The sentence lives here, with the screen's other words, so no host spells it
     * again; `UnlockWordingResolver` substitutes the catalogue's face when a locale carries one.
     */
    fun biometricUnlockLabel(title: String): String = "Unlock with $title"
}
