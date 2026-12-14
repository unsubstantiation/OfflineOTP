package com.fairuniversal.offlineotp.ui.portable

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SecurityTaskProgressTest {
    @Test fun repeatedSignalsDoNotDuplicateWindowsAndBusyBlocksNavigation() {
        val state = SecurityTaskProgress()
        assertTrue(state.canNavigate)
        assertEquals(SecurityProgressWindowEffect.NONE, state.update(false))
        assertEquals(SecurityProgressWindowEffect.ATTACH, state.update(true))
        assertFalse(state.canNavigate); assertTrue(state.running)
        assertEquals(SecurityProgressWindowEffect.NONE, state.update(true))
        assertEquals(SecurityProgressWindowEffect.DETACH, state.update(false))
        assertTrue(state.canNavigate)
        assertEquals(SecurityProgressWindowEffect.NONE, state.update(false))
    }
    @Test fun detachedWindowIsNotCompletionAndCanBeReattached() {
        val state = SecurityTaskProgress()
        state.update(true); state.detached()
        assertFalse(state.canNavigate); assertTrue(state.running)
        assertEquals(SecurityProgressWindowEffect.ATTACH, state.update(true))
    }
    @Test fun staleWindowDismissalCannotDetachAReplacement() {
        val state = SecurityTaskProgress()
        state.update(true); val old = state.attachmentGeneration
        state.update(false); state.update(true)
        state.detached(old)
        assertEquals(SecurityProgressWindowEffect.NONE, state.update(true))
    }
    @Test fun unrelatedIdleNotificationCannotHideCredentialProgressOrEnableNavigation() {
        val state = SecurityTaskProgress()
        assertEquals(SecurityProgressWindowEffect.ATTACH, state.update(true, SecurityOperation.CREDENTIALS))
        assertEquals(SecurityProgressWindowEffect.NONE, state.update(false, SecurityOperation.ENCRYPTION))
        assertTrue(state.running); assertFalse(state.canNavigate)
        assertEquals(SecurityProgressWindowEffect.DETACH, state.update(false, SecurityOperation.CREDENTIALS))
        assertTrue(state.canNavigate)
    }
    @Test fun bothSourceCompletionOrdersKeepProgressUntilLastOperationFinishes() {
        for (first in SecurityOperation.entries) {
            val second = SecurityOperation.entries.first { it != first }
            val state = SecurityTaskProgress()
            assertEquals(SecurityProgressWindowEffect.ATTACH, state.update(true, first))
            assertEquals(SecurityProgressWindowEffect.NONE, state.update(true, second))
            assertEquals(SecurityProgressWindowEffect.NONE, state.update(false, first))
            assertFalse(state.canNavigate)
            assertEquals(SecurityProgressWindowEffect.NONE, state.update(false, first))
            assertEquals(SecurityProgressWindowEffect.DETACH, state.update(false, second))
            assertTrue(state.canNavigate)
        }
    }
    @Test fun windowLossAndTeardownPreserveMultiSourceAdmission() {
        val state = SecurityTaskProgress()
        state.update(true, SecurityOperation.CREDENTIALS)
        state.update(true, SecurityOperation.ENCRYPTION)
        state.detached()
        assertEquals(SecurityProgressWindowEffect.ATTACH, state.update(false, SecurityOperation.ENCRYPTION))
        assertFalse(state.canNavigate)
        state.close()
        assertEquals(SecurityProgressWindowEffect.NONE, state.update(false, SecurityOperation.CREDENTIALS))
        assertFalse(state.canNavigate)
    }
    @Test fun teardownIsTerminalDespiteLateTaskCallbacks() {
        val state = SecurityTaskProgress()
        state.update(true); state.close()
        assertFalse(state.canNavigate)
        assertEquals(SecurityProgressWindowEffect.NONE, state.update(false))
        assertEquals(SecurityProgressWindowEffect.NONE, state.update(true))
        assertFalse(state.canNavigate)
    }
}
