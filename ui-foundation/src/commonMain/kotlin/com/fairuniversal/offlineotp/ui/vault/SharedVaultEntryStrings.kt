package com.fairuniversal.offlineotp.ui.vault

/**
 * Wording for the shared entry-action router: the PIN prompt, the HOTP counter confirmation and the delete
 * confirmation, in one value because they are one screen's worth of choices.
 *
 * Like the enrollment prompt this dialog was *already* parameterised — fifteen English defaults — so the
 * census could not see it and Android already passed translated text from `VaultDialogStrings`. What this
 * value fixes is the other host: the Kotlin/Native unlock screen opens the router without passing anything,
 * and had no way to translate fifteen separate parameters. Now it can pass one value.
 *
 * Each parameter stays, nullable, where `null` means "use this value" — the `:ui` adapter still passes
 * every field it has from `VaultDialogStrings`, and nothing about the Android rendering changes.
 */
data class SharedVaultEntryStrings(
    val pinTitle: String = "Enter PIN",
    val pinLabel: String = "PIN",
    val pinConfirm: String = "Save",
    val pinFailure: String = "The PIN could not be saved.",

    val counterTitle: String = "Advance counter?",
    val counterMessage: String = "Generate the next HOTP code for this account?",
    val counterConfirm: String = "Advance",
    val counterFailure: String = "The counter could not be saved.",

    val deleteTitle: String = "Delete account?",
    val deleteMessage: String = "Remove this account from the vault? This cannot be undone.",
    val deleteConfirm: String = "Delete",
    val deleteFailure: String = "The deletion could not be saved.",

    val cancel: String = "Cancel"
)
