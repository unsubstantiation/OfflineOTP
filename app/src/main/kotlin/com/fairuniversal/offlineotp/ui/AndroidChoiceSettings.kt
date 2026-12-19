package com.fairuniversal.offlineotp.ui

import android.content.Context
import com.fairuniversal.offlineotp.R
import com.fairuniversal.offlineotp.Utilities.*
import com.fairuniversal.offlineotp.Utilities.PreferencesExport.UI_THEME
import com.fairuniversal.offlineotp.Utilities.PreferencesExport.UI_THEME_BLACK_AUTO
import com.fairuniversal.offlineotp.ui.portable.*

/** Resource-catalog conversion, typed preference I/O and native authority only. */
object AndroidChoiceSettings {
    fun flow(context: Context, settings: Settings, kind: ChoiceSettingsKind,
             isAuthorized: () -> Boolean,
             appearanceWrite: (() -> Boolean) -> Boolean = { it() }): ChoiceSettingsFlow {
        val epoch = VaultSession.generation()
        val port = object : ChoiceSettingsPort {
            override fun generation() = VaultSession.generation()
            override fun authorized() = isAuthorized() && VaultSession.isCurrent(epoch) && VaultSession.getKey() != null &&
                enabled(context, settings, kind)
            override fun read(kind: ChoiceSettingsKind): String = when (kind) {
                ChoiceSettingsKind.SPECIAL_FEATURES -> settings.getSpecialFeatures().toString()
                ChoiceSettingsKind.SINGLE_TAP -> settings.getTapSingle().name
                ChoiceSettingsKind.DOUBLE_TAP -> settings.getTapDouble().name
                ChoiceSettingsKind.AUTO_BACKUP_MODE -> settings.currentAutoBackupMode().name.lowercase(java.util.Locale.ROOT)
                ChoiceSettingsKind.BACKUP_RETENTION -> settings.getAutoBackupKeepCount().toString()
                ChoiceSettingsKind.LANGUAGE ->
                    AppPreferences.getDefaultSharedPreferences(context).getString(
                        context.getString(R.string.settings_key_lang),
                        context.getString(R.string.settings_default_lang)) ?: context.getString(R.string.settings_default_lang)
            }
            override fun labels(kind: ChoiceSettingsKind): Map<String, String>? {
                val (values, labels) = when (kind) {
                    ChoiceSettingsKind.SPECIAL_FEATURES ->
                        kind.values to listOf(context.getString(R.string.settings_choice_disabled), context.getString(R.string.settings_choice_enabled))
                    ChoiceSettingsKind.SINGLE_TAP, ChoiceSettingsKind.DOUBLE_TAP ->
                        Constants.TapMode.values().map { it.name } to context.resources.getStringArray(R.array.settings_entries_tap).toList()
                    ChoiceSettingsKind.AUTO_BACKUP_MODE ->
                        context.resources.getStringArray(R.array.settings_values_auto_backup_password_enc).toList() to
                            context.resources.getStringArray(R.array.settings_entries_auto_backup_password_enc).toList()
                    ChoiceSettingsKind.BACKUP_RETENTION ->
                        context.resources.getStringArray(R.array.settings_values_auto_backup_keep).toList() to
                            context.resources.getStringArray(R.array.settings_entries_auto_backup_keep).toList()
                    ChoiceSettingsKind.LANGUAGE ->
                        context.resources.getStringArray(R.array.settings_values_lang).toList() to
                            context.resources.getStringArray(R.array.settings_entries_lang).toList()
                }
                if (values.size != labels.size || values.distinct().size != values.size) return null
                return values.zip(labels).toMap()
            }
            override fun automaticBackupReady() = BackupHelper.autoBackupType(context) == Constants.BackupType.ENCRYPTED
            override fun save(kind: ChoiceSettingsKind, value: String): Boolean = synchronized(VaultSession.MutationLock) {
                if (!authorized()) return@synchronized false
                when (kind) {
                    ChoiceSettingsKind.SPECIAL_FEATURES -> settings.applySpecialFeatures(context, value.toBooleanStrict())
                    ChoiceSettingsKind.SINGLE_TAP, ChoiceSettingsKind.DOUBLE_TAP ->
                        settings.applyTapAction(context, kind == ChoiceSettingsKind.DOUBLE_TAP, Constants.TapMode.valueOf(value))
                    ChoiceSettingsKind.AUTO_BACKUP_MODE -> settings.applyAutoBackupMode(context, Constants.AutoBackup.valueOf(value.uppercase(java.util.Locale.ROOT)))
                    ChoiceSettingsKind.BACKUP_RETENTION -> settings.applyBackupRetention(context, value.toInt())
                    ChoiceSettingsKind.LANGUAGE ->
                        appearanceWrite { settings.applyAppearanceValue(context, AppearancePreference.LANGUAGE, value) }
                }
            }
        }
        val titleId = when (kind) {
            ChoiceSettingsKind.SPECIAL_FEATURES -> R.string.about_title_special_features
            ChoiceSettingsKind.SINGLE_TAP -> R.string.settings_title_tap_single
            ChoiceSettingsKind.DOUBLE_TAP -> R.string.settings_title_tap_double
            ChoiceSettingsKind.AUTO_BACKUP_MODE -> R.string.settings_title_auto_backup_password_enc
            ChoiceSettingsKind.BACKUP_RETENTION -> R.string.settings_title_auto_backup_keep
            ChoiceSettingsKind.LANGUAGE -> R.string.settings_title_lang
        }
        return ChoiceSettingsFlow(kind, port, ChoiceSettingsStrings(
            title = context.getString(titleId),
            introduction = when (kind) {
                ChoiceSettingsKind.SPECIAL_FEATURES -> context.getString(R.string.about_dialog_special_features)
                ChoiceSettingsKind.BACKUP_RETENTION -> context.getString(R.string.settings_desc_auto_backup_keep)
                ChoiceSettingsKind.AUTO_BACKUP_MODE -> context.getString(R.string.settings_desc_auto_backup_password_enc)
                else -> ""
            },
            save = context.getString(R.string.button_ok), cancel = context.getString(R.string.button_cancel),
            saveFailed = context.getString(R.string.settings_save_failed),
            requirements = context.getString(R.string.settings_desc_auto_backup_requirements)))
    }

    /** Every choice this host offers is answerable; the appearance switch owns its own keys. */
    fun enabled(context: Context, settings: Settings, kind: ChoiceSettingsKind): Boolean = true

    /**
     * The keys whose listener recreate the common save path defers until the dialog closes: the
     * portable pair the shared switch writes, and the language key the choice dialog writes.
     * Consulted only while [flow] holds `appearanceWrite` open — never for native edits outside it.
     */
    fun isAppearanceKey(context: Context, key: String): Boolean =
        key == UI_THEME || key == UI_THEME_BLACK_AUTO || key == context.getString(R.string.settings_key_lang)
}
