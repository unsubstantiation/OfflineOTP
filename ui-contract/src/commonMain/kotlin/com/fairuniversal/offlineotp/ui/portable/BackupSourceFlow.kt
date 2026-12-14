package com.fairuniversal.offlineotp.ui.portable

/** Selection configures future backups; none of these choices executes a backup. */
enum class BackupPasswordSource { VAULT_PASSWORD, SEPARATE_PASSWORD, VAULT_COPY }
enum class BackupSourceStage { CHOOSE, REMOVE_LEGACY }

interface BackupSourcePort {
    fun generation(): Long
    fun authorized(): Boolean
    fun read(): BackupPasswordSource
    fun hasLegacyPassword(): Boolean
    /** Native adapter must enforce consent again at its atomic storage boundary. */
    fun save(source: BackupPasswordSource, removeLegacy: Boolean): Boolean
}

enum class BackupSourceText(val fallback: String) {
    TITLE("Backup password source"),
    VAULT_PASSWORD("App password"), SEPARATE_PASSWORD("Separate password"), VAULT_COPY("Full saved vault file copies"),
    INTRO("Full vault copies use the vault recovery password and run after successful saves while unlocked, using the configured destination and retention. Migrate a legacy vault in Backups first. Separate password modes remain exports. No new locked-vault or periodic background job is enabled."),
    REMOVE_TITLE("Remove the old stored backup password?"),
    REMOVE_WARNING("An older version stored a separate backup password on this device. Switching modes removes that stored copy. Older backups still need their original password; make sure you know it before continuing."),
    SAVE("OK"), CANCEL("Cancel"), SAVE_FAILED("Could not save settings. Please try again."),
    REMOVE_FAILED("Could not remove the old stored backup password."),
    MIGRATION_REQUIRED("Full file copies require a self-contained vault. Open Backups and migrate the legacy vault first.")
}

/** Shared source/consent state machine. It never stores passwords or performs destructive effects. */
class BackupSourceFlow(private val port: BackupSourcePort,
                       private val words: (BackupSourceText) -> String = { it.fallback }) {
    private val generation = port.generation()
    val choices: List<BackupPasswordSource> = BackupPasswordSource.entries.toList()
    val items: List<String> = choices.map { words(BackupSourceText.valueOf(it.name)) }
    val title: String get() = words(if (stage == BackupSourceStage.CHOOSE) BackupSourceText.TITLE else BackupSourceText.REMOVE_TITLE)
    val introduction: String get() = words(if (stage == BackupSourceStage.CHOOSE) BackupSourceText.INTRO else BackupSourceText.REMOVE_WARNING)
    val saveLabel: String get() = words(BackupSourceText.SAVE)
    val cancelLabel: String get() = words(BackupSourceText.CANCEL)
    var stage: BackupSourceStage = BackupSourceStage.CHOOSE
        private set
    var selectedIndex: Int = choices.indexOf(port.read())
        private set
    var error: String = ""
        private set
    var submitting: Boolean = false
        private set
    private var closed = false
    private fun live(): Boolean = port.authorized() && !closed && port.generation() == generation

    fun submit(index: Int): Boolean {
        if (closed || submitting || stage != BackupSourceStage.CHOOSE || index !in choices.indices) return false
        submitting = true
        try {
            if (!live()) return false
            selectedIndex = index
            error = ""
            val source = choices[index]
            if (source == BackupPasswordSource.VAULT_PASSWORD) {
                val legacy = try { port.hasLegacyPassword() } catch (_: Exception) {
                    if (live()) error = words(BackupSourceText.SAVE_FAILED)
                    return false
                }
                if (!live()) return false
                if (legacy) { stage = BackupSourceStage.REMOVE_LEGACY; return false }
            }
            return persist(source, removeLegacy = false)
        } finally { submitting = false }
    }

    /** No index or generic save can supply deletion consent; it belongs to this exact form/stage. */
    fun confirmLegacyRemoval(): Boolean {
        if (closed || submitting || stage != BackupSourceStage.REMOVE_LEGACY) return false
        submitting = true
        try {
            if (!live()) return false
            return persist(BackupPasswordSource.VAULT_PASSWORD, removeLegacy = true)
        } finally { submitting = false }
    }

    private fun persist(source: BackupPasswordSource, removeLegacy: Boolean): Boolean {
        val saved = try { port.save(source, removeLegacy) } catch (_: Exception) { false }
        val accepted = live()
        if (!accepted) return false
        if (!saved) {
            error = words(when {
                removeLegacy -> BackupSourceText.REMOVE_FAILED
                source == BackupPasswordSource.VAULT_COPY -> BackupSourceText.MIGRATION_REQUIRED
                else -> BackupSourceText.SAVE_FAILED
            })
            return false
        }
        closed = true
        return true
    }

    fun close() { closed = true }
}
