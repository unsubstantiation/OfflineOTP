package com.fairuniversal.offlineotp.ui

import android.content.Context
import com.fairuniversal.offlineotp.R
import com.fairuniversal.offlineotp.ui.vault.VaultStrings

/**
 * The Android face of the shared wording catalogue.
 *
 * `VaultStrings` carries English defaults so previews, tests and any host without resources render
 * complete sentences. This maps every field onto the Android string resources, the only place the app
 * is translated (thirty-two `values-*` directories), so the shared screen speaks the user's language.
 * Field-by-field parity is checked by `scripts/tests/test_android_vault_strings.py`: a field added to
 * the catalogue without a resource here fails that guard, and a mapped resource whose English text
 * stops matching the default fails too, so an edit cannot silently change what a translation means.
 */
object AndroidVaultStrings {
    fun of(context: Context): VaultStrings {
        val res = context.resources
        return VaultStrings(
            appTitle = res.getString(R.string.app_name),
            tools = res.getString(R.string.menu_main_tools),
            importTools = res.getString(R.string.google_import_button),
            backupTools = res.getString(R.string.compose_backup_tools),
            settingsTools = res.getString(R.string.compose_settings_tools),
            closeTools = res.getString(R.string.compose_close_tools),
            addEntry = res.getString(R.string.button_add),
            addEmailEntry = res.getString(R.string.email_add_title),
            addPasswordEntry = res.getString(R.string.compose_add_password_entry),
            appearance = res.getString(R.string.settings_title_appearance),
            cardLayout = res.getString(R.string.settings_title_card_layout),
            searchFields = res.getString(R.string.menu_main_search_fields),
            hideIssuer = res.getString(R.string.settings_title_hide_issuer),
            autoLock = res.getString(R.string.menu_main_auto_lock),
            automaticBackup = res.getString(R.string.compose_automatic_backup),
            backupTimestamp = res.getString(R.string.compose_backup_timestamp),
            settingsAction = res.getString(R.string.menu_main_settings),
            backupsPage = res.getString(R.string.backup_activity_title),
            aboutApp = res.getString(R.string.compose_about_app),
            emailDetails = res.getString(R.string.compose_email_details),
            importPreferences = res.getString(R.string.compose_import_preferences),
            enrollHardwareUnlock = res.getString(R.string.compose_enroll_hardware_unlock),
            removeHardwareUnlock = res.getString(R.string.compose_remove_hardware_unlock),
            hardwareCopy = res.getString(R.string.compose_hardware_copy),
            hardwareOath = res.getString(R.string.compose_hardware_oath),
            storageLocation = res.getString(R.string.compose_storage_location),
            changePassword = res.getString(R.string.menu_main_change_password),
            exportArchives = res.getString(R.string.compose_export_archives),
            exportPasswords = res.getString(R.string.compose_export_passwords),
            exportEmail = res.getString(R.string.compose_export_email),
            exportThunderbird = res.getString(R.string.compose_export_thunderbird),
            exportPreferences = res.getString(R.string.compose_export_preferences),
            exportLinScp = res.getString(R.string.linscp_export),
            importLinScp = res.getString(R.string.linscp_import),
            importEmail = res.getString(R.string.email_import),
            importThunderbird = res.getString(R.string.compose_import_thunderbird),
            importPasswords = res.getString(R.string.compose_import_passwords),
            importUri = res.getString(R.string.compose_import_uri),
            restoreEncrypted = res.getString(R.string.compose_restore_encrypted),
            exportEncrypted = res.getString(R.string.compose_export_encrypted),
            editEntry = res.getString(R.string.menu_popup_edit),
            searchHint = res.getString(R.string.compose_search_hint),
            lockAction = res.getString(R.string.compose_lock_action),
            sortAction = res.getString(R.string.menu_main_sort),
            clearFilters = res.getString(R.string.compose_clear_filters),
            allTags = res.getString(R.string.button_all_tags),
            tagRuleAny = res.getString(R.string.compose_tag_rule_any),
            tagRuleAll = res.getString(R.string.compose_tag_rule_all),
            tagRuleSingle = res.getString(R.string.compose_tag_rule_single),
            tagRuleDescription = res.getString(R.string.compose_tag_rule_description),
            clearFiltersDescription = res.getString(R.string.compose_clear_filters_description),
            privacyReveal = res.getString(R.string.privacy_reveal),
            privacyHide = res.getString(R.string.privacy_hide),
            moveUp = res.getString(R.string.compose_move_up),
            moveDown = res.getString(R.string.compose_move_down),
            copyContent = res.getString(R.string.compose_copy_content),
            copyAction = res.getString(R.string.button_card_copy),
            copyAccount = res.getString(R.string.compose_copy_account),
            copyPassword = res.getString(R.string.compose_copy_password),
            revealAction = res.getString(R.string.compose_reveal_token),
            hideAction = res.getString(R.string.compose_hide_token),
            entryActions = res.getString(R.string.compose_account_actions),
            deleteAction = res.getString(R.string.compose_delete_action),
            enterPin = res.getString(R.string.menu_popup_establish_pin),
            pinRequired = res.getString(R.string.compose_pin_required),
            codeDescription = { spaced -> res.getString(R.string.compose_code_description, spaced) },
            previousCodeDescription = { spaced ->
                res.getString(R.string.compose_code_previous_description, spaced)
            },
            secondsRemaining = { seconds -> res.getString(R.string.compose_code_seconds, seconds) },
            expiringLabel = res.getString(R.string.compose_expiring_label),
            counterLabel = res.getString(R.string.compose_counter_label),
            nextCode = res.getString(R.string.compose_next_code),
            noCode = res.getString(R.string.compose_no_code),
            unlockTitle = res.getString(R.string.compose_unlock_title),
            passwordLabel = res.getString(R.string.compose_password_label),
            unlockAction = res.getString(R.string.auth_button_unlock),
            unlocking = res.getString(R.string.compose_unlocking),
            emptyTitle = res.getString(R.string.compose_empty_title),
            emptyDescription = res.getString(R.string.compose_empty_description),
            noMatchesTitle = res.getString(R.string.compose_no_matches_title),
            noMatchesDescription = res.getString(R.string.compose_no_matches_description),
            emptyTabTitle = res.getString(R.string.compose_empty_tab_title),
            emptyTabDescription = res.getString(R.string.compose_empty_tab_description),
            tagChipUntagged = res.getString(R.string.compose_tag_chip_untagged),
            entriesSuffix = res.getString(R.string.compose_entries_suffix),
            categoryOtp = res.getString(R.string.tab_otp),
            categoryNotes = res.getString(R.string.tab_notes),
            categoryKeys = res.getString(R.string.tab_ssh_keys),
            categoryPasswords = res.getString(R.string.tab_passwords),
            categoryEmail = res.getString(R.string.tab_email),
            sortUnsorted = res.getString(R.string.menu_sort_none),
            sortIssuer = res.getString(R.string.label_issuer),
            sortLabel = res.getString(R.string.label_label),
            sortLastUsed = res.getString(R.string.menu_sort_last_used),
            sortMostUsed = res.getString(R.string.menu_sort_most_used),
            customPeriod = { seconds -> res.getString(R.string.format_custom_period, seconds) }
        )
    }

    /**
     * The tools entry carries the stored state in its label ("...: On" / "...: Off"), so the caller
     * that knows the setting formats it; the mapper never reads preferences.
     */
    fun backupTimestamp(context: Context, enabled: Boolean): String = context.getString(
        if (enabled) R.string.compose_backup_timestamp_on else R.string.compose_backup_timestamp_off
    )
}
