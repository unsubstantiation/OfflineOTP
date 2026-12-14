package com.fairuniversal.offlineotp.ui.portable

import com.fairuniversal.offlineotp.domain.AutomaticBackupRetention

/** Semantic identities and order, independent of native enum ordinals and resource arrays. */
enum class ChoiceSettingsKind(val title: String, val values: List<String>, val introduction: String = "") {
    LANGUAGE("Language", listOf("system", "ast", "in", "ca", "de", "en", "es", "eu", "fr", "gl", "it", "hu",
        "nl", "pl", "pt_BR", "sk", "sl", "sv", "tr", "cs", "el", "ru", "uk", "bg", "sr", "iw", "ar", "fa", "hi", "ja", "zh_CN", "zh_TW")),
    THEME_MODE("Theme mode", listOf("auto", "manual")),
    THEME("Theme", listOf("light", "dark", "black")),
    BLACK_AUTO("Black theme in automatic mode", listOf("false", "true")),
    SINGLE_TAP("Single tap", listOf("NOTHING", "REVEAL", "COPY", "COPY_BACKGROUND", "SEND_KEYSTROKES")),
    DOUBLE_TAP("Double tap", SINGLE_TAP.values),
    SPECIAL_FEATURES("Special features", listOf("false", "true"),
        "Enable the special features? They add screenshot support and a KeyStore reset option."),
    AUTO_BACKUP_MODE("Automatic backups", listOf("off", "new_entries", "all_edits")),
    BACKUP_RETENTION("Automatic backup retention", AutomaticBackupRetention.KEEP_CHOICES.map { it.toString() },
        "Only this app's automatic backups are pruned. Manual exports and other files are kept.");

    val recreatesWindow: Boolean get() = this in setOf(LANGUAGE, THEME_MODE, THEME, BLACK_AUTO)
    fun enabled(automaticThemeSupported: Boolean, themeMode: String): Boolean = when (this) {
        THEME_MODE -> automaticThemeSupported
        BLACK_AUTO -> automaticThemeSupported && themeMode == "auto"
        THEME -> !automaticThemeSupported || themeMode != "auto"
        else -> true
    }
    fun optionEnabled(value: String, automaticBackupReady: Boolean): Boolean =
        value in values && (this != AUTO_BACKUP_MODE || value == "off" || automaticBackupReady)

    companion object {
        fun fromRoute(route: String): ChoiceSettingsKind? = when (route) {
            "language" -> LANGUAGE; "themeMode" -> THEME_MODE; "theme" -> THEME; "blackAuto" -> BLACK_AUTO
            "singleTap" -> SINGLE_TAP; "doubleTap" -> DOUBLE_TAP; "backupRetention" -> BACKUP_RETENTION
            "autoBackupMode" -> AUTO_BACKUP_MODE
            "specialFeatures" -> SPECIAL_FEATURES
            else -> null
        }
    }
}

interface ChoiceSettingsPort {
    fun generation(): Long
    fun authorized(): Boolean
    fun read(kind: ChoiceSettingsKind): String
    /** Resource catalog keyed by semantic value. Null means the native catalog is malformed. */
    fun labels(kind: ChoiceSettingsKind): Map<String, String>?
    fun save(kind: ChoiceSettingsKind, value: String): Boolean
    /** Native capability snapshot only. Missing capability is fail-closed. */
    fun automaticBackupReady(): Boolean = false
}

class ChoiceSettingsStrings(
    val title: String,
    val introduction: String = "",
    val save: String = "OK",
    val cancel: String = "Cancel",
    val saveFailed: String = "Could not save settings. Please try again.",
    val requirements: String = "Configure an encrypted backup destination and password before enabling automatic backups."
)

/** Common option schema, draft, admission, validation, persistence failure/retry and completion. */
class ChoiceSettingsFlow(
    val kind: ChoiceSettingsKind,
    private val port: ChoiceSettingsPort,
    val strings: ChoiceSettingsStrings = ChoiceSettingsStrings(kind.title, kind.introduction)
) {
    private val generation = port.generation()
    private val labels = port.labels(kind)?.toMap()
    val available: Boolean = labels != null && labels.keys == kind.values.toSet() && labels.values.all { it.isNotBlank() }
    val items: List<String> = if (available) kind.values.map { labels!!.getValue(it) } else emptyList()
    private val backupReadyAtOpen = kind != ChoiceSettingsKind.AUTO_BACKUP_MODE || port.automaticBackupReady()
    val enabledIndices: Set<Int> = kind.values.indices.filter { kind.optionEnabled(kind.values[it], backupReadyAtOpen) }.toSet()
    val introduction: String get() = if (kind == ChoiceSettingsKind.AUTO_BACKUP_MODE && !backupReadyAtOpen)
        strings.requirements else strings.introduction
    private val originalValue = port.read(kind)
    var selectedIndex: Int = kind.values.indexOf(originalValue)
        private set
    var error: String = ""
        private set
    var submitting: Boolean = false
        private set
    private var closed = false
    /** Native recreation is necessary only for a changed, successfully saved appearance value. */
    val recreateWindowOnSave: Boolean get() = kind.recreatesWindow && kind.values.getOrNull(selectedIndex) != originalValue

    private fun live() = port.authorized() && !closed && generation == port.generation()

    fun submit(index: Int): Boolean {
        if (closed || submitting || !available || index !in enabledIndices) return false
        submitting = true
        try {
            if (!live()) return false
            selectedIndex = index
            if (kind == ChoiceSettingsKind.AUTO_BACKUP_MODE) {
                val ready = port.automaticBackupReady()
                // A readiness capability may synchronously revoke this form or its session.
                if (!live()) return false
                if (!kind.optionEnabled(kind.values[index], ready)) {
                    error = strings.requirements
                    return false
                }
            }
            error = ""
            val saved = try { port.save(kind, kind.values[index]) } catch (_: Exception) { false }
            // Admission may synchronously close/revoke this form, even after a failed write.
            val accepted = live()
            if (!accepted) return false
            if (!saved) { error = strings.saveFailed; return false }
            closed = true
            return true
        } finally { submitting = false }
    }

    fun close() { closed = true }
}
