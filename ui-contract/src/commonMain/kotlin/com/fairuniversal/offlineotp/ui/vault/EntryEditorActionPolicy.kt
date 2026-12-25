package com.fairuniversal.offlineotp.ui.vault

import com.fairuniversal.offlineotp.domain.EntryKindPolicy

/** Application-owned editor action visibility/admission. Names are stable entry-kind identifiers,
 * not translated titles. Native effects must still validate the live request, reveal and session.
 */
object EntryEditorActionPolicy {
    fun creationNavigation(editing: Boolean, busy: Boolean = false): Boolean = !editing && !busy

    fun editActions(editing: Boolean, busy: Boolean = false): Boolean = editing && !busy

    fun manualDetails(editing: Boolean, kind: String, busy: Boolean = false): Boolean =
        editing && !busy && EntryKindPolicy.isManualDetail(kind)

    fun passwordDetails(editing: Boolean, archiveMode: Boolean, busy: Boolean = false): Boolean =
        editing && !busy && !archiveMode

    fun archiveExport(editing: Boolean, archiveMode: Boolean, busy: Boolean = false): Boolean =
        editing && !busy && archiveMode
}
