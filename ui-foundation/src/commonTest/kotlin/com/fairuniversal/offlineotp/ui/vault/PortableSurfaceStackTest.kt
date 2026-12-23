package com.fairuniversal.offlineotp.ui.vault

import com.fairuniversal.offlineotp.ui.portable.PortableSurfaceState
import com.fairuniversal.offlineotp.ui.portable.VaultSurfaceKeys
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * The slot discipline every portable host presents by (docs/ui-convergence-plan.md, DV-11/C7):
 * one page, one dialog over it, and a null update — the host's back/close signal — dismisses
 * only the dialog on top, exactly as Android's `dismissComposeDialogOnBack` asks its stack to.
 */
class PortableSurfaceStackTest {

    private fun page(key: String = VaultSurfaceKeys.SETTINGS) = PortableSurfaceState(
        key = key, title = key, sections = emptyList())

    private fun dialog(key: String = "pinEntry", message: String = "") = PortableSurfaceState(
        key = key, title = key, sections = emptyList(), message = message)

    @Test fun nullDismissesOnlyTheTopSlot() {
        val stack = PortableSurfaceStack()
        stack.update(page())
        stack.update(dialog())
        assertNotNull(stack.page)
        assertNotNull(stack.dialog)

        // The back-rule expectation: one close takes the dialog, the page underneath stays.
        stack.update(null)
        assertNull(stack.dialog)
        assertEquals(VaultSurfaceKeys.SETTINGS, stack.page?.key)

        stack.update(null)
        assertNull(stack.page)
    }

    @Test fun openingAPageClearsTheDialogOverIt() {
        val stack = PortableSurfaceStack()
        stack.update(page())
        stack.update(dialog())
        stack.update(page(VaultSurfaceKeys.BACKUPS))
        assertEquals(VaultSurfaceKeys.BACKUPS, stack.page?.key)
        assertNull(stack.dialog)
    }

    @Test fun epochBumpsOnlyWhenTheSlotKeyChanges() {
        val stack = PortableSurfaceStack()
        stack.update(dialog("pinEntry"))
        val first = stack.dialogEpoch
        stack.update(dialog("pinEntry"))
        assertEquals(first, stack.dialogEpoch)
        stack.update(dialog("counterEntry"))
        assertEquals(first + 1, stack.dialogEpoch)
    }

    @Test fun aSameKeyRefreshKeepsTheRefusalMessageUntilReplaced() {
        val stack = PortableSurfaceStack()
        stack.update(dialog(message = "Refused."))
        stack.update(dialog())
        assertEquals("Refused.", stack.dialog?.message)
        stack.update(dialog(message = "Other."))
        assertEquals("Other.", stack.dialog?.message)
    }

    @Test fun ticketsGoStaleOnReplacementAndOnClear() {
        val stack = PortableSurfaceStack()
        stack.update(dialog("pinEntry"))
        val ticket = stack.ticket(PortableSurfaceSlot.DIALOG)
        assertNotNull(ticket)
        assertTrue(stack.current(ticket))

        stack.update(dialog("counterEntry"))
        assertFalse(stack.current(ticket))

        val replacement = stack.ticket(PortableSurfaceSlot.DIALOG)
        assertNotNull(replacement)
        assertTrue(stack.current(replacement))

        stack.clear()
        assertFalse(stack.current(replacement))
        assertNull(stack.ticket(PortableSurfaceSlot.DIALOG))
    }

    @Test fun aRefusalLandsOnlyOnTheSlotThatAsked() {
        val stack = PortableSurfaceStack()
        stack.update(page())
        stack.update(dialog())
        val pageTicket = stack.ticket(PortableSurfaceSlot.PAGE)
        val dialogTicket = stack.ticket(PortableSurfaceSlot.DIALOG)
        assertNotNull(pageTicket)
        assertNotNull(dialogTicket)

        stack.reportFailure(pageTicket, "pageProblem")
        assertEquals("pageProblem", stack.page?.message)
        assertEquals("", stack.dialog?.message)

        stack.reportFailure(dialogTicket, "dialogProblem")
        assertEquals("dialogProblem", stack.dialog?.message)
        assertEquals("pageProblem", stack.page?.message)
    }

    @Test fun aStaleRefusalChangesNothing() {
        val stack = PortableSurfaceStack()
        stack.update(dialog("pinEntry"))
        val stale = stack.ticket(PortableSurfaceSlot.DIALOG)
        assertNotNull(stale)
        stack.update(dialog("counterEntry"))
        stack.reportFailure(stale, "late refusal")
        assertEquals("", stack.dialog?.message)
    }
}
