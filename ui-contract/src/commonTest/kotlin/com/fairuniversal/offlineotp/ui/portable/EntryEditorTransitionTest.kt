package com.fairuniversal.offlineotp.ui.portable

import kotlin.test.*

class EntryEditorTransitionTest {
    private class Port : VaultModalPort {
        var epoch = 1L
        val dismissed = mutableListOf<VaultModalKind>()
        var onDismiss: () -> Unit = {}
        override fun generation() = epoch
        override fun authorized() = true
        override fun dismiss(kind: VaultModalKind) { dismissed += kind; onDismiss() }
        override fun clearFeedback() {}
    }
    @Test fun onlyManualQrAndDetailsKeepTheEditorUnderneath() {
        for (kind in EntryEditKind.entries) for (action in EntryEditorAction.entries) {
            val transition = EntryEditorTransitions.resolve(kind, action)
            if (transition != null) assertEquals(kind == EntryEditKind.MANUAL &&
                action in setOf(EntryEditorAction.QR, EntryEditorAction.DETAILS), transition.retainEditor)
        }
        assertNull(EntryEditorTransitions.resolve(EntryEditKind.PASSWORD, EntryEditorAction.QR))
        assertNull(EntryEditorTransitions.resolve(EntryEditKind.PASSWORD, EntryEditorAction.SHARE_KEYSTROKES))
        assertEquals(false, EntryEditorTransitions.resolve(EntryEditKind.MANUAL, EntryEditorAction.SHARE_KEYSTROKES)?.retainEditor)
        assertNull(EntryEditorTransitions.resolve(EntryEditKind.EMAIL_CONNECTIONS, EntryEditorAction.DETAILS))
        assertEquals(VaultModalKind.TRANSFER, EntryEditorTransitions.resolve(EntryEditKind.PASSWORD, EntryEditorAction.EXPORT_ARCHIVE)?.target)
        assertEquals(VaultModalKind.DETAILS, EntryEditorTransitions.resolve(EntryEditKind.EMAIL_ACCOUNT, EntryEditorAction.DETAILS)?.target)
    }
    @Test fun overlayDoesNotDismissParentButDeleteDoes() {
        val port = Port()
        val navigation = VaultModalNavigation(port)
        assertTrue(navigation.fromEditor(EntryEditKind.MANUAL, EntryEditorAction.QR, { true }) {})
        assertFalse(VaultModalKind.EDIT in port.dismissed)
        port.dismissed.clear()
        assertTrue(navigation.fromEditor(EntryEditKind.MANUAL, EntryEditorAction.DELETE, { true }) {})
        assertTrue(VaultModalKind.EDIT in port.dismissed)
    }
    @Test fun staleEditorCallbackHasNoCleanupEffects() {
        val port = Port()
        val navigation = VaultModalNavigation(port)
        assertFalse(navigation.fromEditor(EntryEditKind.MANUAL, EntryEditorAction.DELETE, { false }) { fail("stale editor") })
        assertFalse(navigation.dismissEditor { false })
        assertTrue(port.dismissed.isEmpty())
    }
    @Test fun editorDismissalClosesOverlayFirstAndStopsOnAuthorityChange() {
        val port = Port()
        val navigation = VaultModalNavigation(port)
        assertTrue(navigation.dismissEditor { true })
        assertEquals(listOf(VaultModalKind.ACTIONS, VaultModalKind.EDIT), port.dismissed)
        port.dismissed.clear()
        port.onDismiss = { port.epoch++ }
        assertFalse(navigation.dismissEditor { true })
        assertEquals(listOf(VaultModalKind.ACTIONS), port.dismissed)
    }
    @Test fun retainedEditorIdentityIsRecheckedAfterNativeCleanup() {
        val port = Port()
        val navigation = VaultModalNavigation(port)
        var current = true
        port.onDismiss = { current = false }
        assertFalse(navigation.fromEditor(EntryEditKind.MANUAL, EntryEditorAction.QR, { current }) {
            fail("stale editor must not publish an overlay")
        })
        assertEquals(1, port.dismissed.size)
    }

}
