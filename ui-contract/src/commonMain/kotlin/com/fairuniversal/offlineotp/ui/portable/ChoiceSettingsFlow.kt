package com.fairuniversal.offlineotp.ui.portable

import com.fairuniversal.offlineotp.domain.AutomaticBackupRetention

/** Semantic identities and order, independent of native enum ordinals and resource arrays. */
enum class ChoiceSettingsKind(val title: String, val values: List<String>, val introduction: String = "") {
    LANGUAGE("Language", listOf("system", "ast", "in", "ca", "de", "en", "es", "eu", "fr", "gl", "it", "hu",
        "nl", "pl", "pt_BR", "sk", "sl", "sv", "tr", "cs", "el", "ru", "uk", "bg", "sr", "iw", "ar", "fa", "hi", "ja", "zh_CN", "zh_TW")),
    SINGLE_TAP("Single tap", PortableTapMode.entries.map { it.name }),
    DOUBLE_TAP("Double tap", SINGLE_TAP.values),
    AUTO_BACKUP_MODE("Automatic backup", AutomaticBackupMode.entries.map { it.word },
        ChoiceSettingsDefaults.AUTO_BACKUP_INTRODUCTION),
    BACKUP_RETENTION(ChoiceSettingsDefaults.BACKUP_RETENTION_TITLE, AutomaticBackupRetention.KEEP_CHOICES.map { it.toString() },
        ChoiceSettingsDefaults.BACKUP_RETENTION_INTRODUCTION);

    /** Where the translations of the title and introduction live. */
    val titleKey: String get() = when (this) {
        LANGUAGE -> "settings_title_lang"
        SINGLE_TAP -> "settings_title_tap_single"
        DOUBLE_TAP -> "settings_title_tap_double"
        AUTO_BACKUP_MODE -> "settings_title_auto_backup_password_enc"
        BACKUP_RETENTION -> "settings_title_auto_backup_keep"
    }
    val introductionKey: String? get() = when (this) {
        AUTO_BACKUP_MODE -> "settings_desc_auto_backup_password_enc"
        BACKUP_RETENTION -> "settings_desc_auto_backup_keep"
        else -> null
    }
    val gesture: Boolean get() = this == SINGLE_TAP || this == DOUBLE_TAP

    /** Only the language choice requires a host recreation. */
    val recreatesWindow: Boolean get() = this == LANGUAGE
    fun optionEnabled(value: String, automaticBackupReady: Boolean): Boolean =
        value in values && (this != AUTO_BACKUP_MODE || value == "off" || automaticBackupReady)

    companion object {
        fun fromRoute(route: String): ChoiceSettingsKind? = when (route) {
            "language" -> LANGUAGE
            "singleTap" -> SINGLE_TAP; "doubleTap" -> DOUBLE_TAP; "backupRetention" -> BACKUP_RETENTION
            "autoBackupMode" -> AUTO_BACKUP_MODE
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
    /** Whether this system cannot carry out [value]; the option stays visible and says so. */
    fun unavailable(kind: ChoiceSettingsKind, value: String): Boolean = false
}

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
    private val unavailable: Set<Int> = kind.values.indices.filter { port.unavailable(kind, kind.values[it]) }.toSet()
    val enabledIndices: Set<Int> = kind.values.indices.filter {
        it !in unavailable && kind.optionEnabled(kind.values[it], backupReadyAtOpen) }.toSet()
    val introduction: String get() = when {
        kind == ChoiceSettingsKind.AUTO_BACKUP_MODE && !backupReadyAtOpen -> strings.requirements
        unavailable.isNotEmpty() -> (listOf(strings.introduction) + unavailable.sorted().map { "${items.getOrElse(it) { "" }}: ${strings.unavailable}" })
            .filter { it.isNotEmpty() }.joinToString("\n")
        else -> strings.introduction
    }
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
