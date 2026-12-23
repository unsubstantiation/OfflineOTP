package com.fairuniversal.offlineotp.ui

import android.content.Context
import com.fairuniversal.offlineotp.R
import com.fairuniversal.offlineotp.ui.vault.BackupDialogStrings

/**
 * The Android face of the shared restore dialogs.
 *
 * [BackupDialogStrings] declares the messages beside the dialogs with the English text as the
 * default, because `:ui-foundation` may not depend on `:jvm-adapters`. This resolves them from the
 * resources, so the restore flow — the longest, most normative copy in the app — is translated.
 *
 * The first-run restore (`NewVaultRestoreDialog`) shares this value, so its eight messages are here too.
 *
 * Two fields reuse existing names (`button_cancel`, and the restore editor's `Backup password`); the
 * rest are `compose_backup_*` in
 * `values/strings_compose.xml`. The count and the "— selected" marker carry `%1$d`/`%1$s` so a
 * translation can move them. Parity is checked by `scripts/tests/test_backup_dialog_strings.py`.
 */
object AndroidBackupDialogStrings {
    /** Resource adapter only: validation rules and error selection remain common. */
    fun exportWords(context: Context) = com.fairuniversal.offlineotp.ui.portable.VaultControllerStrings(
        backupPasswordMissing = context.getString(R.string.compose_backup_password_missing),
        backupPasswordMismatch = context.getString(R.string.intro_validation_mismatch),
        passwordTooLong = { maximum -> context.getString(R.string.compose_backup_password_too_long, maximum) },
        passwordBrokenCharacter = context.getString(R.string.intro_password_invalid_characters),
        backupWriteFailed = context.getString(R.string.backup_toast_export_failed)
    )

    fun of(context: Context): BackupDialogStrings {
        val res = context.resources
        return BackupDialogStrings(
            restoreTitle = res.getString(R.string.compose_backup_restore_title),
            decodeDescription = res.getString(R.string.compose_backup_decode_description),
            decodeSelectedDescription = res.getString(R.string.compose_backup_decode_selected_description),
            vaultCopyPasswordHint = res.getString(R.string.compose_backup_vault_copy_password_hint),
            exportPasswordHint = res.getString(R.string.compose_backup_export_password_hint),
            backupPasswordField = res.getString(R.string.compose_backup_password_field),
            entryCount = { count -> res.getString(R.string.compose_backup_entry_count, count) },
            decrypting = res.getString(R.string.compose_backup_decrypting),
            restoreFailure = res.getString(R.string.compose_backup_restore_failure),
            openBackup = res.getString(R.string.compose_backup_open),
            replaceAllEntries = res.getString(R.string.compose_backup_replace_all_entries),
            mergeEntries = res.getString(R.string.compose_backup_merge_entries),
            cancel = res.getString(R.string.button_cancel),

            sourceFormatTitle = res.getString(R.string.compose_backup_source_format_title),
            formatAuto = res.getString(R.string.compose_backup_format_auto),
            formatCurrent = res.getString(R.string.compose_backup_format_current),
            formatAndOtp = res.getString(R.string.compose_backup_format_andotp),
            selected = { title -> res.getString(R.string.compose_backup_selected, title) },

            mergeDisclosure = res.getString(R.string.compose_backup_merge_disclosure),
            mergeSelected = res.getString(R.string.compose_backup_merge_selected),
            merge = res.getString(R.string.compose_backup_merge),
            replaceSelected = res.getString(R.string.compose_backup_replace_selected),
            replaceAllCurrent = res.getString(R.string.compose_backup_replace_all_current),
            replaceWarning = res.getString(R.string.compose_backup_replace_warning),

            exportTitle = res.getString(R.string.compose_backup_export_title),
            exportDescription = res.getString(R.string.compose_backup_export_description),
            fullVaultCopyNote = res.getString(R.string.compose_backup_full_vault_copy_note),
            saveFullVaultCopy = res.getString(R.string.compose_backup_save_full_vault_copy),
            migrateLegacyFirst = res.getString(R.string.compose_backup_migrate_legacy_first),
            migrateNote = res.getString(R.string.compose_backup_migrate_note),
            currentRecoveryPassword = res.getString(R.string.compose_backup_current_recovery_password),
            migrateAndSave = res.getString(R.string.compose_backup_migrate_and_save),
            orSeparateExport = res.getString(R.string.compose_backup_or_separate_export),
            confirmPasswordField = res.getString(R.string.compose_backup_confirm_password_field),
            exportWorking = res.getString(R.string.compose_backup_export_working),
            exportAction = res.getString(R.string.compose_backup_export_action),

            modeTitle = res.getString(R.string.compose_backup_mode_title),
            modeBody = res.getString(R.string.compose_backup_mode_body),
            chooseToReplace = res.getString(R.string.compose_backup_choose_to_replace),
            chooseToMerge = res.getString(R.string.compose_backup_choose_to_merge),

            newVaultTitle = res.getString(R.string.compose_backup_new_vault_title),
            newVaultNote = res.getString(R.string.compose_backup_new_vault_note),
            chooseFullBackup = res.getString(R.string.compose_backup_new_vault_choose),
            noBackupSelected = res.getString(R.string.compose_backup_new_vault_none_selected),
            selectedBackupName = res.getString(R.string.compose_backup_new_vault_selected),
            newVaultPasswordField = res.getString(R.string.compose_backup_new_vault_password_field),
            confirmNewVaultPasswordField = res.getString(R.string.compose_backup_new_vault_confirm_field),
            newVaultRestore = res.getString(R.string.compose_backup_new_vault_action),
            restoring = res.getString(R.string.compose_backup_new_vault_restoring)
        )
    }
}
