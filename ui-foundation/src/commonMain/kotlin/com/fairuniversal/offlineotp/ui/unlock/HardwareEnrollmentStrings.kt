package com.fairuniversal.offlineotp.ui.unlock

/**
 * Wording for the shared hardware-unlock enrollment prompt.
 *
 * This dialog is the opposite shape from the others in the migration: every message was already a
 * parameter with an English default, so the wide census recorded it as zero literals and its entry in the
 * work list did not exist. The words were still English on the desktop, which passes none of them.
 *
 * Android passes its own already-translated labels, so those stay parameters; each is nullable now, where
 * `null` means "use this value". [secondaryWarning] needs one extra flag: the Android host deliberately
 * hides it (`hideSecondaryWarning`), and `null` can no longer mean both "hide" and "use the default".
 */
data class HardwareEnrollmentStrings(
    val title: String = "Enroll hardware unlock",
    val primaryWarning: String = "Connect only the intended FIDO2 PRF-capable PC/SC key. This creates a credential on that key and REPLACES this data directory's local unlock record. Keep your vault password and a verified backup. Copies of an old record elsewhere are not revoked.",
    val secondaryWarning: String = "Submitting locks the vault. Unlock and normal window close are blocked until completion. Do not force-quit. Cancellation or failure cannot undo an authenticator credential already created; inspect the result before retrying. You must unlock again afterwards.",
    val pinLabel: String = "FIDO PIN (optional; not OATH password)",
    val busyLabel: String = "Enrolling… Touch the key when prompted.",
    val submitLabel: String = "Lock and replace local enrollment",
    val cancelLabel: String = "Cancel",
    val doneLabel: String = "Return to unlock"
)
