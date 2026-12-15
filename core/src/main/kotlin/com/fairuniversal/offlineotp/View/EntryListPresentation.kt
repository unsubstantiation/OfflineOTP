package com.fairuniversal.offlineotp.View

import com.fairuniversal.offlineotp.Database.Entry
import com.fairuniversal.offlineotp.Database.EntryList
import com.fairuniversal.offlineotp.Utilities.Constants
import com.fairuniversal.offlineotp.Utilities.TextCollation
import com.fairuniversal.offlineotp.domain.EntryListPolicy

import java.util.ArrayList

/**
 * Display-only projection over a borrowed EntryList. No Context, views, session authority or I/O.
 * Entries are borrowed, not copied/owned: clearing this projection must never destroy them.
 * Search covers the selected category (or the whole vault without a category).
 */
class EntryListPresentation(private val source: EntryList) {
    enum class Category { OTP, NOTES, SSH_KEYS, PASSWORDS, EMAILS }
    private var category: Category? = null

    private fun matches(entry: Entry, selected: Category?): Boolean =
        selected == null || categoryOf(entry) == selected

    companion object {
        /**
         * The tab that shows [entry]. The mapping itself is `:shared-domain`'s `EntryListPolicy.category`
         * — the same rule the iOS list projection uses — so a new entry kind lands in the right tab
         * on every client, not just the one whose mapping someone remembered to update. The
         * [Category] names are the policy's stored values.
         */
        @JvmStatic
        fun categoryOf(entry: Entry): Category = Category.valueOf(policy.category(entry.getType().name))

        private val policy = EntryListPolicy(TextCollation.entryTextPolicy())
    }

    /** Detached selection metadata for a renderer; reading it never changes the search revision. */
    class Selection(
        val category: Category?,
        val sortMode: Constants.SortMode,
        val query: String,
        val includes: List<Constants.SearchIncludes>
    )

    @Synchronized fun selection(): Selection =
        Selection(category, sortMode, searchQuery, ArrayList(searchIncludes))

    /** Invalidates in-flight searches; caller then refreshes its current search/category projection. */
    @Synchronized fun setCategory(value: Category?) { category = value; revision++ }

    private var displayed: ArrayList<Entry> = ArrayList()
    private var sortMode: Constants.SortMode = Constants.SortMode.UNSORTED
    private var searchQuery: String = ""
    private var searchIncludes: List<Constants.SearchIncludes> = emptyList()
    private var revision: Long = 0

    @Synchronized fun size(): Int = displayed.size
    @Synchronized fun get(position: Int): Entry = displayed[position]
    @Synchronized fun indexOf(entry: Entry): Int = displayed.indexOf(entry)
    @Synchronized fun sourceIndex(position: Int): Int = source.indexOf(displayed[position])
    @Synchronized fun getSortMode(): Constants.SortMode = sortMode

    @Synchronized fun setSortMode(mode: Constants.SortMode) {
        sortMode = mode
        revision++
    }

    /** Invalidates in-flight results before a new asynchronous search is scheduled. */
    @Synchronized fun setSearch(query: String, includes: List<Constants.SearchIncludes>) {
        searchQuery = query
        searchIncludes = includes.distinct().sortedBy { it.ordinal }
        revision++
    }

    /** Rebuild the search/category projection without any other filtering state. */
    @Synchronized fun refresh() {
        displayed = ArrayList(source.getFilteredEntries(searchQuery, searchIncludes, sortMode)
            .filter { matches(it, category) })
        revision++
    }

    /** Re-sort the current subset, not the complete vault, after usage changes. */
    @Synchronized fun resortAfterUsage(): Boolean {
        if (sortMode != Constants.SortMode.LAST_USED && sortMode != Constants.SortMode.MOST_USED)
            return false
        displayed = EntryList.sortEntries(displayed, sortMode)
        revision++
        return true
    }

    @Synchronized fun canDrag(): Boolean {
        return sortMode == Constants.SortMode.UNSORTED && searchQuery.isBlank() &&
            source.getEntries().filter { matches(it, category) } == displayed
    }

    @Synchronized fun showReorderedEntries() {
        displayed = ArrayList(source.getEntries().filter { matches(it, category) })
        revision++
    }

    @Synchronized fun removeDisplayed(position: Int) {
        displayed.removeAt(position)
        revision++
    }

    @Synchronized fun invalidateSearch() { revision++ }

    @Synchronized fun clear() {
        displayed.clear()
        searchQuery = ""
        searchIncludes = emptyList()
        revision++
    }

    /** Computes a borrowed projection; callers still enforce session/generation at publication. */
    fun search(constraint: CharSequence?, includes: List<Constants.SearchIncludes>): SearchResult {
        val version: Long
        val mode: Constants.SortMode
        val selected: Category?
        synchronized(this) {
            version = revision
            mode = sortMode
            selected = category
        }
        // Do not hold the presentation monitor during collection work.
        val query = constraint?.toString().orEmpty()
        val fields = includes.distinct().sortedBy { it.ordinal }
        val matches = ArrayList(source.getFilteredEntries(query, fields, mode).filter { matches(it, selected) })
        return SearchResult(this, version, matches, query, fields)
    }

    @Synchronized fun publishSearch(result: SearchResult): Boolean {
        synchronized(result) {
            if (result.owner !== this || result.revision != revision || result.entries == null ||
                    result.query != searchQuery ||
                    (searchQuery.isNotBlank() && result.includes != searchIncludes)) {
                result.close()
                return false
            }
            displayed = result.entries!!
            result.entries = null
            return true
        }
    }

    /** Owns only a list of borrowed references, never the entries/seeds themselves. */
    class SearchResult @JvmOverloads constructor(
        val owner: EntryListPresentation,
        val revision: Long,
        var entries: ArrayList<Entry>?,
        val query: String = "",
        val includes: List<Constants.SearchIncludes> = emptyList()
    ) : AutoCloseable {
        @Synchronized fun size(): Int = entries?.size ?: 0
        @Synchronized override fun close() { entries?.clear(); entries = null }
        override fun toString(): String = "EntrySearchResult(redacted)"
    }
}
