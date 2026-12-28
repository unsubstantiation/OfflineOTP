package com.fairuniversal.offlineotp.desktop.control

import com.fairuniversal.offlineotp.Database.Entry
import com.fairuniversal.offlineotp.ui.vault.VaultCardState
import java.util.IdentityHashMap

/** Manual ordering bound to the original entry and adjacent entry, never a stale display index. */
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
        if (!closed && !state.isLocked && state.presentation.canDrag()) {
            val shown = (0 until state.presentation.size()).map { state.presentation.get(it) }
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
        if (state.isLocked || !state.presentation.canDrag() || delta !in listOf(-1, 1)) return Outcome.NOT_ALLOWED
        val target = frame.targets[card] ?: return Outcome.POSITION_CHANGED
        val neighbor = (if (delta < 0) target.previous else target.next) ?: return Outcome.POSITION_CHANGED
        val shown = (0 until state.presentation.size()).map { state.presentation.get(it) }
        val from = shown.indexOfFirst { it === target.entry }
        if (from < 0 || shown.getOrNull(from + delta) !== neighbor) return Outcome.POSITION_CHANGED
        val saved = try { saveMove(from, from + delta) } catch (_: Exception) { false }
        // The write may finish after the old deadline, even when it fails. Do not revive UI.
        if (!active() || closed || state.isLocked) return Outcome.NOT_ALLOWED
        return if (saved) Outcome.MOVED else Outcome.NOT_SAVED
    }
}
