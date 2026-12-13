package com.fairuniversal.offlineotp.ui.portable

/**
 * Wording for the SSHBoss import and export forms.
 *
 * Both forms are shared definitions — the desktop window and the iPhone render the same rows — and both
 * used to write their own English. [candidateLabel] stays a formatter so a language can decide how the
 * "[Key]"/"[Session]" marker attaches to the name it marks.
 */
data class VaultSshBossStrings(
    val importTitle: String = "Import SSHBoss Key/Sessions",
    val importIntro: String = "Choose keys and sessions. Select referenced keys too if the session needs " +
        "them. Imports merge; existing entries are not replaced.",
    val password: String = "Backup password or base64 sessions.key",
    val masterKey: String = "Master key file",
    val keySelected: String = "Key selected",
    val readFile: String = "Read file",
    val importConfirm: String = "Import",
    val exportTitle: String = "Export SSHBoss Key/Sessions",
    val exportIntro: String = "Choose keys and sessions. Select referenced keys too if the session needs them.",
    val plain: String = "Export without a password (plain text)",
    val plainWarning: String = "Warning: Exported secrets will be accessible by software on your device.",
    val exportPassword: String = "Export password",
    val exportConfirmPassword: String = "Confirm password",
    val exportConfirm: String = "Export",
    val candidateLabel: (String, String) -> String = { kind, label ->
        "[${if (kind == "SSH_KEY") "Key" else "Session"}] $label"
    }
)
