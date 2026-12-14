package com.fairuniversal.offlineotp.ui.portable

import kotlin.test.*

class VaultModalNavigationTest {
    private class Port : VaultModalPort {
        var epoch = 1L
        var allowed = true
        val retired = mutableListOf<VaultModalKind>()
        var cleared = 0
        var onDismiss: () -> Unit = {}
        var onFeedback: () -> Unit = {}
        override fun generation() = epoch
        override fun authorized() = allowed
        override fun dismiss(kind: VaultModalKind) { retired += kind; onDismiss() }
        override fun clearFeedback() { cleared++; onFeedback() }
    }
    @Test fun replacementRetiresOtherFormsBeforePublishingTarget() {
        for (target in VaultModalKind.entries) {
            val port = Port()
            val navigation = VaultModalNavigation(port)
            assertTrue(navigation.open(target) {
                assertEquals(VaultModalKind.entries.filter { it != target }, port.retired)
                assertEquals(1, port.cleared)
            })
        }
    }
    @Test fun rejectedAndDisposedNavigationHasNoEffects() {
        val port = Port().apply { allowed = false }
        val navigation = VaultModalNavigation(port)
        assertFalse(navigation.open(VaultModalKind.EDIT) { fail("unauthorized") })
        assertTrue(port.retired.isEmpty())
        port.allowed = true
        navigation.close()
        assertFalse(navigation.open(VaultModalKind.EDIT) { fail("disposed") })
        assertTrue(port.retired.isEmpty())
    }
    @Test fun nativeDismissalCannotReenterOrOpenAfterRevocation() {
        val port = Port()
        val navigation = VaultModalNavigation(port)
        port.onDismiss = {
            assertFalse(navigation.open(VaultModalKind.COPY) { fail("reentered") })
            port.epoch++
        }
        assertFalse(navigation.open(VaultModalKind.EDIT) { fail("revoked") })
        assertEquals(1, port.retired.size)
        assertEquals(0, port.cleared)
    }
    @Test fun feedbackCallbackCannotDisposeAndStillPublishAForm() {
        val port = Port()
        val navigation = VaultModalNavigation(port)
        port.onFeedback = { navigation.close() }
        assertFalse(navigation.open(VaultModalKind.EDIT) { fail("disposed") })
    }
    @Test fun nativeExceptionReleasesReentryExclusionWithoutPublishingTarget() {
        val port = Port()
        val navigation = VaultModalNavigation(port)
        port.onDismiss = { throw IllegalStateException("window failure") }
        assertFailsWith<IllegalStateException> { navigation.open(VaultModalKind.EDIT) { fail("failed cleanup") } }
        port.onDismiss = {}
        assertTrue(navigation.open(VaultModalKind.EDIT) {})
    }
}
