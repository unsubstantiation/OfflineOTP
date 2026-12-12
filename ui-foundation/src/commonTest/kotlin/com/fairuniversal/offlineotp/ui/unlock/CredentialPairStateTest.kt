package com.fairuniversal.offlineotp.ui.unlock

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import com.fairuniversal.offlineotp.ui.portable.PortableInputBounds

class CredentialPairStateTest {
    @Test fun authenticationStartsInvalidAndRequiresMatchingValidValues() {
        val state = CredentialPairState { value, _ -> value.length >= 8 }
        assertFalse(state.valid)
        state.changePassword("password")
        state.changeConfirmation("different")
        assertFalse(state.valid)
        assertNull(state.take())
        state.changeConfirmation("password")
        assertTrue(state.valid)
    }

    @Test fun emptyBackupPairCanClearTheCredential() {
        val state = CredentialPairState { _, _ -> true }
        assertTrue(state.valid)
        assertEquals("", state.take())
        assertTrue(state.closed)
        assertNull(state.take())
    }

    @Test fun takeClearsAndConsumesBeforeReturningTheSecret() {
        val state = CredentialPairState { _, _ -> true }
        state.changePassword("secret")
        state.changeConfirmation("secret")
        state.toggleVisibility()
        assertEquals("secret", state.take())
        assertEquals("", state.password)
        assertEquals("", state.confirmation)
        assertFalse(state.revealed)
        assertFalse(state.valid)
        assertNull(state.take())
    }

    @Test fun closingRejectsLateEditsAndVisibilityChanges() {
        val state = CredentialPairState { _, _ -> true }
        state.changePassword("secret")
        state.changeConfirmation("secret")
        state.close()
        state.changePassword("late")
        state.changeConfirmation("late")
        state.toggleVisibility()
        assertEquals("", state.password)
        assertEquals("", state.confirmation)
        assertFalse(state.revealed)
        assertNull(state.take())
        state.close()
    }

    @Test fun revalidatesAtHandoffRatherThanLatchingAFlag() {
        var permitted = true
        val state = CredentialPairState { _, _ -> permitted }
        assertTrue(state.valid)
        permitted = false
        assertNull(state.take())
        assertFalse(state.closed)
    }

    @Test fun oversizeEditsDoNotReplaceEitherValue() {
        val state = CredentialPairState { _, _ -> true }
        state.changePassword("old")
        state.changeConfirmation("old")
        val oversized = "x".repeat(PortableInputBounds.MAX_TEXT_CHARS + 1)
        state.changePassword(oversized)
        state.changeConfirmation(oversized)
        assertEquals("old", state.password)
        assertEquals("old", state.confirmation)
    }
}
