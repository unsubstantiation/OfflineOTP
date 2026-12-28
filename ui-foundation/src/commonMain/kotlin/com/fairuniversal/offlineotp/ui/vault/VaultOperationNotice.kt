package com.fairuniversal.offlineotp.ui.vault

import androidx.compose.runtime.Composable

enum class VaultTransactionOutcome { DELETED, COUNTER_ADVANCED, PIN_SAVED, ADDED, SAVE_FAILED }
enum class SettingsExportPhase { PREPARING, WRITING, SAVED, EXISTS, FAILED }
enum class VaultAcknowledgementKind { WRITE_PENDING, WRITE_RECOVERY, SSHBOSS_SAVED, BACKUP_SAVED,
    MOVE_FAILED, MOVE_NOT_SAVED }

/** Ephemeral operation metadata, with no paths, entries, credentials or write callbacks.
 * Even a progress notice only acknowledges/cancels/locks through its host-owned close effect.
 */
sealed interface VaultOperationNotice {
    val onDismiss: () -> Unit
    val strings: VaultOperationNoticeStrings

    class Transaction(
        val outcome: VaultTransactionOutcome?,
        override val onDismiss: () -> Unit,
        override val strings: VaultOperationNoticeStrings = VaultOperationNoticeStrings()
    ) : VaultOperationNotice

    class SettingsExport(
        val phase: SettingsExportPhase,
        val count: Int,
        override val onDismiss: () -> Unit,
        override val strings: VaultOperationNoticeStrings = VaultOperationNoticeStrings()
    ) : VaultOperationNotice

    class Acknowledgement(
        val kind: VaultAcknowledgementKind,
        override val onDismiss: () -> Unit,
        override val strings: VaultOperationNoticeStrings = VaultOperationNoticeStrings()
    ) : VaultOperationNotice

    /** No phase can repeat an operation or initiate a write. */
    fun confirm() = onDismiss()
}

@Composable
fun VaultOperationNoticeContent(notice: VaultOperationNotice) {
    val strings = notice.strings
    ConfirmationSurfaceContent(ConfirmationSurface.Message(
        title = strings.title(notice), message = strings.message(notice),
        confirmLabel = strings.confirmLabel(notice), dismissLabel = strings.dismissLabel(notice),
        onConfirm = notice::confirm, onDismiss = notice.onDismiss
    ))
}
