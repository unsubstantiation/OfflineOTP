package com.fairuniversal.offlineotp.ui

import android.content.Context
import com.fairuniversal.offlineotp.R
import com.fairuniversal.offlineotp.ui.vault.BackupDialogStrings

/**
 * The Android face of the shared restore dialogs.
 *
 * [BackupDialogStrings] declares the messages beside the dialogs with the English text as the
 * default, because `:ui-foundation` may not depend on `:ui-model`. This resolves them from the
 * resources, so the restore flow — the longest, most normative copy in the app — is translated.
 *
 * One field reuses an existing name (`button_cancel`); the rest are `compose_backup_*` in
 * `values/strings_compose.xml`. The count and the "— selected" marker carry `%1$d`/`%1$s` so a
 * translation can move them. Parity is checked by `scripts/tests/test_backup_dialog_strings.py`.
 */
object AndroidBackupDialogStrings {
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
            formatVaultCopy = res.getString(R.string.compose_backup_format_vault_copy),
            formatPreviousPortable = res.getString(R.string.compose_backup_format_previous_portable),
            formatAndOtp = res.getString(R.string.compose_backup_format_andotp),
            selected = { title -> res.getString(R.string.compose_backup_selected, title) },
            andOtpEncodingTitle = res.getString(R.string.compose_backup_andotp_encoding_title),
            encodingEncrypted = res.getString(R.string.compose_backup_encoding_encrypted),
            encodingPlain = res.getString(R.string.compose_backup_encoding_plain),
            encodingPre063 = res.getString(R.string.compose_backup_encoding_pre063),
            pre063Warning = res.getString(R.string.compose_backup_pre063_warning),
            plainWarning = res.getString(R.string.compose_backup_plain_warning),

            mergeDisclosure = res.getString(R.string.compose_backup_merge_disclosure),
            mergeSelected = res.getString(R.string.compose_backup_merge_selected),
            merge = res.getString(R.string.compose_backup_merge),
            replaceSelected = res.getString(R.string.compose_backup_replace_selected),
            replaceAllCurrent = res.getString(R.string.compose_backup_replace_all_current),
            replaceWarning = res.getString(R.string.compose_backup_replace_warning),

            modeTitle = res.getString(R.string.compose_backup_mode_title),
            modeBody = res.getString(R.string.compose_backup_mode_body),
            chooseToReplace = res.getString(R.string.compose_backup_choose_to_replace),
            chooseToMerge = res.getString(R.string.compose_backup_choose_to_merge)
        )
    }
}
