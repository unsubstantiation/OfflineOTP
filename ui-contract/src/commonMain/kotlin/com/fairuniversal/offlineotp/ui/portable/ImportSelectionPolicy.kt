package com.fairuniversal.offlineotp.ui.portable

/** Indexes address a single decoded snapshot, never the live vault. Null is an explicit capability
 * to import all rows; an explicitly empty selection must never silently become "all". */
object ImportSelectionPolicy {
    fun indices(selected: List<Int?>?, candidateCount: Int): List<Int>? {
        if (candidateCount < 0) return null
        if (selected == null) return (0 until candidateCount).toList()
        if (selected.isEmpty() || selected.any { it == null || it !in 0 until candidateCount } ||
            selected.distinct().size != selected.size) return null
        return selected.filterNotNull().sorted()
    }
}
