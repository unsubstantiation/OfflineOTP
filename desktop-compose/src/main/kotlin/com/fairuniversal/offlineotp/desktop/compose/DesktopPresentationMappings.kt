package com.fairuniversal.offlineotp.desktop.compose

import com.fairuniversal.offlineotp.desktop.control.DesktopEncryptedExport
import com.fairuniversal.offlineotp.desktop.control.DesktopEntryCreation
import com.fairuniversal.offlineotp.desktop.control.DesktopEntryEditing
import com.fairuniversal.offlineotp.desktop.control.DesktopEntryTransaction
import com.fairuniversal.offlineotp.desktop.control.DesktopHardwareRemoval
import com.fairuniversal.offlineotp.desktop.control.DesktopPasswordChange
import com.fairuniversal.offlineotp.desktop.control.EntryEditor
import com.fairuniversal.offlineotp.desktop.control.PlaintextExportStatus
import com.fairuniversal.offlineotp.desktop.control.VaultController
import com.fairuniversal.offlineotp.ui.portable.BackupExportFailureKind
import com.fairuniversal.offlineotp.ui.portable.EntryFailureKind
import com.fairuniversal.offlineotp.ui.portable.UnlockFailureKind
import com.fairuniversal.offlineotp.ui.portable.UnlockRetryPolicy
import com.fairuniversal.offlineotp.ui.vault.CopyFieldKind
import com.fairuniversal.offlineotp.ui.vault.HardwareRemovalPhase
import com.fairuniversal.offlineotp.ui.vault.PasswordChangePhase
import com.fairuniversal.offlineotp.ui.vault.SettingsExportPhase
import com.fairuniversal.offlineotp.ui.vault.VaultTransactionOutcome

/**
 * The sentence a failed unlock shows.
 *
 * Its wording comes from the shared retry policy, not from this file, so the desktop says what the
 * phone and the iPhone say — and so a wrong password is described as an attempt, never as a verdict.
 */
internal fun failureText(failure: VaultController.Failure): String =
    UnlockRetryPolicy.shared.message(failure.toUnlockFailure())

/** This build's failure enum mapped onto the shared decision; the rule lives in `:ui-contract`. */
internal fun VaultController.Failure.toUnlockFailure(): UnlockFailureKind = when (this) {
    VaultController.Failure.AUTHENTICATION_FAILED -> UnlockFailureKind.WRONG_PASSWORD
    VaultController.Failure.INVALID_INPUT -> UnlockFailureKind.WRONG_PASSWORD
    VaultController.Failure.MISSING -> UnlockFailureKind.CREDENTIALS_MISSING
    VaultController.Failure.CORRUPT -> UnlockFailureKind.VAULT_UNREADABLE
    VaultController.Failure.IO_FAILURE -> UnlockFailureKind.INTERNAL
    VaultController.Failure.ALREADY_EXISTS -> UnlockFailureKind.INTERNAL
}


internal fun DesktopHardwareRemoval.Status.toRemovalPhase(): HardwareRemovalPhase = when (this) {
    DesktopHardwareRemoval.Status.CONFIRM -> HardwareRemovalPhase.CONFIRM
    DesktopHardwareRemoval.Status.REMOVING -> HardwareRemovalPhase.REMOVING
    DesktopHardwareRemoval.Status.REMOVED -> HardwareRemovalPhase.REMOVED
    DesktopHardwareRemoval.Status.FAILED -> HardwareRemovalPhase.FAILED
}

internal fun DesktopEntryTransaction.Result.toNoticeOutcome(): VaultTransactionOutcome = when (this) {
    DesktopEntryTransaction.Result.DELETED -> VaultTransactionOutcome.DELETED
    DesktopEntryTransaction.Result.COUNTER_ADVANCED -> VaultTransactionOutcome.COUNTER_ADVANCED
    DesktopEntryTransaction.Result.PIN_SAVED -> VaultTransactionOutcome.PIN_SAVED
    DesktopEntryTransaction.Result.ADDED -> VaultTransactionOutcome.ADDED
    DesktopEntryTransaction.Result.REPLACED -> VaultTransactionOutcome.REPLACED
    DesktopEntryTransaction.Result.SAVE_FAILED -> VaultTransactionOutcome.SAVE_FAILED
}

internal fun PlaintextExportStatus.toSettingsExportPhase(): SettingsExportPhase = when (this) {
    PlaintextExportStatus.SELECT, PlaintextExportStatus.CONFIRM -> SettingsExportPhase.PREPARING
    PlaintextExportStatus.WRITING -> SettingsExportPhase.WRITING
    PlaintextExportStatus.SAVED -> SettingsExportPhase.SAVED
    PlaintextExportStatus.EXISTS -> SettingsExportPhase.EXISTS
    PlaintextExportStatus.FAILED -> SettingsExportPhase.FAILED
}

internal fun DesktopPasswordChange.Status.toPasswordChangePhase(): PasswordChangePhase = when (this) {
    DesktopPasswordChange.Status.INPUT -> PasswordChangePhase.INPUT
    DesktopPasswordChange.Status.INVALID_INPUT -> PasswordChangePhase.INVALID_INPUT
    DesktopPasswordChange.Status.WORKING -> PasswordChangePhase.WORKING
    DesktopPasswordChange.Status.CHANGED -> PasswordChangePhase.CHANGED
    DesktopPasswordChange.Status.FAILED -> PasswordChangePhase.FAILED
}

internal fun DesktopEntryCreation.Failure.toPresentationFailure(): EntryFailureKind = when (this) {
    DesktopEntryCreation.Failure.INVALID_INPUT -> EntryFailureKind.INVALID_INPUT
    DesktopEntryCreation.Failure.SAVE_FAILED -> EntryFailureKind.SAVE_FAILED
}

internal fun DesktopEntryEditing.Failure.toPresentationFailure(): EntryFailureKind = when (this) {
    DesktopEntryEditing.Failure.INVALID_INPUT -> EntryFailureKind.INVALID_INPUT
    DesktopEntryEditing.Failure.SAVE_FAILED -> EntryFailureKind.SAVE_FAILED
}

internal fun DesktopEncryptedExport.Failure.toPresentationFailure(): BackupExportFailureKind = when (this) {
    DesktopEncryptedExport.Failure.PASSWORD -> BackupExportFailureKind.PASSWORD
    DesktopEncryptedExport.Failure.EXISTS -> BackupExportFailureKind.EXISTS
    DesktopEncryptedExport.Failure.EXPORT -> BackupExportFailureKind.EXPORT
}

internal fun EntryEditor.CopyField.toCopyFieldKind(): CopyFieldKind = when (this) {
    EntryEditor.CopyField.TOKEN_OR_NOTE -> CopyFieldKind.TOKEN_OR_NOTE
    EntryEditor.CopyField.ACCOUNT -> CopyFieldKind.ACCOUNT
    EntryEditor.CopyField.ENTRY_PASSWORD -> CopyFieldKind.ENTRY_PASSWORD
    EntryEditor.CopyField.PASSWORD -> CopyFieldKind.PASSWORD
    EntryEditor.CopyField.PASSWORD_USERNAME -> CopyFieldKind.PASSWORD_USERNAME
    EntryEditor.CopyField.SSH_PUBLIC_KEY -> CopyFieldKind.SSH_PUBLIC_KEY
    EntryEditor.CopyField.SSH_PRIVATE_KEY -> CopyFieldKind.SSH_PRIVATE_KEY
    EntryEditor.CopyField.SSH_PASSWORD -> CopyFieldKind.SSH_PASSWORD
    EntryEditor.CopyField.EMAIL_INCOMING_PASSWORD -> CopyFieldKind.EMAIL_INCOMING_PASSWORD
    EntryEditor.CopyField.EMAIL_OUTGOING_PASSWORD -> CopyFieldKind.EMAIL_OUTGOING_PASSWORD
}
