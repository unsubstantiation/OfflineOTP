package com.fairuniversal.offlineotp.ui.portable

enum class SecurityProgressWindowEffect { ATTACH, DETACH, NONE }

/** Shared modal/navigation policy. Hosts execute only window attachment and native tasks. */
class SecurityTaskProgress {
    private var closed = false
    private var windowRequested = false
    var attachmentGeneration = 0L
        private set
    private val activeSources = mutableSetOf<SecurityOperation>()
    val running: Boolean get() = activeSources.isNotEmpty()
    val canNavigate: Boolean get() = !closed && !running
    val title = SecurityOperationText.TITLE
    val message = SecurityOperationText.WORKING

    fun update(taskRunning: Boolean, source: SecurityOperation = SecurityOperation.ENCRYPTION): SecurityProgressWindowEffect {
        if (closed) return SecurityProgressWindowEffect.NONE
        if (taskRunning) activeSources.add(source) else activeSources.remove(source)
        return when {
            running && !windowRequested -> { windowRequested = true; attachmentGeneration++; SecurityProgressWindowEffect.ATTACH }
            !running && windowRequested -> { windowRequested = false; SecurityProgressWindowEffect.DETACH }
            else -> SecurityProgressWindowEffect.NONE
        }
    }
    /** Window loss is not task completion and must not enable navigation. */
    fun detached(attachment: Long = attachmentGeneration) {
        if (attachment == attachmentGeneration) windowRequested = false
    }
    /** Teardown is terminal: late native callbacks cannot reopen progress or navigation. */
    fun close() { closed = true; activeSources.clear(); windowRequested = false }
}
