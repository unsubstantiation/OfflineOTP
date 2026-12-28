package com.fairuniversal.offlineotp.desktop.control

import com.fairuniversal.offlineotp.Database.Entry
import com.fairuniversal.offlineotp.domain.EntryListSelection
import com.fairuniversal.offlineotp.domain.EntryMoveDecision
import com.fairuniversal.offlineotp.domain.EntryMovePolicy
import com.fairuniversal.offlineotp.domain.EntryMoveRequest
import com.fairuniversal.offlineotp.domain.EntryMoveRow
import com.fairuniversal.offlineotp.ui.vault.VaultCardState
import java.util.IdentityHashMap

/**
 * The desktop's side of a manual move: which row instance the press was drawn with, and the write.
 *
 * The decision itself is not here. It is `EntryMovePolicy` in `:shared-domain`, the same rule the
 * Android controller and the iPhone's `VaultStore` run, so a move that is refused on one client is
 * refused on all of them for the same reason, and a change to the rule changes every client at
 * once. What stays host-owned is only what cannot be shared: the exact row instances this frame
 * drew (so a press from a frame the vault has replaced can be told apart from a press on a row that
 * is gone), the write through this host's own persistence, and the wording of a failure.
 */
class DesktopEntryMove(private val state: DesktopVaultState, private val saveMove: (Int, Int) -> Boolean) {
    private var closed = false
    fun close() { closed = true }

    internal class Target(val entry: Entry, val previous: Entry?, val next: Entry?)
    class Frame internal constructor(internal val targets: IdentityHashMap<VaultCardState, Target>)

    /**
     * Why a press did not move a row. The host words these differently, because they are different
     * problems: one is retryable, one is a write the user must know about.
     */
    enum class Outcome { MOVED, POSITION_CHANGED, NOT_ALLOWED, NOT_SAVED }

    /**
     * Bind the rows on screen. [pressed] is the row a gesture is already carrying: a frame rebuilt
     * after the press carries new row instances with the same identities, so the gesture's own row
     * is bound explicitly instead of being reported as a position that changed under it.
     */
    fun bind(cards: List<VaultCardState>, pressed: VaultCardState? = null): Frame {
        val targets = IdentityHashMap<VaultCardState, Target>()
        if (!closed && !state.isLocked && canMoveNow()) {
            val shown = displayed()
            val byId = cards.associateBy { it.id }
            shown.forEachIndexed { index, entry ->
                byId[entry.getListId()]?.let { card ->
                    targets[card] = Target(entry, shown.getOrNull(index - 1), shown.getOrNull(index + 1))
                }
            }
            // The pressed row wins for its own identity: it is the row the user actually holds.
            pressed?.let { card ->
                val index = shown.indexOfFirst { it.getListId() == card.id }
                if (index >= 0) targets[card] = Target(shown[index], shown.getOrNull(index - 1), shown.getOrNull(index + 1))
            }
        }
        return Frame(targets)
    }

    /** True when the row moved. Callers that must word the refusal use [moveOutcome]. */
    fun move(frame: Frame, card: VaultCardState, delta: Int, active: () -> Boolean = { true }): Boolean =
        moveOutcome(frame, card, delta, active) == Outcome.MOVED

    fun moveOutcome(frame: Frame, card: VaultCardState, delta: Int, active: () -> Boolean = { true }): Outcome {
        if (closed || !active()) return Outcome.NOT_ALLOWED
        if (state.isLocked) return Outcome.NOT_ALLOWED
        val stored = stored()
        val displayed = displayed().map { it.getListId() }
        val selection = selection()
        // Whether this view may be reordered at all is the shared rule's answer, asked before the
        // frame is: a view that may not be reordered is not a press that arrived late, and must not
        // be worded as one (that is how "its position or filter changed" used to be reported for a
        // list that was simply filtered).
        if (!EntryMovePolicy.canMove(stored, displayed, selection)) return Outcome.NOT_ALLOWED
        // The row instance the frame drew, and the neighbour it was drawn with: the one thing this
        // host knows that the shared rule cannot, because only the host knows which instances a
        // frame carried.
        val target = frame.targets[card] ?: return Outcome.POSITION_CHANGED
        val neighbour = (if (delta < 0) target.previous else target.next)
        val decision = EntryMovePolicy.plan(
            stored = stored,
            displayed = displayed,
            selection = selection,
            request = EntryMoveRequest(card.id, delta, neighbour?.getListId())
        )
        if (decision !is EntryMoveDecision.Swap) {
            return when ((decision as EntryMoveDecision.Refused).reason) {
                // The view has not re-applied a mutation, or the press names a row that is gone:
                // the vault is not movable in this state, so this is not a stale neighbour.
                EntryMoveDecision.Reason.FILTERED,
                EntryMoveDecision.Reason.STALE_VIEW,
                EntryMoveDecision.Reason.MISSING,
                EntryMoveDecision.Reason.EDGE -> Outcome.NOT_ALLOWED
                EntryMoveDecision.Reason.POSITION_CHANGED -> Outcome.POSITION_CHANGED
            }
        }
        val saved = try { saveMove(decision.fromSource, decision.toSource) } catch (_: Exception) { false }
        // The write may finish after the old deadline, even when it fails. Do not revive UI.
        if (!active() || closed || state.isLocked) return Outcome.NOT_ALLOWED
        return if (saved) Outcome.MOVED else Outcome.NOT_SAVED
    }

    private fun displayed(): List<Entry> = (0 until state.presentation.size()).map { state.presentation.get(it) }

    private fun stored(): List<EntryMoveRow> =
        state.entries().map { EntryMoveRow(it.getListId(), it.getType().name) }

    /** This vault's selection in the shared model, so the gate is the shared gate. */
    private fun selection(): EntryListSelection {
        val current = state.presentation.selection()
        return EntryListSelection(current.category?.name, current.query,
            current.includes.map { it.name })
    }

    /** The shared predicate, so the rows bound here are the rows a press may actually move. */
    private fun canMoveNow(): Boolean =
        EntryMovePolicy.canMove(stored(), displayed().map { it.getListId() }, selection())
}
