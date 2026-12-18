package com.fairuniversal.offlineotp.ui.portable

/**
 * Every mutually exclusive form a vault host can put in front of the list.
 *
 * The catalogue is one list for every build, not one list per build: a host that has no form of a
 * given kind dismisses nothing for it, and [VaultModalNavigation] still retires the kinds it does
 * have. `STORAGE`, `LANGUAGE` and `BACKUP` were Android-only prompts while the desktop reached the
 * same settings through its page, which is how the phone could stack a card-display dialog on top of
 * an auto-lock one where the desktop replaced it.
 */
enum class VaultModalKind {
    CREATE, EDIT, DETAILS, COPY, ACTIONS, CONFIRM, AUTO_LOCK, LAYOUT, SEARCH, APPEARANCE, TRANSFER,
    HARDWARE, STORAGE, LANGUAGE, BACKUP,
    /** The settings page's own flows (authentication, encryption, reveal timeout, …). */
    SETTINGS_FLOW
}

interface VaultModalPort {
    fun generation(): Long
    fun authorized(): Boolean
    /** Close only this ephemeral form, retaining native secret disposal and window ownership. */
    fun dismiss(kind: VaultModalKind)
    fun clearFeedback()
}

/** Common replacement sequence for mutually exclusive entry/settings forms. Transfer and hardware
 * workers have distinct cancellation protocols and must not be registered as disposable forms here.
 * UI-executor confined. Cleanup callbacks cannot reenter navigation or lend it to a new session.
 */
class VaultModalNavigation(private val port: VaultModalPort) {
    private var closed = false
    private var replacing = false

    fun open(target: VaultModalKind, show: () -> Unit): Boolean = openInternal(target, false, { true }, show)

    fun fromEditor(kind: EntryEditKind, action: EntryEditorAction, isCurrent: () -> Boolean,
                   show: () -> Unit): Boolean {
        val transition = EntryEditorTransitions.resolve(kind, action) ?: return false
        return openInternal(transition.target, transition.retainEditor, isCurrent, show)
    }

    fun dismissEditor(isCurrent: () -> Boolean): Boolean {
        if (closed || replacing) return false
        replacing = true
        try {
            val generation = port.generation()
            fun current(): Boolean = !closed && port.authorized() && port.generation() == generation && !closed
            if (!current() || !isCurrent() || !current()) return false
            port.dismiss(VaultModalKind.ACTIONS)
            if (!current() || !isCurrent() || !current()) return false
            port.dismiss(VaultModalKind.EDIT)
            return true
        } finally { replacing = false }
    }

    private fun openInternal(target: VaultModalKind, retainEditor: Boolean, eligible: () -> Boolean,
                             show: () -> Unit): Boolean {
        if (closed || replacing) return false
        replacing = true
        try {
            val generation = port.generation()
            fun current(): Boolean = !closed && port.authorized() && port.generation() == generation && !closed
            if (!current() || !eligible() || !current()) return false
            for (kind in VaultModalKind.entries) {
                if (kind == target || (retainEditor && kind == VaultModalKind.EDIT)) continue
                port.dismiss(kind)
                // An overlay retains its editor, so its request must remain current throughout
                // native cleanup. Replacement transitions intentionally retire the editor.
                if (!current() || (retainEditor && (!eligible() || !current()))) return false
            }
            port.clearFeedback()
            if (!current() || (retainEditor && (!eligible() || !current()))) return false
            show()
            return true
        } finally { replacing = false }
    }

    fun close() { closed = true }
}
