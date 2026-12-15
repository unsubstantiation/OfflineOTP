package com.fairuniversal.offlineotp.domain

/**
 * Platform text primitives only — with the collation intent written down, because a host that guesses
 * it wrong produces a list that looks sorted and is not.
 *
 * [comparePrimary] is the vault's alphabetical order, and it is two rules:
 *
 * * **case, accents and width do not reorder anything.** `apple`, `Apple` and `Ápple` compare equal,
 *   and the caller's stable sort keeps the order the vault holds them in.
 * * **the device's language decides where a letter sorts.** A Swedish phone puts `å`, `ä` and `ö`
 *   after `z`; a German one sorts `ä` with `a`. Neither is wrong, and neither build may decide it for
 *   the other, which is why the locale is the *device's* on both — `Collator.getInstance()` on the JVM
 *   (`TextCollation.primary()` in `:core`) and `String.compare(_:options:range:locale:)` with
 *   `Locale.current` in Swift.
 *
 * The iPhone implemented the first rule and skipped the second: it folded accents and case away with
 * `locale: nil` and compared the bytes, so `Åsa` sorted before `Zebra` there and after it on the
 * phone and the desktop. The folding was not the mistake; `locale: nil` was.
 *
 */
interface EntryTextPolicy {
    fun contains(haystack: String, needle: String): Boolean
    fun comparePrimary(first: String, second: String): Int
}

/** Metadata snapshots never own or dispose the underlying vault entries or their seed material. */
class EntryListRow(val kind: String, val metadata: EntryMetadata) {
    override fun toString() = "EntryListRow(redacted)"
}
class EntryListSelection(val category: String?, val text: String, includes: List<String>,
    val sortMode: String) {
    val includes = includes.toList()
    override fun toString() = "EntryListSelection(redacted)"
}

/** Search, category filtering and stable ordering return source indices.
 * No clocks, sessions, native objects, document serialization or secret-bearing entry copies.
 */
class EntryListPolicy(private val text: EntryTextPolicy) {
    fun category(kind: String): String = when (kind) {
        "NOTE" -> "NOTES"
        "SSH_KEY" -> "SSH_KEYS"
        "PASSWORD", "PASSWORD_ARCHIVE" -> "PASSWORDS"
        "EMAIL" -> "EMAILS"
        else -> "OTP"
    }
    fun canReorder(selection: EntryListSelection): Boolean = selection.sortMode == "UNSORTED" &&
        selection.text.isBlank()

    fun visibleIndices(rows: List<EntryListRow>, selection: EntryListSelection): List<Int> {
        val indices = rows.indices.filter { index ->
            val row = rows[index]
            val matches = selection.text.isBlank() || matchesSearch(row.metadata, selection)
            matches && (selection.category == null || category(row.kind) == selection.category)
        }
        if (selection.sortMode == "UNSORTED") return indices
        return indices.sortedWith(Comparator { first, second ->
            val compared = compareFor(selection.sortMode, rows[first].metadata, rows[second].metadata)
            if (compared != 0) compared else first.compareTo(second)
        })
    }

    /**
     * The pairwise ordering rule for one sort mode — stated once here so the JVM hosts' sort and
     * this projection cannot order the same two entries differently. An unknown mode compares
     * equal; keeping the input order is the caller's stable sort, never a guess made here.
     */
    fun compareFor(sortMode: String, a: EntryMetadata, b: EntryMetadata): Int = when (sortMode) {
        "ISSUER" -> text.comparePrimary(a.issuer, b.issuer)
        "LABEL" -> text.comparePrimary(a.label, b.label)
        "LAST_USED" -> b.lastUsed.compareTo(a.lastUsed)
        "MOST_USED" -> b.usedFrequency.compareTo(a.usedFrequency)
        else -> 0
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
    private fun matchesSearch(metadata: EntryMetadata, selection: EntryListSelection): Boolean {
        val needle = selection.text
        return ("LABEL" in selection.includes && (text.contains(metadata.label, needle) || text.contains(metadata.hiddenLabel, needle))) ||
            ("ISSUER" in selection.includes && text.contains(metadata.issuer, needle))
    }
}
