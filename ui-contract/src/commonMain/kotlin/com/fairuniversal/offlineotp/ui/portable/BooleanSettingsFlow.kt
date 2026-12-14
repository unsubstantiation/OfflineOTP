package com.fairuniversal.offlineotp.ui.portable

/** Semantic preference fields, not native preference keys or presentation indices. */
enum class BooleanSetting(val policyValue: String? = null) { ALLOW_SCREENSHOTS, HIDE_IN_APP_SWITCHER, RELOCK_ON_SCREEN_OFF, BLOCK_ACCESSIBILITY, BLOCK_AUTOFILL, AUTO_UNLOCK_AFTER_AUTOFILL, MINIMIZE_ON_COPY, FOCUS_SEARCH_ON_START, HIDE_GLOBAL_TIMEOUT, APPEND_DATE_TIME, ASK_FOR_DESTINATION, PANIC_WIPE_ACCOUNTS("accounts"), PANIC_RESET_SETTINGS("settings"), ENCRYPTED_BACKUP_BROADCAST("encrypted") }

/** Common wording identities. Native resource adapters translate identities, never order rows. */
enum class BooleanSettingsText(val fallback: String) {
    PANIC_TITLE("Panic response"),
    PANIC_INTRO("Choose the actions to configure for a future panic trigger. Saving this selection does not execute them."),
    PANIC_WIPE_ACCOUNTS("Wipe all accounts"),
    PANIC_RESET_SETTINGS("Reset app settings"),
    BACKUP_BROADCASTS_TITLE("Backup broadcasts"),
    BACKUP_BROADCASTS_INTRO("Configure encrypted backup broadcasts. Saving does not schedule a backup."),
    ENCRYPTED_BACKUP_BROADCAST("Full Encrypted Backups"),
    SCREEN_PRIVACY_TITLE("Screen privacy"),
    INPUT_PROTECTION_TITLE("Accessibility and autofill"),
    VAULT_BEHAVIOR_TITLE("Vault behavior"),
    BACKUP_FILES_TITLE("Backup files and destination"),
    SCREEN_PRIVACY_INTRO("Choose whether screenshots are allowed, previews are hidden in the app switcher, and the vault re-locks when the screen turns off."),
    ALLOW_SCREENSHOTS("Enable screenshots"),
    HIDE_IN_APP_SWITCHER("Hide in the app switcher"),
    RELOCK_ON_SCREEN_OFF("Re-lock on screen off"),
    BLOCK_ACCESSIBILITY("Block accessibility services"),
    BLOCK_ACCESSIBILITY_DETAIL("Hide password fields from accessibility services. Do not enable if you use them."),
    BLOCK_AUTOFILL("Block autofill"),
    BLOCK_AUTOFILL_DETAIL("Block autofill from accessing password fields"),
    AUTO_UNLOCK_AFTER_AUTOFILL("Unlock automatically after autofill"),
    AUTO_UNLOCK_AFTER_AUTOFILL_DETAIL("Unlock after autofill fills the password"),
    MINIMIZE_ON_COPY("Minimize on copy"),
    MINIMIZE_ON_COPY_DETAIL("Minimize the app after copying a token"),
    FOCUS_SEARCH_ON_START("Focus search on app start"),
    FOCUS_SEARCH_ON_START_DETAIL("Focus search when the app opens"),
    HIDE_GLOBAL_TIMEOUT("Hide global timeout bar"),
    HIDE_GLOBAL_TIMEOUT_DETAIL("Hide the global timeout bar shown at the top of the screen"),
    APPEND_DATE_TIME("Append date and time"),
    APPEND_DATE_TIME_DETAIL("Append the current date and time to the suggested backup filename"),
    ASK_FOR_DESTINATION("Ask for filename"),
    ASK_FOR_DESTINATION_DETAIL("Ask for a filename when creating a backup"),
    SAVE("OK"),
    CANCEL("Cancel"),
    SAVE_FAILED("Could not save settings. Please try again.")
}

/** Shared field order, message composition and capability-specific form identity. */
enum class BooleanSettingsKind(val route: String, val title: BooleanSettingsText,
    val fields: List<BooleanSetting>, val paragraphs: List<BooleanSettingsText>) {
    PANIC("panicActions", BooleanSettingsText.PANIC_TITLE,
        listOf(BooleanSetting.PANIC_WIPE_ACCOUNTS, BooleanSetting.PANIC_RESET_SETTINGS),
        listOf(BooleanSettingsText.PANIC_INTRO)),
    BACKUP_BROADCASTS("backupBroadcasts", BooleanSettingsText.BACKUP_BROADCASTS_TITLE,
        listOf(BooleanSetting.ENCRYPTED_BACKUP_BROADCAST), listOf(BooleanSettingsText.BACKUP_BROADCASTS_INTRO)),
    SCREEN_PRIVACY("screenPrivacy", BooleanSettingsText.SCREEN_PRIVACY_TITLE,
        listOf(BooleanSetting.ALLOW_SCREENSHOTS, BooleanSetting.HIDE_IN_APP_SWITCHER, BooleanSetting.RELOCK_ON_SCREEN_OFF),
        listOf(BooleanSettingsText.SCREEN_PRIVACY_INTRO)),
    INPUT_PROTECTION("inputProtection", BooleanSettingsText.INPUT_PROTECTION_TITLE,
        listOf(BooleanSetting.BLOCK_ACCESSIBILITY, BooleanSetting.BLOCK_AUTOFILL, BooleanSetting.AUTO_UNLOCK_AFTER_AUTOFILL),
        listOf(BooleanSettingsText.BLOCK_ACCESSIBILITY_DETAIL, BooleanSettingsText.BLOCK_AUTOFILL_DETAIL, BooleanSettingsText.AUTO_UNLOCK_AFTER_AUTOFILL_DETAIL)),
    VAULT_BEHAVIOR("vaultBehavior", BooleanSettingsText.VAULT_BEHAVIOR_TITLE,
        listOf(BooleanSetting.MINIMIZE_ON_COPY, BooleanSetting.FOCUS_SEARCH_ON_START, BooleanSetting.HIDE_GLOBAL_TIMEOUT),
        listOf(BooleanSettingsText.MINIMIZE_ON_COPY_DETAIL, BooleanSettingsText.FOCUS_SEARCH_ON_START_DETAIL, BooleanSettingsText.HIDE_GLOBAL_TIMEOUT_DETAIL)),
    BACKUP_FILES("backupFiles", BooleanSettingsText.BACKUP_FILES_TITLE,
        listOf(BooleanSetting.APPEND_DATE_TIME, BooleanSetting.ASK_FOR_DESTINATION),
        listOf(BooleanSettingsText.APPEND_DATE_TIME_DETAIL, BooleanSettingsText.ASK_FOR_DESTINATION_DETAIL));

    companion object { fun fromRoute(route: String): BooleanSettingsKind? = entries.firstOrNull { it.route == route } }
}

interface BooleanSettingsPort {
    fun generation(): Long
    fun authorized(): Boolean
    fun read(kind: BooleanSettingsKind): Map<BooleanSetting, Boolean>
    fun save(kind: BooleanSettingsKind, values: Map<BooleanSetting, Boolean>): Boolean
}

/** Native capabilities requested by an accepted save; no effect is invoked from common code. */
class BooleanSettingsEffects(val refreshScreenPrivacy: Boolean, val requestNotificationPermission: Boolean)

/** Whole-form validation, failure retention and single-use completion are shared, not Activity logic. */
class BooleanSettingsFlow(
    private val kind: BooleanSettingsKind,
    private val port: BooleanSettingsPort,
    private val words: (BooleanSettingsText) -> String = { it.fallback }
) {
    private val generation = port.generation()
    private val snapshot = port.read(kind).toMap()
    private val snapshotValid = kind.fields.all { it in snapshot }
    private var values = snapshot.filterKeys { it in kind.fields }
    private var closed = false
    private var submitting = false
    private var error = ""
    /** Effect capability requested only after a successful encrypted-broadcast selection save. */
    private var saved = false
    val requestNotificationPermissionOnSave: Boolean get() = saved &&
        kind == BooleanSettingsKind.BACKUP_BROADCASTS && values[BooleanSetting.ENCRYPTED_BACKUP_BROADCAST] == true
    val effectsOnSave: BooleanSettingsEffects get() = BooleanSettingsEffects(
        saved && kind == BooleanSettingsKind.SCREEN_PRIVACY, requestNotificationPermissionOnSave)
    val state: PortableSurfaceState get() = PortableSurfaceState(
        kind.route, words(kind.title), listOf(PortableSection(
            kind.paragraphs.joinToString("\n\n", transform = words),
            kind.fields.map { field -> PortableRow("choice:${field.name}", words(BooleanSettingsText.valueOf(field.name)),
                kind = PortableRow.KIND_TOGGLE, checked = values[field] == true) }
        )), confirmLabel = words(BooleanSettingsText.SAVE), dismissLabel = words(BooleanSettingsText.CANCEL),
        message = if (snapshotValid) error else words(BooleanSettingsText.SAVE_FAILED),
        showConfirm = snapshotValid, busy = submitting)

    val initialSelected: Set<Int> get() = kind.fields.indices.filter { values[kind.fields[it]] == true }.toSet()

    fun confirmSelection(indices: Set<Int>): Boolean {
        if (indices.any { it !in kind.fields.indices }) return false
        return confirm(indices.sorted().joinToString(",") { kind.fields[it].name })
    }

    private fun live(): Boolean = port.authorized() && !closed && port.generation() == generation

    fun confirm(raw: String): Boolean {
        if (!snapshotValid || closed || submitting || !live()) return false
        val selected = if (raw.isEmpty()) emptyList() else raw.split(',')
        if (selected.distinct().size != selected.size || selected.any { name -> kind.fields.none { it.name == name } }) return false
        values = kind.fields.associateWith { it.name in selected }
        submitting = true
        val saved = try { port.save(kind, values.toMap()) } catch (_: Exception) { false }
        val accepted = live()
        submitting = false
        if (!accepted) return false
        if (saved) { this.saved = true; closed = true; return true }
        error = words(BooleanSettingsText.SAVE_FAILED)
        return false
    }

    fun close() { closed = true }
}
