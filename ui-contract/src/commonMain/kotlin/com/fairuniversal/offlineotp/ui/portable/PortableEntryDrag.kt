package com.fairuniversal.offlineotp.ui.portable

/** Geometry only: never retain a live entry or session authority in a drag gesture. */
data class PortableEntryDragBounds(val id: Long, val top: Float, val height: Float)

/** Move one neighbour at a time, only after the compared point crosses its midpoint. Hosts pass
 * the dragged row's centre, so the swap lands when the card arrives at the neighbour — wherever
 * the finger grabbed it. */
fun portableEntryDragDirection(
    id: Long,
    pointerY: Float,
    order: List<Long>,
    visible: List<PortableEntryDragBounds>
): Int {
    val index = order.indexOf(id)
    if (index < 0) return 0
    val previous = order.getOrNull(index - 1)?.let { neighbor -> visible.firstOrNull { it.id == neighbor } }
    val next = order.getOrNull(index + 1)?.let { neighbor -> visible.firstOrNull { it.id == neighbor } }
    return when {
        previous != null && pointerY < previous.top + previous.height / 2 -> -1
        next != null && pointerY > next.top + next.height / 2 -> 1
        else -> 0
    }
}

/**
 * True when the laid-out rows are in the same order as [order]: the column has re-laid out to match
 * the host's published order.
 *
 * The frame that carries a host's adopted order composes before the [LazyColumn] re-lays out, so for
 * one pass the rows still sit at their previous offsets while [order] already reflects the swap.
 * Comparing the lifted card's centre against those stale midpoints computes a direction that reverses
 * the swap just committed — the card moves back, the host re-adopts, and the pair swaps back and forth
 * forever (the "first entry moved down one space scrolls infinitely" report). Wait for the laid-out
 * rows to agree with the order before a direction may drive a swap; once they agree the geometry is
 * consistent and a fast drag still crosses each midpoint in turn. An empty layout agrees (nothing to
 * compare), and a partial visible window agrees when its rows appear in [order] in the same order.
 */
fun layoutMatchesOrder(visible: List<PortableEntryDragBounds>, order: List<Long>): Boolean {
    val byOffset = visible.sortedBy { it.top }.map { it.id }
    if (byOffset.isEmpty()) return true
    var i = 0
    for (id in byOffset) {
        while (i < order.size && order[i] != id) i++
        if (i >= order.size) return false
        i++
    }
    return true
}
