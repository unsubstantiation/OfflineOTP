package com.fairuniversal.offlineotp.ui.portable

/**
 * What a host knows about the security key in front of the user, and nothing about how it is drawn.
 *
 * The hardware screens were the last family of surfaces each host built for itself: iOS in Swift,
 * Android and the desktop in their own dialogs. [VaultHardwareSurfaces] owns the rows now, and this
 * is what a host fills from its own reader — transport availability, whether an operation is running,
 * the typed PIN, the status line the reader produced. No key, credential or account secret goes in
 * here beyond what a code row already shows on screen.
 */
class PortableHardwareSummary {
    /** The host's own capability flags: whether this device can read a key over NFC and over USB. */
    var supportedNfc: Boolean = false
    var supportedUsb: Boolean = false

    /** True while the host's reader is running; every row that starts an operation is disabled. */
    var busy: Boolean = false

    /** The FIDO PIN the user typed for this enrollment; empty means user verification on the key. */
    var fidoPin: String = ""

    /** The reader's own progress line ("Hold the key to the phone…"), empty when there is none. */
    var transportStatus: String = ""

    /** The reader's failure line, empty when the last operation succeeded or none ran. */
    var message: String = ""

    /** The whole status the screens end with: the progress line followed by the failure, if any. */
    fun status(): String = transportStatus + message
}
