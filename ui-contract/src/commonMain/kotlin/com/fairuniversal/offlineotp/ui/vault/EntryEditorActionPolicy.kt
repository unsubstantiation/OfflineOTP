package com.fairuniversal.offlineotp.ui.vault

/** Application-owned editor action visibility/admission. Names are stable entry-kind identifiers,
 * not translated titles. Native effects must still validate the live request, reveal and session.
 */
object EntryEditorActionPolicy {
    private val manualDetailKinds = setOf("TOTP", "HOTP", "MOTP", "STEAM", "SSH_KEY")
    fun creationNavigation(editing: Boolean, busy: Boolean = false): Boolean = !editing && !busy

    fun editActions(editing: Boolean, busy: Boolean = false): Boolean = editing && !busy

    fun manualDetails(editing: Boolean, kind: String, busy: Boolean = false): Boolean =
        editing && !busy && kind in manualDetailKinds

    fun passwordDetails(editing: Boolean, archiveMode: Boolean, busy: Boolean = false): Boolean =
        editing && !busy && !archiveMode

    fun archiveExport(editing: Boolean, archiveMode: Boolean, busy: Boolean = false): Boolean =
        editing && !busy && archiveMode
}
