package com.fairuniversal.offlineotp.domain

/**
 * One row as the manual-move policy sees it: the identity a press names and the kind that names its
 * tab. No metadata, no entry, no secret.
 */
class EntryMoveRow(val id: Long, val kind: String) {
    override fun toString() = "EntryMoveRow($id)"
}

/**
 * A press on one row: which row (by stable identity, never a remembered slot) and which way it was
 * asked to move.
 *
 * [neighbourId] is the row the press believed was next to it — the row the caller drew beneath or
 * above the pressed one. A host that binds the rows it drew passes it; a host that re-derives the
 * neighbour at press time may leave it null. It is never a row *position*: a position means nothing
 * after a reorder, a deletion or a lock, which is how a move lands on the wrong account.
 */
class EntryMoveRequest(val pressedId: Long, val direction: Int, val neighbourId: Long? = null) {
    override fun toString() = "EntryMoveRequest($pressedId, $direction)"
}

/** The single answer every client acts on: the two source positions to swap, or why not. */
sealed interface EntryMoveDecision {
    /** Swap the vault's own positions [fromSource] and [toSource]; [fromDisplayed]/[toDisplayed] are the screen slots. */
    data class Swap(val fromDisplayed: Int, val toDisplayed: Int,
                    val fromSource: Int, val toSource: Int) : EntryMoveDecision

    data class Refused(val reason: Reason) : EntryMoveDecision

    enum class Reason {
        /** A query narrows the list, so a row's neighbours on screen are not its neighbours in the vault. */
        FILTERED,
        /** There is no row that way. */
        EDGE,
        /** The press names a row this client no longer shows. */
        MISSING,
        /** What is on screen is not the vault's own order, because a mutation has not been re-applied. */
        STALE_VIEW,
        /** The neighbour the press expected is no longer the one there. */
        POSITION_CHANGED
    }
}

/**
 * The same answer as [EntryMoveDecision], flattened for a host written in Swift or Java.
 *
 * A Kotlin sealed interface reaches those languages only as a protocol, so a host there cannot act
 * on the decision without a type test. [moved] says whether the rule accepted the press, and
 * [fromSource]/[toSource] are the vault positions to swap — a refusal carries -1 in both.
 *
 * This is a shape, not a second rule: [EntryMovePolicy.answer] calls [EntryMovePolicy.plan], and
 * `EntryMovePolicyTest` asserts the two answers agree for every request.
 */
class EntryMoveAnswer(val moved: Boolean, val fromSource: Int, val toSource: Int) {
    override fun toString() = "EntryMoveAnswer(moved=$moved, $fromSource->$toSource)"
}

/**
 * The one manual-move rule, for every client.
 *
 * Before this existed each host decided a move for itself: the JVM vault asked
 * `EntryListPresentation.canDrag()` whether its displayed slice was still the stored order, the
 * Android controller asked the same thing and then re-checked positions, and the iPhone asked
 * `EntryListPolicy.canReorder`. Three implementations of one rule disagree at the edges, and a bug
 * in one of them can only ever be seen on that device — which is exactly how a desktop-only "could
 * not move the entry" survived with the shared engine, the shared list and the shared commit path
 * all behaving correctly.
 *
 * The rule is now stated once, from data every host already has:
 *
 *  1. the selection must allow reordering at all ([EntryListPolicy.canReorder]: no query);
 *  2. the rows on screen must be the vault's own order for that selection, or the host is showing a
 *     slice it has not re-applied yet and a swap would move rows the user is not pointing at;
 *  3. the press must name a row that is still shown, and there must be a row that way;
 *  4. the neighbour the press was drawn with must still be that row.
 *
 * A host keeps only what is genuinely its own: which row instances it drew (so a stale press can be
 * recognised), how it persists the swap, and what it says when the write fails.
 */
object EntryMovePolicy {

    /** The rows the selection shows, in the vault's order — the order a reorderable view must match. */
    fun visibleIds(stored: List<EntryMoveRow>, selection: EntryListSelection): List<Long> =
        stored.filter { row -> selection.category == null || EntryListPolicy.categoryOfKind(row.kind) == selection.category }
            .map { row -> row.id }

    /**
     * True when [displayed] is exactly the slice [selection] shows of [stored]: the precondition
     * every reorderable view has to meet, spelled once instead of once per host.
     */
    fun showsStoredOrder(stored: List<EntryMoveRow>, displayed: List<Long>, selection: EntryListSelection): Boolean =
        displayed == visibleIds(stored, selection)

    /**
     * Whether a row may be moved by hand at all, right now. The selection and the frame must both
     * allow it, and both questions are answered here so the arrows a host draws and the decision a
     * press gets cannot disagree: a row may only be shown as movable when [plan] would move it.
     */
    fun canMove(stored: List<EntryMoveRow>, displayed: List<Long>, selection: EntryListSelection): Boolean =
        EntryListPolicy.canReorderSelection(selection) && showsStoredOrder(stored, displayed, selection)

    fun plan(stored: List<EntryMoveRow>, displayed: List<Long>, selection: EntryListSelection,
             request: EntryMoveRequest): EntryMoveDecision {
        if (!EntryListPolicy.canReorderSelection(selection)) {
            return EntryMoveDecision.Refused(EntryMoveDecision.Reason.FILTERED)
        }
        if (request.direction != -1 && request.direction != 1) {
            return EntryMoveDecision.Refused(EntryMoveDecision.Reason.EDGE)
        }
        if (!showsStoredOrder(stored, displayed, selection)) {
            return EntryMoveDecision.Refused(EntryMoveDecision.Reason.STALE_VIEW)
        }
        val index = displayed.indexOf(request.pressedId)
        if (index < 0) return EntryMoveDecision.Refused(EntryMoveDecision.Reason.MISSING)
        val target = index + request.direction
        if (target !in displayed.indices) return EntryMoveDecision.Refused(EntryMoveDecision.Reason.EDGE)
        request.neighbourId?.let { expected ->
            if (displayed[target] != expected) {
                return EntryMoveDecision.Refused(EntryMoveDecision.Reason.POSITION_CHANGED)
            }
        }
        val from = sourceOf(stored, displayed[index])
        val to = sourceOf(stored, displayed[target])
        if (from < 0 || to < 0) return EntryMoveDecision.Refused(EntryMoveDecision.Reason.MISSING)
        return EntryMoveDecision.Swap(index, target, from, to)
    }

    /**
     * [plan] in the shape a host without sealed-interface casts can use. The iPhone's `VaultStore`
     * applies the swap this returns; it does not decide anything itself.
     */
    fun answer(stored: List<EntryMoveRow>, displayed: List<Long>, selection: EntryListSelection,
               request: EntryMoveRequest): EntryMoveAnswer =
        when (val decision = plan(stored, displayed, selection, request)) {
            is EntryMoveDecision.Swap -> EntryMoveAnswer(true, decision.fromSource, decision.toSource)
            is EntryMoveDecision.Refused -> EntryMoveAnswer(false, -1, -1)
        }

    private fun sourceOf(stored: List<EntryMoveRow>, id: Long): Int =
        stored.indexOfFirst { row -> row.id == id }
}
