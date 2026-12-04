package com.fairuniversal.offlineotp.ui.vault

/**
 * Wording for the OATH security-key dialogs: the account list, its delete confirmation and its rename
 * form.
 *
 * Same rule as the other shared wording values — declared beside the dialogs with the English text as
 * the default, resolved by a host that has translations. The two confirmations are shown on Android
 * (`HardwareOathDeleteComposeView`, `HardwareOathRenameComposeView`) and take
 * `AndroidHardwareOathDialogStrings.of(context)` there; the account list is opened by the desktop only,
 * which has no resource bundle and renders the defaults.
 *
 * Two messages embed the account label (`Permanently delete $label …`, `Rename $label …`), so the label
 * travels as a parameter instead of being concatenated in English word order.
 */
data class HardwareOathDialogStrings(
    val title: String = "OATH security key",
    val introNote: String = "Connect one PC/SC-compatible key. No secrets are imported into the vault. Enter the OATH password if configured (not the FIDO PIN). Calculating HOTP advances the key counter and cannot be undone. Touch the key if required. Cancellation cannot undo an already-issued device command.",
    val passwordField: String = "OATH password (optional; re-enter per operation)",
    val waiting: String = "Waiting for security key…",
    val hiddenOrExpired: String = "Hidden or expired",
    val copyCode: String = "Copy code",
    val advanceHotp: String = "Advance HOTP counter and show code",
    val calculate: String = "Calculate and show code",
    val renameAccount: String = "Rename this account…",
    val deleteAccount: String = "Delete this account…",
    val readRefresh: String = "Read / refresh accounts",
    val close: String = "Close",

    val deleteTitle: String = "Delete security-key account",
    /** @param label the account being deleted. */
    val deleteNote: (String) -> String = { label ->
        "Permanently delete $label from this security key? This cannot be undone. The vault entry is not removed. " +
            "Make sure you have another way to sign in. A started deletion may finish after cancellation; " +
            "read the key before retrying any uncertain result."
    },
    val deletePasswordField: String = "OATH password (re-enter if configured; not FIDO PIN)",
    val deleteConfirmField: String = "Type DELETE to confirm",
    val deleteAction: String = "Permanently delete account",

    val renameTitle: String = "Rename security-key account",
    /** @param label the account being renamed. */
    val renameNote: (String) -> String = { label ->
        "Rename $label on the key only. Enter the full new account name and optional issuer; blank issuer " +
            "removes it. Secret, counter, period and vault are unchanged. Requires a key supporting OATH " +
            "rename (YubiKey 5.3 or later). Existing account IDs are never overwritten. Cancellation cannot " +
            "undo an issued command; read the key before retrying an uncertain result."
    },
    val newIssuerField: String = "New issuer (optional)",
    val newNameField: String = "New account name",
    val renamePasswordField: String = "OATH password (re-enter if configured)",
    val renameConfirmField: String = "Type RENAME to confirm",
    val renameAction: String = "Rename on key",

    /** Shared by the list and both confirmations. */
    val cancel: String = "Cancel"
)
