package com.fairuniversal.offlineotp.ui.vault

/** Shared operation disclosures. Hosts may resolve a translated catalogue without owning policy. */
class VaultOperationNoticeStrings(
    val transactionTitle: String = "Saving vault change",
    val lockVault: String = "Lock vault",
    val deleted: String = "The account was deleted and the vault saved. Unlock again to continue.",
    val counterAdvanced: String = "The counter was advanced and the vault saved. Unlock again to continue.",
    val added: String = "The account was added and the vault saved. Unlock again to continue.",
    val pinSaved: String = "The PIN was saved. Unlock again to continue.",
    val saveFailed: String = "The change did not report success. Unlock again and inspect the vault before retrying; preserve your backup.",
    val saving: String = "Saving the confirmed change in the background. Other edits are paused. Locking now may cancel queued work, but cannot undo a write already started. Unlock again and inspect the vault afterwards.",
    val settingsTitle: String = "Export preferences",
    val settingsWriting: String = "Writing portable settings only—no vault entries, passwords or authentication material. Cancel stops queued work; a write already started may finish.",
    val settingsSavedPrefix: String = "Exported ",
    val settingsSavedSuffix: String = " portable settings. No vault entries, passwords or authentication material were included.",
    val settingsExists: String = "That filename already exists. Choose a new filename; nothing was overwritten.",
    val settingsFailed: String = "Could not export preferences. A partial settings file may remain; choose a new filename before retrying.",
    val settingsPreparing: String = "Preparing the portable settings export…",
    val writePendingTitle: String = "Vault write pending",
    val writePending: String = "Wait for the current vault write and its result to finish, then try again. Closing or unlocking now could conflict with that write. If a write cannot finish, do not force quit unless you accept possible recovery work; keep your backup.",
    val writeRecoveryTitle: String = "Vault reload required",
    val writeRecovery: String = "The background write finished, but its result could not be adopted. The old session was locked. Unlock again and inspect the saved vault before retrying; the change may already be present. No automatic retry was made.",
    val sshBossTitle: String = "SSHBoss export",
    val sshBossSaved: String = "SSHBoss Key/Sessions saved in the selected format.",
    val backupTitle: String = "Encrypted backup",
    val backupSaved: String = "Encrypted backup saved.",
    val moveTitle: String = "Move entry",
    val moveFailed: String = "Could not move the entry. Its position or filter changed, or the vault could not be saved.",
    /**
     * The one refusal that is not about the list moving: the write itself did not report success.
     * Saying so is the difference between "press it again" and "your vault may not be writable".
     */
    val moveNotSaved: String = "Could not move the entry: the vault could not be saved, so the order is unchanged. " +
        "Check that the vault file can be written, then try again.",
    val ok: String = "OK",
    val close: String = "Close",
    val cancel: String = "Cancel",
    val dismiss: String = "Dismiss"
) {
    fun title(notice: VaultOperationNotice): String = when (notice) {
        is VaultOperationNotice.Transaction -> transactionTitle
        is VaultOperationNotice.SettingsExport -> settingsTitle
        is VaultOperationNotice.Acknowledgement -> when (notice.kind) {
            VaultAcknowledgementKind.WRITE_PENDING -> writePendingTitle
            VaultAcknowledgementKind.WRITE_RECOVERY -> writeRecoveryTitle
            VaultAcknowledgementKind.SSHBOSS_SAVED -> sshBossTitle
            VaultAcknowledgementKind.BACKUP_SAVED -> backupTitle
            VaultAcknowledgementKind.MOVE_FAILED, VaultAcknowledgementKind.MOVE_NOT_SAVED -> moveTitle
        }
    }

    fun message(notice: VaultOperationNotice): String = when (notice) {
        is VaultOperationNotice.Transaction -> when (notice.outcome) {
            VaultTransactionOutcome.DELETED -> deleted
            VaultTransactionOutcome.COUNTER_ADVANCED -> counterAdvanced
            VaultTransactionOutcome.ADDED -> added
            VaultTransactionOutcome.PIN_SAVED -> pinSaved
            VaultTransactionOutcome.SAVE_FAILED -> saveFailed
            null -> saving
        }
        is VaultOperationNotice.SettingsExport -> when (notice.phase) {
            SettingsExportPhase.PREPARING -> settingsPreparing
            SettingsExportPhase.WRITING -> settingsWriting
            SettingsExportPhase.SAVED -> settingsSavedPrefix + notice.count + settingsSavedSuffix
            SettingsExportPhase.EXISTS -> settingsExists
            SettingsExportPhase.FAILED -> settingsFailed
        }
        is VaultOperationNotice.Acknowledgement -> when (notice.kind) {
            VaultAcknowledgementKind.WRITE_PENDING -> writePending
            VaultAcknowledgementKind.WRITE_RECOVERY -> writeRecovery
            VaultAcknowledgementKind.SSHBOSS_SAVED -> sshBossSaved
            VaultAcknowledgementKind.BACKUP_SAVED -> backupSaved
            VaultAcknowledgementKind.MOVE_FAILED -> moveFailed
            VaultAcknowledgementKind.MOVE_NOT_SAVED -> moveNotSaved
        }
    }

    fun confirmLabel(notice: VaultOperationNotice): String = when (notice) {
        is VaultOperationNotice.Transaction -> lockVault
        is VaultOperationNotice.SettingsExport -> if (notice.phase == SettingsExportPhase.WRITING) cancel else ok
        is VaultOperationNotice.Acknowledgement -> ok
    }

    fun dismissLabel(notice: VaultOperationNotice): String = when (notice) {
        is VaultOperationNotice.Transaction -> lockVault
        is VaultOperationNotice.SettingsExport -> close
        is VaultOperationNotice.Acknowledgement -> if (notice.kind == VaultAcknowledgementKind.WRITE_PENDING) dismiss else close
    }
}
