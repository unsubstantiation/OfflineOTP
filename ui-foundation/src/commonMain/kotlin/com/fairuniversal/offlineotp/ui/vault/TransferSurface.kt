package com.fairuniversal.offlineotp.ui.vault

import androidx.compose.runtime.Composable
import com.fairuniversal.offlineotp.ui.unlock.NewVaultRestoreDialog

/** Ephemeral presentation requests, not engine state or saved drafts. Hosts supply guarded
 * effects and capability/wording values; secrets remain in the common leaf forms. Ordinary
 * classes deliberately avoid value-bearing generated diagnostic strings.
 */
sealed interface TransferSurface {
    class BackupExport(
        val inputKey: Any,
        val busy: Boolean,
        val error: String?,
        val onSubmit: (String, String) -> Unit,
        val onDismiss: () -> Unit,
        val onSnapshot: (() -> Unit)? = null,
        val onMigrateAndSnapshot: ((String) -> Unit)? = null,
        val title: String? = null,
        val description: String? = null,
        val strings: BackupDialogStrings = BackupDialogWording.of()
    ) : TransferSurface

    class Restore(
        val inputKey: Any,
        val busy: Boolean,
        val count: Int?,
        val failed: Boolean,
        val onDecode: (String) -> Unit,
        val onConfirm: (Boolean) -> Unit,
        val onDismiss: () -> Unit,
        val onDecodeSelected: ((String, String) -> Unit)? = null,
        val errorText: String? = null,
        val decodeDescription: String? = null,
        val strings: BackupDialogStrings = BackupDialogWording.of()
    ) : TransferSurface

    class Archive(
        val labels: List<String>,
        val onSelect: (Int) -> Unit,
        val onDismiss: () -> Unit,
        val strings: ArchiveExportStrings = ArchiveExportWording.of()
    ) : TransferSurface

    class Password(
        val groups: List<String>,
        val foreign: Int,
        val archives: Int,
        val onSelect: (Int) -> Unit,
        val onDismiss: () -> Unit,
        val strings: PasswordExportStrings = PasswordExportWording.of()
    ) : TransferSurface

    class Preferences(
        val inputKey: Any,
        val onConfirm: (Boolean) -> Unit,
        val onDismiss: () -> Unit,
        val allowBackupPassword: Boolean = false,
        val errorText: String? = null,
        val detail: String = "",
        val busy: Boolean = false,
        val strings: PreferencesExportStrings = PreferencesExportWording.of(),
        val progress: SharedProgressStrings = SharedProgressWording.of()
    ) : TransferSurface

    class SshBoss(
        val inputKey: Any,
        val choices: List<String>,
        val busy: Boolean,
        val error: String?,
        val onSubmit: (Set<Int>, Boolean, String, String) -> Unit,
        val onDismiss: () -> Unit,
        val strings: SshBossExportStrings = SshBossExportWording.of()
    ) : TransferSurface
    class NewVault(
        val backupName: String?,
        val busy: Boolean,
        val error: String?,
        val onChooseBackup: () -> Unit,
        val allowChooseBackup: Boolean = true,
        val onRestore: (String, String, String) -> Unit,
        val onDismiss: () -> Unit,
        val onRestoreSelected: ((String, String, String, String) -> Unit)? = null,
        val knownNewPassword: String? = null,
        val strings: BackupDialogStrings = BackupDialogWording.of()
    ) : TransferSurface

}

/** Common selection and argument assembly for this presentation family. */
@Composable
fun TransferSurfaceContent(surface: TransferSurface) {
    when (surface) {
        is TransferSurface.NewVault -> NewVaultRestoreDialog(
            backupName = surface.backupName,
            busy = surface.busy,
            error = surface.error,
            onChooseBackup = surface.onChooseBackup,
            allowChooseBackup = surface.allowChooseBackup,
            onRestore = surface.onRestore,
            onDismiss = surface.onDismiss,
            onRestoreSelected = surface.onRestoreSelected,
            knownNewPassword = surface.knownNewPassword,
            strings = surface.strings
        )
        is TransferSurface.BackupExport -> EncryptedExportDialog(
            inputKey = surface.inputKey,
            busy = surface.busy,
            error = surface.error,
            onSubmit = surface.onSubmit,
            onDismiss = surface.onDismiss,
            onSnapshot = surface.onSnapshot,
            onMigrateAndSnapshot = surface.onMigrateAndSnapshot,
            title = surface.title,
            description = surface.description,
            strings = surface.strings
        )
        is TransferSurface.Restore -> EncryptedRestoreDialog(
            inputKey = surface.inputKey,
            busy = surface.busy,
            count = surface.count,
            failed = surface.failed,
            onDecode = surface.onDecode,
            onConfirm = surface.onConfirm,
            onDismiss = surface.onDismiss,
            onDecodeSelected = surface.onDecodeSelected,
            errorText = surface.errorText,
            decodeDescription = surface.decodeDescription,
            strings = surface.strings
        )
        is TransferSurface.Archive -> ArchiveExportDialog(
            labels = surface.labels,
            onSelect = surface.onSelect,
            onDismiss = surface.onDismiss,
            strings = surface.strings
        )
        is TransferSurface.Password -> PasswordExportDialog(
            groups = surface.groups,
            foreign = surface.foreign,
            archives = surface.archives,
            onSelect = surface.onSelect,
            onDismiss = surface.onDismiss,
            strings = surface.strings
        )
        is TransferSurface.Preferences -> PreferencesExportDialog(
            inputKey = surface.inputKey,
            onConfirm = surface.onConfirm,
            onDismiss = surface.onDismiss,
            allowBackupPassword = surface.allowBackupPassword,
            errorText = surface.errorText,
            detail = surface.detail,
            busy = surface.busy,
            strings = surface.strings,
            progress = surface.progress
        )
        is TransferSurface.SshBoss -> SshBossExportDialog(
            inputKey = surface.inputKey,
            choices = surface.choices,
            busy = surface.busy,
            error = surface.error,
            onSubmit = surface.onSubmit,
            onDismiss = surface.onDismiss,
            strings = surface.strings
        )
    }
}
