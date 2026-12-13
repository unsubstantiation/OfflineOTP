package com.fairuniversal.offlineotp.ui.vault

import kotlin.test.*

class EntryEditorActionPolicyTest {
    @Test fun creationNavigationAndEditToolsAreDisjointAndNeverAvailableWhileBusy() {
        for (editing in listOf(false, true)) for (busy in listOf(false, true)) {
            assertEquals(!editing && !busy, EntryEditorActionPolicy.creationNavigation(editing, busy))
            assertEquals(editing && !busy, EntryEditorActionPolicy.editActions(editing, busy))
            assertFalse(EntryEditorActionPolicy.creationNavigation(editing, busy) && EntryEditorActionPolicy.editActions(editing, busy))
        }
    }

    @Test fun passwordAndArchiveActionsAreMutuallyExclusiveAndNeverAvailableForBusyOrCreation() {
        for (editing in listOf(false, true)) for (archive in listOf(false, true)) for (busy in listOf(false, true)) {
            assertEquals(editing && !busy && !archive, EntryEditorActionPolicy.passwordDetails(editing, archive, busy))
            assertEquals(editing && !busy && archive, EntryEditorActionPolicy.archiveExport(editing, archive, busy))
            assertFalse(EntryEditorActionPolicy.passwordDetails(editing, archive, busy) &&
                EntryEditorActionPolicy.archiveExport(editing, archive, busy))
        }
    }

    @Test fun manualDetailsAreLimitedToSupportedStoredKindsAndNotNotesOrUnknownKinds() {
        for (editing in listOf(false, true)) for (busy in listOf(false, true)) {
            for (kind in listOf("TOTP", "HOTP", "STEAM", "MOTP", "SSH_KEY"))
                assertEquals(editing && !busy, EntryEditorActionPolicy.manualDetails(editing, kind, busy), kind)
            for (kind in listOf("NOTE", "PASSWORD", "EMAIL", "PASSWORD_ARCHIVE", "", "unknown", "totp", "translated-TOTP"))
                assertFalse(EntryEditorActionPolicy.manualDetails(editing, kind, busy), kind)
        }
    }
}
