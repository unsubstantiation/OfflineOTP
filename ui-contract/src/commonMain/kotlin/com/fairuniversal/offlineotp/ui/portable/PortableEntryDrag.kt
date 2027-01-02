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
