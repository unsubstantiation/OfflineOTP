package com.fairuniversal.offlineotp.ui.portable

enum class EntryEditorAction { DETAILS, QR, DELETE, EXPORT_ARCHIVE, SHARE_KEYSTROKES }

class EntryEditorTransition(val target: VaultModalKind, val retainEditor: Boolean)

/** Editor subnavigation rules, independent of model objects and native windows. */
object EntryEditorTransitions {
    fun resolve(kind: EntryEditKind, action: EntryEditorAction): EntryEditorTransition? = when (action) {
        EntryEditorAction.DETAILS -> when (kind) {
            EntryEditKind.MANUAL -> EntryEditorTransition(VaultModalKind.ACTIONS, true)
            EntryEditKind.PASSWORD -> EntryEditorTransition(VaultModalKind.ACTIONS, false)
            EntryEditKind.EMAIL_ACCOUNT -> EntryEditorTransition(VaultModalKind.DETAILS, false)
            else -> null
        }
        EntryEditorAction.QR -> if (kind == EntryEditKind.MANUAL) EntryEditorTransition(VaultModalKind.ACTIONS, true) else null
        EntryEditorAction.SHARE_KEYSTROKES -> if (kind == EntryEditKind.MANUAL) EntryEditorTransition(VaultModalKind.ACTIONS, false) else null
        EntryEditorAction.DELETE -> EntryEditorTransition(VaultModalKind.CONFIRM, false)
        EntryEditorAction.EXPORT_ARCHIVE -> if (kind == EntryEditKind.PASSWORD) EntryEditorTransition(VaultModalKind.TRANSFER, false) else null
    }
}
