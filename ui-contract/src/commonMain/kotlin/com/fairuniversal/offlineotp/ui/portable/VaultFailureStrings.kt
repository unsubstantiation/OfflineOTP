package com.fairuniversal.offlineotp.ui.portable

/** Failure metadata only. Effects and sensitive exception details never enter presentation. */
enum class EntryFailureKind { INVALID_INPUT, SAVE_FAILED }
enum class BackupExportFailureKind { PASSWORD, EXISTS, EXPORT }
enum class VaultOpenFailureKind { MISSING, AUTHENTICATION_FAILED, CORRUPT, IO_FAILURE, ALREADY_EXISTS, INVALID_INPUT, HARDWARE }

/** Shared recovery wording and selection policy. No platform exception messages are displayed.
 * Controller-owned sentences are reused, not copied, so locale adapters have one source per word.
 */
class VaultFailureStrings(
    val createInvalid: String = "Invalid entry. Check the fields and re-enter secret fields.",
    val createFailed: String = "Could not add the entry (duplicate or save failure). Re-enter secret fields to retry.",
    val editInvalid: String = "Invalid entry. Check the fields and re-enter any secret changes.",
    val editFailed: String = "Could not save changes. The original entry was retained; re-enter any secret changes to retry.",
    val creationSubmitNotice: String = "Saving pauses other edits and runs in the background. Unlock again afterwards to continue.",
    val backupPassword: String = "Enter matching, nonempty passwords.",
    val backupExists: String = "That filename already exists. Cancel and choose a new filename.",
    val backupFailed: String = "Backup export failed. A partial file may remain; choose a new filename before retrying.",
    val vaultMissing: String = "No vault found in this folder.",
    val vaultCorrupt: String = "The vault file is damaged.",
    val vaultIoFailure: String = "The vault file could not be read or written.",
    val vaultInvalidInput: String = "The password was rejected.",
    val hardwareUnlock: String = "Hardware unlock failed. Check the enrolled key, FIDO PIN, connection and touch. A missing, invalid or outdated enrollment also requires password unlock.",
    /**
     * The quick unlock's five sentences, one per [QuickUnlockFailure] a person can read.
     *
     * Android and the iPhone kept these as their own constants (with the phone's translated faces in
     * `strings_settings.xml`); the desktop had no words for them at all and said a hardware key failed,
     * so a refused Hello prompt told a desktop user to check a FIDO PIN. One catalogue, three hosts.
     */
    val quickUnlockUnavailable: String = "This device cannot use biometric unlock.",
    val quickUnlockNotEnrolled: String = "Set up biometric unlock on this device first.",
    val quickUnlockCancelled: String = "Biometric unlock was cancelled. Enter your password.",
    val quickUnlockLockedOut: String = "Too many attempts. Enter your password to unlock.",
    val quickUnlockStale: String = "Biometric unlock is no longer set up for this vault. Enter your password, then turn it on again.",
    val controller: VaultControllerStrings = VaultSentences.controller
) {
    fun entry(kind: EntryFailureKind?, editing: Boolean): String? = when (kind) {
        EntryFailureKind.INVALID_INPUT -> if (editing) editInvalid else createInvalid
        EntryFailureKind.SAVE_FAILED -> if (editing) editFailed else createFailed
        null -> null
    }

    fun backup(kind: BackupExportFailureKind?): String? = when (kind) {
        BackupExportFailureKind.PASSWORD -> backupPassword
        BackupExportFailureKind.EXISTS -> backupExists
        BackupExportFailureKind.EXPORT -> backupFailed
        null -> null
    }

    fun unlock(kind: VaultOpenFailureKind): String = when (kind) {
        VaultOpenFailureKind.MISSING -> vaultMissing
        VaultOpenFailureKind.AUTHENTICATION_FAILED -> controller.authenticationFailed
        VaultOpenFailureKind.CORRUPT -> vaultCorrupt
        VaultOpenFailureKind.IO_FAILURE -> vaultIoFailure
        VaultOpenFailureKind.ALREADY_EXISTS -> controller.vaultAlreadyExists
        VaultOpenFailureKind.INVALID_INPUT -> vaultInvalidInput
        VaultOpenFailureKind.HARDWARE -> hardwareUnlock
    }

    /** The one sentence a failed quick unlock shows; the decision it belongs to is [QuickUnlockPolicy]. */
    fun quickUnlock(failure: QuickUnlockFailure): String = when (failure) {
        QuickUnlockFailure.UNAVAILABLE -> quickUnlockUnavailable
        QuickUnlockFailure.NOT_ENROLLED -> quickUnlockNotEnrolled
        QuickUnlockFailure.CANCELLED -> quickUnlockCancelled
        QuickUnlockFailure.LOCKED_OUT -> quickUnlockLockedOut
        QuickUnlockFailure.FAILED, QuickUnlockFailure.MISSING -> quickUnlockStale
    }
}
