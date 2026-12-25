package com.fairuniversal.offlineotp.ui.portable

/** Selection configures future backups; none of these choices executes a backup. */
enum class BackupPasswordSource { VAULT_PASSWORD, SEPARATE_PASSWORD, VAULT_COPY }

interface BackupSourcePort {
    fun generation(): Long
    fun authorized(): Boolean
    fun read(): BackupPasswordSource
    fun save(source: BackupPasswordSource): Boolean
}
/** Shared source selection. It never stores passwords or performs destructive effects. */
class BackupSourceFlow(private val port: BackupSourcePort,
                       private val words: (BackupSourceText) -> String = { it.fallback }) {
    private val generation = port.generation()
    val choices: List<BackupPasswordSource> = BackupPasswordSource.entries.toList()
    val items: List<String> = choices.map { words(BackupSourceText.valueOf(it.name)) }
    val title: String get() = words(BackupSourceText.TITLE)
    val introduction: String get() = words(BackupSourceText.INTRO)
    val saveLabel: String get() = words(BackupSourceText.SAVE)
    val cancelLabel: String get() = words(BackupSourceText.CANCEL)
    var selectedIndex: Int = choices.indexOf(port.read())
        private set
    var error: String = ""
        private set
    var submitting: Boolean = false
        private set
    private var closed = false
    private fun live(): Boolean = port.authorized() && !closed && port.generation() == generation

    fun submit(index: Int): Boolean {
        if (closed || submitting || index !in choices.indices) return false
        submitting = true
        try {
            if (!live()) return false
            selectedIndex = index
            error = ""
            val saved = try { port.save(choices[index]) } catch (_: Exception) { false }
            if (!live()) return false
            if (!saved) {
                error = words(BackupSourceText.SAVE_FAILED)
                return false
            }
            closed = true
            return true
        } finally { submitting = false }
    }

    fun close() { closed = true }
}
