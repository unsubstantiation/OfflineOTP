package com.fairuniversal.offlineotp.ui

import android.content.Context
import com.fairuniversal.offlineotp.R
import com.fairuniversal.offlineotp.Utilities.*
import com.fairuniversal.offlineotp.ui.portable.*

/** Resource lookup, typed storage conversion and live-session authority only. */
object AndroidBooleanSettings {
    fun flow(context: Context, settings: Settings, kind: BooleanSettingsKind,
             isAuthorized: () -> Boolean): BooleanSettingsFlow {
        val generation = VaultSession.generation()
        val nativePolicy = when (kind) {
            BooleanSettingsKind.PANIC -> PolicyChecklist.PANIC
            BooleanSettingsKind.BACKUP_BROADCASTS -> PolicyChecklist.BACKUP_BROADCASTS
            else -> null
        }
        val policyLabels = nativePolicy?.let { policy ->
            val (entriesId, valuesId) = when (policy) {
                PolicyChecklist.PANIC -> R.array.settings_entries_panic to R.array.settings_values_panic
                PolicyChecklist.BACKUP_BROADCASTS -> R.array.settings_entries_backup_broadcasts to R.array.settings_values_backup_broadcasts
            }
            val labels = context.resources.getStringArray(entriesId).toList()
            val values = context.resources.getStringArray(valuesId).toList()
            if (labels.size != values.size || values.distinct().size != values.size || values.toSet() != policy.allowed || labels.any { it.isBlank() }) null
            else values.zip(labels).toMap()
        }
        val port = object : BooleanSettingsPort {
            override fun generation(): Long = VaultSession.generation()
            override fun authorized(): Boolean = isAuthorized() && VaultSession.isCurrent(generation) &&
                VaultSession.getKey() != null
            override fun read(kind: BooleanSettingsKind): Map<BooleanSetting, Boolean> = when (kind) {
                BooleanSettingsKind.PANIC, BooleanSettingsKind.BACKUP_BROADCASTS -> {
                    val current = if (kind == BooleanSettingsKind.PANIC) settings.getPanicResponse() else settings.getBackupBroadcasts()
                    if (policyLabels == null) emptyMap() else kind.fields.associateWith { requireNotNull(it.policyValue) in current }
                }
                BooleanSettingsKind.SCREEN_PRIVACY -> settings.currentScreenPrivacy().let { value -> mapOf(
                    BooleanSetting.ALLOW_SCREENSHOTS to value.allowScreenshots, BooleanSetting.HIDE_IN_APP_SWITCHER to value.hideInAppSwitcher, BooleanSetting.RELOCK_ON_SCREEN_OFF to value.relockOnScreenOff) }
                BooleanSettingsKind.INPUT_PROTECTION -> settings.currentInputProtection().let { value -> mapOf(
                    BooleanSetting.BLOCK_ACCESSIBILITY to value.blockAccessibility, BooleanSetting.BLOCK_AUTOFILL to value.blockAutofill, BooleanSetting.AUTO_UNLOCK_AFTER_AUTOFILL to value.autoUnlockAfterAutofill) }
                BooleanSettingsKind.VAULT_BEHAVIOR -> settings.currentVaultBehavior().let { value -> mapOf(
                    BooleanSetting.MINIMIZE_ON_COPY to value.minimizeOnCopy, BooleanSetting.FOCUS_SEARCH_ON_START to value.focusSearchOnStart, BooleanSetting.HIDE_GLOBAL_TIMEOUT to value.hideGlobalTimeout) }
                BooleanSettingsKind.BACKUP_FILES -> settings.currentBackupFileSelection().let { value -> mapOf(
                    BooleanSetting.APPEND_DATE_TIME to value.appendDateTime, BooleanSetting.ASK_FOR_DESTINATION to value.askForDestination) }
            }
            override fun save(kind: BooleanSettingsKind, values: Map<BooleanSetting, Boolean>): Boolean =
                synchronized(VaultSession.MutationLock) {
                    if (!authorized()) return@synchronized false
                    when (kind) {
                        BooleanSettingsKind.PANIC, BooleanSettingsKind.BACKUP_BROADCASTS -> settings.applyPolicyChecklist(
                            context, requireNotNull(nativePolicy), values.filterValues { it }.keys.map { requireNotNull(it.policyValue) }.toSet())
                        BooleanSettingsKind.SCREEN_PRIVACY -> settings.applyScreenPrivacy(context, ScreenPrivacySelection(values.getValue(BooleanSetting.ALLOW_SCREENSHOTS), values.getValue(BooleanSetting.HIDE_IN_APP_SWITCHER), values.getValue(BooleanSetting.RELOCK_ON_SCREEN_OFF)))
                        BooleanSettingsKind.INPUT_PROTECTION -> settings.applyInputProtection(context, InputProtectionSelection(values.getValue(BooleanSetting.BLOCK_ACCESSIBILITY), values.getValue(BooleanSetting.BLOCK_AUTOFILL), values.getValue(BooleanSetting.AUTO_UNLOCK_AFTER_AUTOFILL)))
                        BooleanSettingsKind.VAULT_BEHAVIOR -> settings.applyVaultBehavior(context, VaultBehaviorSelection(values.getValue(BooleanSetting.MINIMIZE_ON_COPY), values.getValue(BooleanSetting.FOCUS_SEARCH_ON_START), values.getValue(BooleanSetting.HIDE_GLOBAL_TIMEOUT)))
                        BooleanSettingsKind.BACKUP_FILES -> settings.applyBackupFileSelection(context, BackupFileSelection(values.getValue(BooleanSetting.APPEND_DATE_TIME), values.getValue(BooleanSetting.ASK_FOR_DESTINATION)))
                    }
                }
        }
        return BooleanSettingsFlow(kind, port) { word ->
            val id = when (word) {
                BooleanSettingsText.PANIC_TITLE -> R.string.settings_title_panic
                BooleanSettingsText.PANIC_INTRO -> R.string.settings_desc_shared_panic
                BooleanSettingsText.BACKUP_BROADCASTS_TITLE -> R.string.settings_title_backup_broadcasts
                BooleanSettingsText.BACKUP_BROADCASTS_INTRO -> R.string.settings_desc_backup_broadcasts
                BooleanSettingsText.PANIC_WIPE_ACCOUNTS, BooleanSettingsText.PANIC_RESET_SETTINGS,
                BooleanSettingsText.ENCRYPTED_BACKUP_BROADCAST -> null
                BooleanSettingsText.SCREEN_PRIVACY_TITLE -> R.string.settings_title_screen_privacy
                BooleanSettingsText.INPUT_PROTECTION_TITLE -> R.string.settings_title_input_protection
                BooleanSettingsText.VAULT_BEHAVIOR_TITLE -> R.string.settings_title_vault_behavior
                BooleanSettingsText.BACKUP_FILES_TITLE -> R.string.settings_title_backup_files
                BooleanSettingsText.SCREEN_PRIVACY_INTRO -> R.string.settings_desc_screen_privacy
                BooleanSettingsText.ALLOW_SCREENSHOTS -> R.string.settings_title_enable_screenshot
                BooleanSettingsText.HIDE_IN_APP_SWITCHER -> R.string.settings_title_hide_in_app_switcher
                BooleanSettingsText.RELOCK_ON_SCREEN_OFF -> R.string.settings_title_relock_screen_off
                BooleanSettingsText.BLOCK_ACCESSIBILITY -> R.string.settings_title_block_accessibility
                BooleanSettingsText.BLOCK_ACCESSIBILITY_DETAIL -> R.string.settings_desc_block_accessibility
                BooleanSettingsText.BLOCK_AUTOFILL -> R.string.settings_title_block_autofill
                BooleanSettingsText.BLOCK_AUTOFILL_DETAIL -> R.string.settings_desc_block_autofill
                BooleanSettingsText.AUTO_UNLOCK_AFTER_AUTOFILL -> R.string.settings_title_auto_unlock_after_autofill
                BooleanSettingsText.AUTO_UNLOCK_AFTER_AUTOFILL_DETAIL -> R.string.settings_desc_auto_unlock_after_autofill
                BooleanSettingsText.MINIMIZE_ON_COPY -> R.string.settings_title_minimize_on_copy
                BooleanSettingsText.MINIMIZE_ON_COPY_DETAIL -> R.string.settings_desc_minimize_on_copy
                BooleanSettingsText.FOCUS_SEARCH_ON_START -> R.string.settings_title_focus_search_on_start
                BooleanSettingsText.FOCUS_SEARCH_ON_START_DETAIL -> R.string.settings_desc_focus_search_on_start
                BooleanSettingsText.HIDE_GLOBAL_TIMEOUT -> R.string.settings_title_hide_global_timeout
                BooleanSettingsText.HIDE_GLOBAL_TIMEOUT_DETAIL -> R.string.settings_desc_hide_global_timeout
                BooleanSettingsText.APPEND_DATE_TIME -> R.string.settings_title_backup_append_date
                BooleanSettingsText.APPEND_DATE_TIME_DETAIL -> R.string.settings_desc_backup_append_date
                BooleanSettingsText.ASK_FOR_DESTINATION -> R.string.settings_title_backup_ask
                BooleanSettingsText.ASK_FOR_DESTINATION_DETAIL -> R.string.settings_desc_backup_ask
                BooleanSettingsText.SAVE -> R.string.button_ok
                BooleanSettingsText.CANCEL -> R.string.button_cancel
                BooleanSettingsText.SAVE_FAILED -> R.string.settings_save_failed
            }
            if (id != null) context.getString(id)
            else policyLabels?.get(requireNotNull(BooleanSetting.valueOf(word.name).policyValue)) ?: word.fallback
        }
    }
}
