package com.fairuniversal.offlineotp.ui.vault

/**
 * Wording for the shared vault-password change.
 *
 * Two of the messages are pairs, not one message with a suffix, because the dialog means different things in
 * the two modes and a language must be able to say so: the note and the submit label change depending on
 * whether the change locks the vault (the Android and desktop paths) or re-encrypts it under the same open
 * session (the settings path, `requiresUnlock = false`).
 *
 * [invalid] is one message even though it lists four conditions. It is shown when the form is refused
 * wholesale, the user's remedy is "re-enter all fields", and splitting it would put the burden of assembling
 * a sentence onto a host that has no business building prose.
 */
data class PasswordChangeStrings(
    val title: String = "Change vault password",

    val noteLocked: String = "Submitting locks the vault. You must unlock again afterwards. Once started, the password change cannot be canceled; unlock and normal window close are blocked until it finishes. Do not force-quit during this operation. Existing backup files keep their own passwords.",
    val noteRekey: String = "Re-encrypts the vault with a fresh random salt. Keep the application open until the change finishes. Existing backup files keep their own passwords.",

    val busy: String = "Changing password… Keep the application open.",

    val currentField: String = "Current vault password",
    val nextField: String = "New vault password",
    val confirmField: String = "Confirm new password",

    val invalid: String = "Enter the current password and a different nonempty new password with matching confirmation. Re-enter all fields to retry.",

    val doneUnlock: String = "Return to unlock",
    val done: String = "Done",
    val submitLocked: String = "Lock and change password",
    val submit: String = "Change vault password",

    val cancel: String = "Cancel"
)
