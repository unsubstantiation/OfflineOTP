package com.fairuniversal.offlineotp.ui.portable

import com.fairuniversal.offlineotp.domain.AutomaticBackupRetention

/** Builds every settings dialog over a host's storage, in one language. */
class SettingsFlows(
    private val storage: SettingsStorage,
    private val backups: BackupSettingsStorage,
    private val limits: PlatformLimits,
    private val locale: String?
) {
    private inner class BooleanPort : BooleanSettingsPort {
        override fun generation() = storage.generation()
        override fun authorized() = storage.authorized()
        override fun fixed(setting: BooleanSetting) = limits.fixed[setting]

        override fun read(kind: BooleanSettingsKind): Map<BooleanSetting, Boolean> {
            val panic = if (kind == BooleanSettingsKind.PANIC) StoredSettings.words(storage.read(StoredSetting.PANIC)) else emptySet()
            return kind.fields.associateWith { field ->
                if (field.policyValue != null) field.policyValue in panic
                else limits.flag(field, storage.read(StoredSetting.valueOf(field.name)))
            }
        }

        override fun save(kind: BooleanSettingsKind, values: Map<BooleanSetting, Boolean>): Boolean =
            storage.authorized() && storage.write(
                if (kind == BooleanSettingsKind.PANIC) mapOf(StoredSetting.PANIC to
                    kind.fields.filter { values[it] == true }.joinToString("\n") { it.policyValue.orEmpty() })
                else values.filterKeys { it !in limits.fixed }.entries
                    .associate { (field, value) -> StoredSetting.valueOf(field.name) to value.toString() })
    }

    private inner class ChoicePort : ChoiceSettingsPort {
        override fun generation() = storage.generation()
        override fun authorized() = storage.authorized()
        override fun automaticBackupReady() = backups.ready()
        override fun unavailable(kind: ChoiceSettingsKind, value: String): Boolean =
            kind.gesture && limits.unavailableTaps.any { it.name == value }

        override fun read(kind: ChoiceSettingsKind): String = when (kind) {
            ChoiceSettingsKind.LANGUAGE -> StoredSettings.language(storage.read(StoredSetting.LANGUAGE))
            ChoiceSettingsKind.SINGLE_TAP, ChoiceSettingsKind.DOUBLE_TAP -> StoredSetting.valueOf(kind.name)
                .let { limits.performed(StoredSettings.tap(it, storage.read(it))).name }
            ChoiceSettingsKind.AUTO_BACKUP_MODE ->
                if (backups.ready()) AutomaticBackupMode.of(storage.read(StoredSetting.AUTO_BACKUP_MODE)).word
                else AutomaticBackupMode.OFF.word
            // A configuration may hold any count; the row shows the nearest one it offers at or below it.
            ChoiceSettingsKind.BACKUP_RETENTION -> backups.keep()
                .let { keep -> AutomaticBackupRetention.KEEP_CHOICES.filter { it <= keep }.maxOrNull() ?: 0 }.toString()
        }

        override fun labels(kind: ChoiceSettingsKind): Map<String, String> = SettingsFlowWording.labels(kind, locale)

        override fun save(kind: ChoiceSettingsKind, value: String): Boolean {
            if (!storage.authorized() || value !in kind.values) return false
            return when (kind) {
                ChoiceSettingsKind.BACKUP_RETENTION -> backups.saveKeep(value.toInt())
                ChoiceSettingsKind.AUTO_BACKUP_MODE ->
                    storage.write(mapOf(StoredSetting.AUTO_BACKUP_MODE to value)) &&
                        backups.modeChanged(AutomaticBackupMode.of(value))
                else -> storage.write(mapOf(StoredSetting.valueOf(kind.name) to value))
            }
        }
    }

    fun booleans(kind: BooleanSettingsKind): BooleanSettingsFlow =
        BooleanSettingsFlow(kind, BooleanPort()) { SettingsFlowWording.word(it, locale) }

    fun choice(kind: ChoiceSettingsKind): ChoiceSettingsFlow =
        ChoiceSettingsFlow(kind, ChoicePort(), SettingsFlowWording.choice(kind, locale))

    fun backupSource(): BackupSourceFlow = BackupSourceFlow(object : BackupSourcePort {
        override fun generation() = storage.generation()
        override fun authorized() = storage.authorized()
        override fun read() = backups.source()
        override fun save(source: BackupPasswordSource) = storage.authorized() && backups.saveSource(source)
    }) { SettingsFlowWording.word(it, locale) }

    fun backupPassword(): BackupPasswordFlow = BackupPasswordFlow(object : BackupPasswordPort {
        override fun generation() = storage.generation()
        override fun authorized() = storage.authorized()
        override fun save(value: String) = storage.authorized() && backups.savePassword(value)
    }) { SettingsFlowWording.word(it, locale) }
}

/** The settings dialogs' words in one language: a translation when one exists, else the English default. */
object SettingsFlowWording {
    private fun t(locale: String?, key: String?, fallback: String): String =
        key?.let { ComposeLocales.of(locale, it) } ?: fallback

    fun word(word: BooleanSettingsText, locale: String?) = t(locale, word.key, word.fallback)
    fun word(word: BackupSourceText, locale: String?) = t(locale, word.key, word.fallback)
    fun word(word: BackupPasswordText, locale: String?) = t(locale, word.key, word.fallback)

    fun choice(kind: ChoiceSettingsKind, locale: String?): ChoiceSettingsStrings = ChoiceSettingsStrings(
        title = t(locale, kind.titleKey, kind.title),
        introduction = t(locale, kind.introductionKey, kind.introduction),
        save = word(BooleanSettingsText.SAVE, locale), cancel = word(BooleanSettingsText.CANCEL, locale),
        saveFailed = word(BooleanSettingsText.SAVE_FAILED, locale),
        unavailable = word(BooleanSettingsText.SYSTEM_DECIDES, locale))

    fun labels(kind: ChoiceSettingsKind, locale: String?): Map<String, String> = when (kind) {
        ChoiceSettingsKind.LANGUAGE -> LANGUAGES + ("system" to PortablePageChrome.systemDefaultLanguage(locale))
        ChoiceSettingsKind.SINGLE_TAP, ChoiceSettingsKind.DOUBLE_TAP ->
            PortableTapMode.entries.associate { it.name to tap(it, locale) }
        ChoiceSettingsKind.AUTO_BACKUP_MODE -> AutomaticBackupMode.entries.associate {
            it.word to t(locale, "settings_entries_auto_backup_password_enc_${it.ordinal}", it.label) }
        ChoiceSettingsKind.BACKUP_RETENTION -> AutomaticBackupRetention.KEEP_CHOICES.associate { keep ->
            keep.toString() to if (keep == 0) "Off (keep everything)" else "Keep $keep" }
    }

    fun tap(mode: PortableTapMode, locale: String?): String =
        t(locale, "settings_entries_tap_${mode.ordinal}", mode.label)

    private val AutomaticBackupMode.label: String get() = when (this) {
        AutomaticBackupMode.OFF -> "Off"
        AutomaticBackupMode.NEW_ENTRIES -> "New Entries"
        AutomaticBackupMode.ALL_EDITS -> "Any Edits"
    }

    private val PortableTapMode.label: String get() = when (this) {
        PortableTapMode.NOTHING -> "Nothing"
        PortableTapMode.REVEAL -> "Reveal/Hide"
        PortableTapMode.COPY -> "Copy"
        PortableTapMode.COPY_BACKGROUND -> "Copy and go to background"
        PortableTapMode.SEND_KEYSTROKES -> "Share as keystrokes"
    }

    /** Each language in its own words, so it can be found by someone who cannot read the current one. */
    private val LANGUAGES: Map<String, String> = mapOf(
        "ast" to "Asturianu", "in" to "Bahasa Indonesia", "ca" to "Català", "de" to "Deutsch",
        "en" to "English", "es" to "Español", "eu" to "Euskara", "fr" to "Français",
        "gl" to "Galego", "it" to "Italiano", "hu" to "Magyar", "nl" to "Nederlands",
        "pl" to "Polski", "pt_BR" to "Português (Brasil)", "sk" to "Slovenčina",
        "sl" to "Slovenščina", "sv" to "Svenska", "tr" to "Türkçe", "cs" to "Čeština",
        "el" to "Ελληνικά", "ru" to "Русский", "uk" to "Українська", "bg" to "български",
        "sr" to "српски", "iw" to "עִברִית", "ar" to "العربية", "fa" to "فارسی",
        "hi" to "हिन्दी", "ja" to "日本語", "zh_CN" to "简体中文", "zh_TW" to "繁體中文"
    )
}
