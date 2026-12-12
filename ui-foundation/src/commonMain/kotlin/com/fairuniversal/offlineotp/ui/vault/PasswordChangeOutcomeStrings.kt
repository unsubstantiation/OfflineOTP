package com.fairuniversal.offlineotp.ui.vault

/** Lock-first rekey outcomes; independent of the in-session Android/portable rekey messages. */
class PasswordChangeOutcomeStrings(
    val changed: String = "Password changed. Unlock with your new password.",
    val failed: String = "Password change did not report success. The vault remains locked. Try your current password, then the new password if necessary. Preserve the vault files if neither works; do not create a replacement vault."
)
