package com.fairuniversal.offlineotp.ui

import android.content.Context
import com.fairuniversal.offlineotp.R
import com.fairuniversal.offlineotp.Utilities.*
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
                else -> settings.currentAppearanceValue(context, appearancePreference(kind))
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
                    else -> appearancePreference(kind).let { preference ->
                        context.resources.getStringArray(preference.valuesId).toList() to
                            context.resources.getStringArray(preference.entriesId).toList()
                    }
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
                    else -> appearanceWrite { settings.applyAppearanceValue(context, appearancePreference(kind), value) }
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
            ChoiceSettingsKind.THEME_MODE -> R.string.settings_title_theme_mode
            ChoiceSettingsKind.THEME -> R.string.settings_title_theme
            ChoiceSettingsKind.BLACK_AUTO -> R.string.settings_title_theme_black_auto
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

    fun enabled(context: Context, settings: Settings, kind: ChoiceSettingsKind): Boolean =
        kind.enabled(android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q,
            settings.currentAppearanceValue(context, AppearancePreference.THEME_MODE))

    fun isAppearanceKey(context: Context, key: String): Boolean =
        AppearancePreference.entries.any { context.getString(it.keyId) == key }

    private fun appearancePreference(kind: ChoiceSettingsKind): AppearancePreference = when (kind) {
        ChoiceSettingsKind.LANGUAGE -> AppearancePreference.LANGUAGE
        ChoiceSettingsKind.THEME_MODE -> AppearancePreference.THEME_MODE
        ChoiceSettingsKind.THEME -> AppearancePreference.THEME
        ChoiceSettingsKind.BLACK_AUTO -> AppearancePreference.BLACK_AUTO
        else -> error("Not an appearance preference")
    }
}
