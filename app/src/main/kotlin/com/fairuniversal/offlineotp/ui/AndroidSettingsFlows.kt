package com.fairuniversal.offlineotp.ui

import android.content.Context
import com.fairuniversal.offlineotp.R
import com.fairuniversal.offlineotp.Utilities.*
import com.fairuniversal.offlineotp.ui.portable.*

/**
 * Android's half of the shared settings dialogs: where each value is stored, and which session may
 * write it. The dialogs themselves, their words and their rules are [SettingsFlows].
 */
object AndroidSettingsFlows {
    private val keys: Map<StoredSetting, Int> = mapOf(
        StoredSetting.PANIC to R.string.settings_key_panic,
        StoredSetting.ALLOW_SCREENSHOTS to R.string.settings_key_enable_screenshot,
        StoredSetting.HIDE_IN_APP_SWITCHER to R.string.settings_key_hide_in_app_switcher,
        StoredSetting.RELOCK_ON_SCREEN_OFF to R.string.settings_key_relock_screen_off,
        StoredSetting.BLOCK_ACCESSIBILITY to R.string.settings_key_block_accessibility,
        StoredSetting.BLOCK_AUTOFILL to R.string.settings_key_block_autofill,
        StoredSetting.AUTO_UNLOCK_AFTER_AUTOFILL to R.string.settings_key_auto_unlock_after_autofill,
        StoredSetting.MINIMIZE_ON_COPY to R.string.settings_key_minimize_on_copy,
        StoredSetting.FOCUS_SEARCH_ON_START to R.string.settings_key_focus_search_on_start,
        StoredSetting.HIDE_GLOBAL_TIMEOUT to R.string.settings_key_hide_global_timeout,
        StoredSetting.APPEND_DATE_TIME to R.string.settings_key_backup_append_date_time,
        StoredSetting.ASK_FOR_DESTINATION to R.string.settings_key_backup_ask,
        StoredSetting.LANGUAGE to R.string.settings_key_lang,
        StoredSetting.SINGLE_TAP to R.string.settings_key_tap_single,
        StoredSetting.DOUBLE_TAP to R.string.settings_key_tap_double,
        StoredSetting.AUTO_BACKUP_MODE to R.string.settings_key_auto_backup_password_enc)

    /** [whileWriting] surrounds each write, so a window can hold back its own reaction to the change. */
    fun of(context: Context, settings: Settings, isAuthorized: () -> Boolean,
           whileWriting: (() -> Boolean) -> Boolean = { it() }): SettingsFlows {
        val epoch = VaultSession.generation()
        fun live() = isAuthorized() && VaultSession.isCurrent(epoch) && VaultSession.getKey() != null
        fun locked(write: () -> Boolean): Boolean = synchronized(VaultSession.MutationLock) { live() && whileWriting(write) }
        return SettingsFlows(object : SettingsStorage {
            override fun generation() = VaultSession.generation()
            override fun authorized() = live()
            override fun read(setting: StoredSetting) = readText(context, settings, setting)
            override fun write(values: Map<StoredSetting, String>) = locked { writeTexts(context, settings, values) }
        }, object : BackupSettingsStorage {
            override fun ready() = BackupHelper.autoBackupType(context) == Constants.BackupType.ENCRYPTED
            // Backups follow a saved change here, so the stored mode is all there is to start or stop.
            override fun modeChanged(mode: AutomaticBackupMode) = true
            override fun keep() = settings.getAutoBackupKeepCount()
            override fun saveKeep(keep: Int) = locked { settings.applyBackupRetention(context, keep) }
            override fun source() = when {
                LoginBackupPolicy.usesVaultCopy(context) -> BackupPasswordSource.VAULT_COPY
                LoginBackupPolicy.usesLoginPassword(context) -> BackupPasswordSource.VAULT_PASSWORD
                else -> BackupPasswordSource.SEPARATE_PASSWORD
            }
            override fun saveSource(source: BackupPasswordSource) = locked {
                when (source) {
                    BackupPasswordSource.VAULT_COPY -> settings.applyVaultCopyBackupSource(context)
                    BackupPasswordSource.VAULT_PASSWORD -> settings.applyBackupPasswordSource(context, useLogin = true)
                    BackupPasswordSource.SEPARATE_PASSWORD -> settings.applyBackupPasswordSource(context, useLogin = false)
                }
            }
            override fun savePassword(value: String) = locked { settings.setBackupPassword(value) }
        }, PlatformLimits.of(AppPlatform.ANDROID), AndroidLocale.of(context))
    }

    /** The stored value as the shared table spells it, or null when it was never stored. */
    internal fun readText(context: Context, settings: Settings, setting: StoredSetting): String? {
        val key = context.getString(keys.getValue(setting))
        return when (val value = (settings.preferenceStore().getAll() ?: emptyMap<String, Any>())[key]) {
            null -> null
            is Set<*> -> value.joinToString("\n")
            else -> value.toString()
        }
    }

    internal fun writeTexts(context: Context, settings: Settings, values: Map<StoredSetting, String>): Boolean {
        val editor = settings.preferenceStore().edit()
        for ((setting, value) in values) {
            val key = context.getString(keys.getValue(setting))
            when {
                setting == StoredSetting.PANIC -> editor.putStringSet(key, StoredSettings.words(value))
                setting.flag -> editor.putBoolean(key, value.toBooleanStrict())
                else -> editor.putString(key, value)
            }
        }
        return editor.commit()
    }

    /** The keys whose listener recreates the window; a shared dialog does that itself once it has closed. */
    fun recreatesWindow(context: Context, key: String): Boolean =
        key == PreferencesExport.UI_THEME || key == PreferencesExport.UI_THEME_BLACK_AUTO ||
            key == context.getString(R.string.settings_key_lang)
}
