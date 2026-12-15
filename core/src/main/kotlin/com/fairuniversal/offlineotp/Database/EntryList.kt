package com.fairuniversal.offlineotp.Database

import com.fairuniversal.offlineotp.Utilities.Constants
import com.fairuniversal.offlineotp.domain.EntryListPolicy
import com.fairuniversal.offlineotp.domain.EntryListRow
import com.fairuniversal.offlineotp.domain.EntryListSelection
import com.fairuniversal.offlineotp.domain.EntryMetadata

import java.util.ArrayList
import java.util.Collections
import java.util.Comparator
import java.util.HashSet
import java.util.concurrent.atomic.AtomicLong
import com.fairuniversal.offlineotp.Utilities.TextCollation

/** The complete entry list; the adapter keeps a sorted/filtered copy of it. */
class EntryList {
    private val entries: ArrayList<Entry> = ArrayList()
    private val currentId: AtomicLong = AtomicLong()

    constructor() {}

    /** Adds the entry unless it is already in the list; returns whether it was added. */
    @Synchronized fun addEntry(newEntry: Entry): Boolean = addEntry(newEntry, false)

    /** Like [addEntry], but replaces an existing equal entry when [update] is true. */
    @Synchronized fun addEntry(newEntry: Entry, update: Boolean): Boolean {
        if (!entries.contains(newEntry)) {
            val newId = currentId.incrementAndGet()
            newEntry.setListId(newId)

            entries.add(newEntry)

            return true
        } else {
            if (update) {
                val oldIdx = entries.indexOf(newEntry)
                val oldEntry = entries[oldIdx]

                newEntry.setListId(oldEntry.getListId())
                entries[oldIdx] = newEntry
            }
        }

        return false
    }

    /** Adds a prevalidated batch only if no entry duplicates the list or another batch entry. */
    @Synchronized fun addDistinctEntries(newEntries: Collection<Entry>): Boolean {
        val seen = HashSet(entries)
        if (newEntries.any { !seen.add(it) }) return false
        for (entry in newEntries) {
            entry.setListId(currentId.incrementAndGet())
            entries.add(entry)
        }
        return true
    }

    /** Keeps the entries that are still present and adds or updates the given ones. */
    @Synchronized fun updateEntries(newEntries: ArrayList<Entry>, update: Boolean) {
        entries.retainAll(newEntries)

        for (e in newEntries) {
            addEntry(e, update)
        }
    }

    @Synchronized fun getEntry(pos: Int): Entry = entries[pos]

    /** Swaps two entries (used by drag & drop in the unsorted view). */
    @Synchronized fun swapEntries(fromPosition: Int, toPosition: Int) {
        Collections.swap(entries, fromPosition, toPosition)
    }

    @Synchronized fun removeEntry(pos: Int) {
        entries.removeAt(pos)
    }

    /**
     * Replaces the entry at [pos] in place, transferring the existing list id to [newEntry] so the
     * manual order and row identity survive an edit. Returns false when [pos] is out of bounds.
     */
    @Synchronized fun replaceEntry(pos: Int, newEntry: Entry): Boolean {
        if (pos < 0 || pos >= entries.size) return false
        newEntry.setListId(entries[pos].getListId())
        entries[pos] = newEntry
        return true
    }

    /** Position of the entry, or -1 if it is not in the list. */
    @Synchronized fun indexOf(e: Entry): Int = entries.indexOf(e)

    /** True if the list holds the same entries in the same order. */
    @Synchronized fun isEqual(otherEntries: ArrayList<Entry>): Boolean = entries == otherEntries

    @Synchronized fun getEntries(): ArrayList<Entry> = ArrayList(entries)

    /** True when a non-blank issuer is already present, ignoring surrounding space and case. */
    @Synchronized fun hasIssuer(issuer: String?): Boolean {
        val candidate = issuer?.trim().orEmpty()
        if (candidate.isEmpty()) return false
        return entries.any { existing -> existing.getIssuer().trim().equals(candidate, ignoreCase = true) }
    }

    @Synchronized fun getEntriesSorted(sortMode: Constants.SortMode): ArrayList<Entry> = sortEntries(entries, sortMode)

    companion object {
        /**
         * The one list policy: search semantics, category mapping and ordering rules live in
         * `:shared-domain` (`EntryListPolicy`), shared with the iOS list projection. The JVM
         * supplies only the platform text primitives, through [TextCollation.entryTextPolicy].
         */
        private val policy = EntryListPolicy(TextCollation.entryTextPolicy())

        private fun metadata(entry: Entry) = EntryMetadata(
            entry.getIssuer(), entry.getLabel(), entry.getHiddenLabel(),
            entry.getLastUsed(), entry.getUsedFrequency(), entry.areDetailsVisible())

        /** Returns a copy of [unsortedEntries] sorted by [sortMode]; the rule is the shared policy's. */
        @JvmStatic
        fun sortEntries(unsortedEntries: ArrayList<Entry>, sortMode: Constants.SortMode): ArrayList<Entry> {
            val sorted = ArrayList(unsortedEntries)
            if (sortMode != Constants.SortMode.UNSORTED) {
                Collections.sort(sorted, Comparator { first, second ->
                    policy.compareFor(sortMode.name, metadata(first), metadata(second))
                })
            }
            return sorted
        }
    }

    @Synchronized fun getFilteredEntries(constraint: CharSequence?, filterValues: List<Constants.SearchIncludes>, sortMode: Constants.SortMode): ArrayList<Entry> {
        val rows = entries.map { EntryListRow(it.getType().name, metadata(it)) }
        val selection = EntryListSelection(null, constraint?.toString() ?: "",
            filterValues.map { it.name }, sortMode.name)
        return ArrayList(policy.visibleIndices(rows, selection).map { entries[it] })
    }
}
