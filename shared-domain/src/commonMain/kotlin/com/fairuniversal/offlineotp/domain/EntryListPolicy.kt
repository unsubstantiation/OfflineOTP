package com.fairuniversal.offlineotp.domain

/**
 * Platform text primitives only — the one thing a host supplies, with the search intent written
 * down because a host that guesses it wrong finds different entries.
 *
 * [contains] is the vault's search rule: a case-blind substring test. The vault no longer orders
 * itself — the user does, by dragging a row or pressing its arrows, and the list keeps that order —
 * so the alphabetical collation this interface used to carry went with the sort menu that was its
 * only reader. Accents, case and the device's language cannot reorder anything any more because
 * nothing sorts.
 */
interface EntryTextPolicy {
    fun contains(haystack: String, needle: String): Boolean
}

/**
 * One row's identity and the metadata search reads. Metadata snapshots never own or dispose the
 * underlying vault entries or their seed material.
 */
class EntryListRow(val kind: String, val metadata: EntryMetadata) {
    override fun toString() = "EntryListRow(redacted)"
}

/** A selection with no order of its own: the list is shown in the order the vault stores it. */
class EntryListSelection(val category: String?, val text: String, includes: List<String>) {
    val includes = includes.toList()
    override fun toString() = "EntryListSelection(redacted)"
}

/**
 * Search, category filtering and manual ordering return source indices.
 *
 * No clocks, sessions, native objects, document serialization or secret-bearing entry copies.
 */
class EntryListPolicy(private val text: EntryTextPolicy) {
    fun category(kind: String): String = categoryOfKind(kind)

    /**
     * Whether rows may be moved by hand. The only precondition left is the search: while a query
     * narrows the list, a row's neighbours are not its neighbours in the vault, so a move would
     * land somewhere the user did not point at.
     */
    fun canReorder(selection: EntryListSelection): Boolean = canReorderSelection(selection)

    /** The rows this selection shows, in stored order. */
    fun visibleIndices(rows: List<EntryListRow>, selection: EntryListSelection): List<Int> =
        rows.indices.filter { index ->
            val row = rows[index]
            val matches = selection.text.isBlank() || matchesSearch(row.metadata, selection)
            matches && (selection.category == null || category(row.kind) == selection.category)
        }

    /** Destination-slot -> original-source-index permutation, or null for a rejected move.
     * Only the selected category's slots move; hidden categories retain their exact positions.
     * Recompute the slice here rather than trusting caller-supplied visible indices.
     */
    fun reorderedIndices(rows: List<EntryListRow>, selection: EntryListSelection,
        origin: Int, destination: Int): List<Int>? {
        if (!canReorder(selection)) return null
        val visible = visibleIndices(rows, selection)
        if (origin !in visible.indices || destination !in visible.indices || origin == destination) return null
        val slice = visible.toMutableList()
        val moving = slice.removeAt(origin)
        slice.add(destination, moving)
        val permutation = rows.indices.toMutableList()
        for (slot in visible.indices) permutation[visible[slot]] = slice[slot]
        return permutation.toList()
    }

    fun count(rows: List<EntryListRow>, category: String): Int = rows.count { this.category(it.kind) == category }

    /**
     * The two rules above are pure functions of their argument, so they are reachable without a text
     * policy: a host that only decides a move (no search of its own) reads the same mapping and the
     * same gate instead of writing a second copy of either.
     */
    companion object {
        fun categoryOfKind(kind: String): String = when (kind) {
            "NOTE" -> "NOTES"
            "SSH_KEY" -> "SSH_KEYS"
            "PASSWORD", "PASSWORD_ARCHIVE" -> "PASSWORDS"
            "EMAIL" -> "EMAILS"
            else -> "OTP"
        }

        fun canReorderSelection(selection: EntryListSelection): Boolean = selection.text.isBlank()
    }

    private fun matchesSearch(metadata: EntryMetadata, selection: EntryListSelection): Boolean {
        val needle = selection.text
        return ("LABEL" in selection.includes && (text.contains(metadata.label, needle) || text.contains(metadata.hiddenLabel, needle))) ||
            ("ISSUER" in selection.includes && text.contains(metadata.issuer, needle))
    }
}
