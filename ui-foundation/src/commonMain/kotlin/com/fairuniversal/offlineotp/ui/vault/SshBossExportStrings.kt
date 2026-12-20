package com.fairuniversal.offlineotp.ui.vault

/**
 * The plaintext warning: "Warning: Exported secrets will be accessible by software on your device."
 *
 * It lives here rather than in the dialog because it *is* a value's default, and because the export validation
 * and the other SSH copy paths speak of the same warning — one sentence, one home. It does not move to
 * `:ui-contract`: nothing outside the shared UI reads it.
 */
const val SSHBOSS_PLAIN_WARNING = "Warning: Exported secrets will be accessible by software on your device."

/**
 * Wording for the SSHBoss export prompt.
 *
 * Same rule as the other shared wording values: `:ui-foundation` may not depend on `:jvm-adapters`, so the
 * messages sit beside the dialog with the English text as the default, and a host with translations
 * resolves them (Android: `AndroidSshBossExportStrings.of(context)`).
 *
 * [plainWarning] keeps [SSHBOSS_PLAIN_WARNING] as its default rather than repeating the sentence: that
 * constant is the plaintext warning the export validation and the other SSH copy paths already speak
 * of, and a second copy of it would be one more place to drift.
 */
data class SshBossExportStrings(
    val title: String = "Export SSHBoss Key/Sessions",
    val choicesNote: String = "Choose keys and sessions. Select referenced keys too if the session needs them.",
    val nothingToExport: String = "No SSH keys or sessions are available to export.",
    val plainTextOption: String = "Export without a password (plain text)",
    val plainWarning: String = SSHBOSS_PLAIN_WARNING,
    val plainWriteNote: String = "Saved as .json, never .aes. Existing files are not overwritten.",
    val encryptedWriteNote: String = "Encrypted with Argon2id and AES-256-GCM (.json.aes).",
    val exportPasswordField: String = "Export password",
    val confirmPasswordField: String = "Confirm password",
    /** An unpaired UTF-16 surrogate in the export password; the Argon2id KDF would collapse it, so the prompt refuses it. */
    val passwordBrokenCharacter: String = "That password contains a broken character. Please re-type it.",
    val working: String = "Writing… Cancel stops pending work; a write already started may finish.",
    val exportAction: String = "Export",
    val cancel: String = "Cancel"
)
