package com.fairuniversal.offlineotp.ui.vault

import com.fairuniversal.offlineotp.ui.portable.ComposeLocales

/** Locale-resolved wording for the shared backup/restore dialogs. */
object BackupDialogWording {
    fun of(locale: String?): BackupDialogStrings {
        val d = BackupDialogStrings()
        fun t(key: String, fallback: String) = ComposeLocales.of(locale, key) ?: fallback
        return BackupDialogStrings(
            restoreTitle = t("compose_backup_restore_title", d.restoreTitle),
            decodeDescription = t("compose_backup_decode_description", d.decodeDescription),
            decodeSelectedDescription = t("compose_backup_decode_selected_description", d.decodeSelectedDescription),
            vaultCopyPasswordHint = t("compose_backup_vault_copy_password_hint", d.vaultCopyPasswordHint),
            exportPasswordHint = t("compose_backup_export_password_hint", d.exportPasswordHint),
            backupPasswordField = t("compose_backup_password_field", d.backupPasswordField),
            entryCount = { count ->
                val p = ComposeLocales.of(locale, "compose_backup_entry_count")
                if (p != null) p.replace("%1$d", count.toString()) else d.entryCount(count)
            },
            decrypting = t("compose_backup_decrypting", d.decrypting),
            restoreFailure = t("compose_backup_restore_failure", d.restoreFailure),
            openBackup = t("compose_backup_open", d.openBackup),
            replaceAllEntries = t("compose_backup_replace_all_entries", d.replaceAllEntries),
            mergeEntries = t("compose_backup_merge_entries", d.mergeEntries),
            cancel = t("button_cancel", d.cancel),
            sourceFormatTitle = t("compose_backup_source_format_title", d.sourceFormatTitle),
            formatAuto = t("compose_backup_format_auto", d.formatAuto),
            formatCurrent = t("compose_backup_format_current", d.formatCurrent),
            formatAndOtp = t("compose_backup_format_andotp", d.formatAndOtp),
            selected = { title ->
                val p = ComposeLocales.of(locale, "compose_backup_selected")
                if (p != null) p.replace("%1\$s", title) else d.selected(title)
            },
            mergeDisclosure = t("compose_backup_merge_disclosure", d.mergeDisclosure),
            mergeSelected = t("compose_backup_merge_selected", d.mergeSelected),
            merge = t("compose_backup_merge", d.merge),
            replaceSelected = t("compose_backup_replace_selected", d.replaceSelected),
            replaceAllCurrent = t("compose_backup_replace_all_current", d.replaceAllCurrent),
            replaceWarning = t("compose_backup_replace_warning", d.replaceWarning),
            exportTitle = t("compose_backup_export_title", d.exportTitle),
            exportDescription = t("compose_backup_export_description", d.exportDescription),
            fullVaultCopyNote = t("compose_backup_full_vault_copy_note", d.fullVaultCopyNote),
            saveFullVaultCopy = t("compose_backup_save_full_vault_copy", d.saveFullVaultCopy),
            migrateLegacyFirst = t("compose_backup_migrate_legacy_first", d.migrateLegacyFirst),
            migrateNote = t("compose_backup_migrate_note", d.migrateNote),
            currentRecoveryPassword = t("compose_backup_current_recovery_password", d.currentRecoveryPassword),
            migrateAndSave = t("compose_backup_migrate_and_save", d.migrateAndSave),
            orSeparateExport = t("compose_backup_or_separate_export", d.orSeparateExport),
            confirmPasswordField = t("compose_backup_confirm_password_field", d.confirmPasswordField),
            exportWorking = t("compose_backup_export_working", d.exportWorking),
            exportAction = t("compose_backup_export_action", d.exportAction),
            modeTitle = t("compose_backup_mode_title", d.modeTitle),
            modeBody = t("compose_backup_mode_body", d.modeBody),
            chooseToReplace = t("compose_backup_choose_to_replace", d.chooseToReplace),
            chooseToMerge = t("compose_backup_choose_to_merge", d.chooseToMerge),
            newVaultTitle = t("compose_backup_new_vault_title", d.newVaultTitle),
            newVaultNote = t("compose_backup_new_vault_note", d.newVaultNote),
            chooseFullBackup = t("compose_backup_new_vault_choose", d.chooseFullBackup),
            noBackupSelected = t("compose_backup_new_vault_none_selected", d.noBackupSelected),
            selectedBackupName = t("compose_backup_new_vault_selected", d.selectedBackupName),
            newVaultPasswordField = t("compose_backup_new_vault_password_field", d.newVaultPasswordField),
            confirmNewVaultPasswordField = t("compose_backup_new_vault_confirm_field", d.confirmNewVaultPasswordField),
            newVaultRestore = t("compose_backup_new_vault_action", d.newVaultRestore),
            restoring = t("compose_backup_new_vault_restoring", d.restoring),
        )
    }
}
