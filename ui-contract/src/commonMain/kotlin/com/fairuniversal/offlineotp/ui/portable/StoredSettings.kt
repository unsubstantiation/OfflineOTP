package com.fairuniversal.offlineotp.ui.portable

/**
 * The settings the shared dialogs edit: the key each is stored under and its value before anyone sets
 * it. Every app reads this table, so none of them can disagree about a name or a default.
 *
 * Values travel as text: `true`/`false`, a choice's own word, or a set joined by line breaks.
 */
enum class StoredSetting(val key: String, val default: String) {
    PANIC("ui_panic", ""),
    ALLOW_SCREENSHOTS("ui_allow_screenshots", "false"),
    HIDE_IN_APP_SWITCHER("ui_hide_in_app_switcher", "false"),
    RELOCK_ON_SCREEN_OFF("ui_relock_screen_off", "true"),
    BLOCK_ACCESSIBILITY("ui_block_accessibility", "false"),
    BLOCK_AUTOFILL("ui_block_autofill", "false"),
    AUTO_UNLOCK_AFTER_AUTOFILL("ui_auto_unlock_after_autofill", "false"),
    MINIMIZE_ON_COPY("ui_minimize_on_copy", "false"),
    FOCUS_SEARCH_ON_START("ui_focus_search_on_start", "false"),
    HIDE_GLOBAL_TIMEOUT("ui_hide_global_timeout", "false"),
    APPEND_DATE_TIME("ui_backup_append_date_time", "true"),
    ASK_FOR_DESTINATION("ui_backup_ask", "true"),
    LANGUAGE("ui_language", PortableLocale.SYSTEM),
    SINGLE_TAP("ui_tap_single", PortableCardDisplayDefaults.tapSingle.name),
    DOUBLE_TAP("ui_tap_double", PortableCardDisplayDefaults.tapDouble.name),
    AUTO_BACKUP_MODE("ui_backup_auto_mode", AutomaticBackupMode.OFF.word);

    /** Whether the value is a plain yes or no. */
    val flag: Boolean get() = default == "true" || default == "false"
}

/** When an automatic backup follows a saved change. The periodic backup runs in both active modes. */
enum class AutomaticBackupMode(val word: String) {
    OFF("off"), NEW_ENTRIES("new_entries"), ALL_EDITS("all_edits");

    companion object {
        fun of(word: String?): AutomaticBackupMode = entries.firstOrNull { it.word == word?.trim()?.lowercase() } ?: OFF
    }
}

/**
 * A host's settings store and the session that may write to it. The only thing a host supplies for the
 * settings dialogs; everything they show, accept and refuse is decided here.
 */
interface SettingsStorage {
    fun generation(): Long
    fun authorized(): Boolean
    /** The stored text, or null when the setting was never stored. */
    fun read(setting: StoredSetting): String?
    /** Stores every value or none. */
    fun write(values: Map<StoredSetting, String>): Boolean
}

/** The host's automatic-backup configuration. Starting or stopping the session is the host's part. */
interface BackupSettingsStorage {
    /** Whether a destination and a way to encrypt exist, so that backups can be turned on. */
    fun ready(): Boolean
    /** The mode was stored; start or stop the running session to match. */
    fun modeChanged(mode: AutomaticBackupMode): Boolean
    fun keep(): Int
    fun saveKeep(keep: Int): Boolean
    fun source(): BackupPasswordSource
    fun saveSource(source: BackupPasswordSource): Boolean
    /** An empty value clears the separate password. */
    fun savePassword(value: String): Boolean
}

/** Reads one stored setting the way every app must: absent, blank or unknown text is the default. */
object StoredSettings {
    fun flag(setting: StoredSetting, stored: String?): Boolean =
        stored?.trim()?.lowercase()?.toBooleanStrictOrNull() ?: setting.default.toBoolean()

    fun words(stored: String?): Set<String> =
        stored.orEmpty().split('\n').map { it.trim() }.filter { it.isNotEmpty() }.toSet()

    fun tap(setting: StoredSetting, stored: String?): PortableTapMode =
        PortableTapMode.fromName(stored, PortableTapMode.fromName(setting.default))

    /** A stored language no build offers reads as "follow the system". */
    fun language(stored: String?): String =
        stored?.takeIf { it in ChoiceSettingsKind.LANGUAGE.values } ?: StoredSetting.LANGUAGE.default
}
