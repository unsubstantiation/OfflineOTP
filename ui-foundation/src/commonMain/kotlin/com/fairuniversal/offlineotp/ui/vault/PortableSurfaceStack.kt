package com.fairuniversal.offlineotp.ui.vault

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.fairuniversal.offlineotp.ui.portable.PortableSurfaceState
import com.fairuniversal.offlineotp.ui.portable.VaultSurfaceKeys

/** Presentation slots, not native window or session authority. */
enum class PortableSurfaceSlot { PAGE, DIALOG }

/** Opaque presentation identity: never a credential or authorization to run native effects. */
class PortableSurfaceTicket internal constructor(
    internal val owner: PortableSurfaceStack,
    internal val slot: PortableSurfaceSlot,
    internal val key: String,
    internal val epoch: Long
) {
    override fun toString(): String = "PortableSurfaceTicket(redacted)"
}

/**
 * One portable page/dialog transition policy. Settings/backups are pages; opening a dialog keeps
 * the page underneath. Null dismisses only the top slot. Refreshing the same key keeps its refusal
 * message until the incoming frame supplies a replacement or the slot closes.
 *
 * Hosts own thread/lifecycle/session checks. Slot identities only prevent stale presentation
 * callbacks or synchronous effect refusals from changing a replacement surface.
 */
class PortableSurfaceStack {
    var page by mutableStateOf<PortableSurfaceState?>(null)
        private set
    var dialog by mutableStateOf<PortableSurfaceState?>(null)
        private set
    var pageEpoch by mutableStateOf(0L)
        private set
    var dialogEpoch by mutableStateOf(0L)
        private set

    fun update(state: PortableSurfaceState?) {
        when {
            state == null && dialog != null -> dialog = null
            state == null -> { page = null; dialog = null }
            state.key == VaultSurfaceKeys.SETTINGS || state.key == VaultSurfaceKeys.BACKUPS -> {
                if (state.key != page?.key) pageEpoch++
                page = state.keepingMessage(from = page)
                dialog = null
            }
            else -> {
                if (state.key != dialog?.key) dialogEpoch++
                dialog = state.keepingMessage(from = dialog)
            }
        }
    }

    private fun PortableSurfaceState.keepingMessage(from: PortableSurfaceState?): PortableSurfaceState =
        if (from?.key == key && message.isEmpty()) copy(message = from.message) else this

    /** Revoke both slots, including callbacks captured before a frame/session was cleared. */
    fun clear() {
        page = null
        dialog = null
        pageEpoch++
        dialogEpoch++
    }

    fun ticket(slot: PortableSurfaceSlot): PortableSurfaceTicket? = when (slot) {
        PortableSurfaceSlot.PAGE -> page?.let { PortableSurfaceTicket(this, slot, it.key, pageEpoch) }
        PortableSurfaceSlot.DIALOG -> dialog?.let { PortableSurfaceTicket(this, slot, it.key, dialogEpoch) }
    }

    fun current(ticket: PortableSurfaceTicket): Boolean = ticket.owner === this && when (ticket.slot) {
        PortableSurfaceSlot.PAGE -> page?.key == ticket.key && pageEpoch == ticket.epoch
        PortableSurfaceSlot.DIALOG -> dialog?.key == ticket.key && dialogEpoch == ticket.epoch
    }

    /** Only the slot that initiated the action can receive its refusal. */
    fun reportFailure(ticket: PortableSurfaceTicket?, message: String) {
        if (ticket == null || !current(ticket)) return
        when (ticket.slot) {
            PortableSurfaceSlot.PAGE -> page = page?.copy(message = message)
            PortableSurfaceSlot.DIALOG -> dialog = dialog?.copy(message = message)
        }
    }

    override fun toString(): String = "PortableSurfaceStack(redacted)"
}
