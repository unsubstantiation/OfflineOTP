package com.fairuniversal.offlineotp.ui.vault

/** Host/capability wording for the common portable dispatcher. Supplied explicitly alongside
 * platform metadata; no layout branch needs to infer its host from a title or operating system.
 */
data class PortableSurfaceRendererStrings(
    val storageGuidance: String,
    val storageDetail: String,
    val relockOnBackground: String,
    val biometricPasswordNote: String = "Enter the vault password to turn this on.",
    val dontShowAgain: String = "Don't show this message again",
    val backupPasswordOrKey: String = "Backup password or base64 sessions.key",
    val resetArtwork: String = "Reset to Default"
) {
    companion object {
        val Ios = PortableSurfaceRendererStrings(
            storageGuidance = "The app container holds the encrypted vault, automatic backup, and portable preferences. Keep device backups encrypted. External exports may contain plaintext secrets and are not listed here.",
            storageDetail = "Files live inside this app's private iOS sandbox container. Use password-encrypted backups to move accounts to another device.",
            relockOnBackground = "Lock immediately when app enters background"
        )
    }
}
