package com.fairuniversal.offlineotp.ui.vault

import com.fairuniversal.offlineotp.Database.Entry
import com.fairuniversal.offlineotp.Database.EntryList
import com.fairuniversal.offlineotp.Database.EntryTagFilter
import com.fairuniversal.offlineotp.Utilities.Constants
import com.fairuniversal.offlineotp.View.EntryListPresentation
import com.fairuniversal.offlineotp.domain.OtpTiming

/**
 * Turns the shared display projection into one immutable [VaultUiState].
 *
 * Both clients already agree on *which* entries a filter selects: that logic lives in
 * `EntryList`/`EntryListPresentation` and stays there. What used to be duplicated per client was
 * everything after that — grouping a code, counting seconds, choosing the empty message, deciding
 * when a note may be printed — and that is what this class centralizes.
 *
 * The per-row rules themselves live in [VaultCards], so a host that paints one row at a time asks
 * for one card and gets the same answer this class would have put in a frame.
 *
 * The projection is read-only with respect to ownership: it borrows entries, refreshes their cached
 * time token in place exactly like the existing cards do, and never retains an [Entry] in the state
 * it returns. A frame produced from a locked panel therefore contains strings only.
 */
class VaultProjection(
    private val entries: EntryList,
    private val presentation: EntryListPresentation
) {

    /** The last selection a host applied, so an invalidated frame can rebuild its rows. */
    private var appliedFilter: VaultFilter? = null
    private var dirty = false

    /**
     * Marks the rows stale after the vault changed, without knowing the selection. The next
     * [snapshot] re-applies [appliedFilter] once, so a mutation refreshes the list and a frame that
     * follows no mutation costs nothing.
     */
    fun invalidate() {
        dirty = true
    }

    /**
     * Points the shared presentation at [filter]: tab, order, search and tag selection, in the one
     * order that is correct (`setCategory`/`setSortMode`, then the search, then the tag refresh —
     * a tag refresh re-runs the search when a query is active, exactly as `EntryList` defines it).
     *
     * Hosts with a synchronous filter call this and then [snapshot]. A host whose search is
     * asynchronous (Android runs it off the main thread and re-checks the presentation revision)
     * keeps that path and calls [snapshot] only, so this never overrides a revision check.
     */
    fun applyFilter(filter: VaultFilter): VaultProjection {
        appliedFilter = filter
        dirty = false
        presentation.setCategory(filter.category)
        presentation.setSortMode(filter.sortMode)
        presentation.setSearch(filter.query, filter.searchIncludes)
        when (filter.combination) {
            // Android's rule: a live search replaces the tag selection (`refreshTags` prefers the
            // query whenever one is set), so the core projection already does the right thing.
            VaultFilterCombination.SEARCH_OVERRIDES_TAGS ->
                presentation.filterByTags(
                    filter.selectedTags, filter.untaggedSelected, filter.tagFunctionality
                )
            // The desktop rule: search and tags both narrow the list, so the tag test is applied to
            // the search result before it is published. Same rule and same core matcher the desktop
            // list used, now in one place.
            VaultFilterCombination.SEARCH_AND_TAGS -> {
                val result = presentation.search(filter.query, filter.searchIncludes)
                if (filter.hasTagFilter) {
                    result.entries?.removeAll { entry ->
                        !EntryTagFilter.matches(
                            entry, filter.selectedTags, filter.untaggedSelected, filter.tagFunctionality
                        )
                    }
                }
                presentation.publishSearch(result)
            }
        }
        return this
    }

    /** [applyFilter] followed by [snapshot]: one frame for a host that owns no async search. */
    fun refresh(
        filter: VaultFilter,
        nowMillis: Long,
        revealedIds: Set<Long> = emptySet(),
        appearance: VaultAppearance = VaultAppearance(),
        strings: VaultStrings = VaultStrings.English
    ): VaultUiState = applyFilter(filter).snapshot(filter, nowMillis, revealedIds, appearance, strings)

    /**
     * Builds the frame for [filter] at [nowMillis].
     *
     * [revealedIds] holds the stable ids whose protected content is on screen; the frame contains
     * that content only for those ids. The caller must clear the set when the session locks.
     *
     * [detailLabel] supplies the auxiliary line shown under a revealed row's title; the default draws
     * nothing, because the desktop renderer has never shown that line. `VaultCards.detailLabel` is the
     * rule every host that does show it should pass.
     *
     * A row whose entry has its own details hidden (`Entry.areDetailsVisible()` is false, persisted as
     * `details_visible`) is always concealed: it keeps its identity and placement and loses every
     * protected or identifying value (code, tags, artwork, counter, timings, copy and reveal
     * affordances). [concealed] is an *extra* host policy on top of that rule, never a way around it —
     * the desktop client used to pass nothing and render entries hidden on the phone in full, because
     * the rule lived only in Android's lambda.
     */
    fun snapshot(
        filter: VaultFilter,
        nowMillis: Long,
        revealedIds: Set<Long> = emptySet(),
        appearance: VaultAppearance = VaultAppearance(),
        strings: VaultStrings = VaultStrings.English,
        concealed: (Entry) -> Boolean = { false },
        detailLabel: (Entry) -> String = { "" }
    ): VaultUiState {
        // A mutation invalidates the rows; the frame that follows rebuilds them with the selection
        // this projection last applied, so every host gets fresh rows without re-filtering on every
        // clock tick.
        if (dirty) {
            dirty = false
            appliedFilter?.let { applyFilter(it) }
        }
        val nowSeconds = nowMillis / 1000L
        val cards = ArrayList<VaultCardState>(presentation.size())
        for (index in 0 until presentation.size()) {
            val entry = presentation.get(index)
            cards.add(
                card(entry, nowSeconds, entry.getListId() in revealedIds, appearance, index,
                    presentation.size(), concealed(entry) || !entry.areDetailsVisible(), detailLabel)
            )
        }
        val all = entries.getEntries()
        val empty = emptyMessages(all.size, filter, strings)
        val periodMillis = OtpTiming.periodMillis()
        val remainingMillis = periodMillis - Math.floorMod(nowMillis, periodMillis)
        val globalProgress = if (all.isEmpty()) 0f else (remainingMillis.toFloat() / periodMillis).coerceIn(0f, 1f)
        val globalExpiring = all.isNotEmpty() && appearance.expiringSeconds > 0 &&
            remainingMillis <= appearance.expiringSeconds * 1000L
        return VaultUiState(
            filter = filter,
            categories = EntryListPresentation.Category.entries.map { category ->
                VaultCategoryTab(
                    category = category,
                    count = all.count { EntryListPresentation.categoryOf(it) == category },
                    selected = category == filter.category
                )
            },
            tags = tagChips(all, filter, strings),
            sortOptions = Constants.SortMode.entries
                .map { VaultSortOption(it, it == filter.sortMode) },
            cards = cards,
            emptyTitle = empty.first,
            emptyDescription = empty.second,
            totalEntries = all.size,
            globalProgress = globalProgress,
            globalExpiring = globalExpiring
        )
    }

    /**
     * Builds one row. [nowSeconds] is sampled once per frame by [snapshot].
     *
     * The row itself is [VaultCards.of]; the frame is the one host that also owns the tick, so it
     * refreshes the cached code here (same reuse rule as the Android card and the Swing table:
     * recompute only when the step changed) before asking for the card. A token failure must not
     * take the whole list down with it, hence the `runCatching`.
     */
    private fun card(entry: Entry, nowSeconds: Long, revealed: Boolean, appearance: VaultAppearance,
        index: Int, count: Int, concealed: Boolean, detailLabel: (Entry) -> String): VaultCardState {
        if (VaultCards.hasCode(entry)) runCatching { entry.updateOTPAt(nowSeconds, false) }
        // The shared reorder rule decides whether a row may move, so the frame answers the
        // question once instead of every host re-deriving it from its own presentation.
        val canMove = presentation.canDrag()
        val placed = VaultCards.of(entry, nowSeconds * 1000L, revealed && !concealed, appearance).copy(
            canMoveUp = canMove && index > 0,
            canMoveDown = canMove && index < count - 1
        )
        if (!concealed) {
            // The auxiliary line under a revealed title is a per-entry rule (`VaultCards.detailLabel`),
            // so the frame attaches it: a host used to copy every card afterwards and index back into
            // its own list to find the entry, which silently mismatched once a frame was reordered.
            if (!revealed) return placed
            val label = detailLabel(entry)
            return if (label.isEmpty()) placed else placed.copy(detailLabel = label)
        }
        // Concealment is decided here, once, instead of by each host copying cards afterwards: the
        // row keeps identity, kind and placement and drops every value the vault would not show.
        return placed.copy(
            detailsVisible = false,
            token = null,
            previousToken = null,
            tags = emptyList(),
            thumbnailName = "",
            counter = null,
            remainingSeconds = null,
            progress = null,
            customPeriodSeconds = null,
            expiring = false,
            revealed = false,
            revealedContent = null,
            detailLabel = null,
            pinRequired = false,
            copyable = false,
            canCopyAccount = false,
            canCopyPassword = false,
            canEditPassword = false
        )
    }

    /** Tag chips: one per tag in use, in the shared tag order, plus the untagged pseudo chip. */
    private fun tagChips(entries: List<Entry>, filter: VaultFilter, strings: VaultStrings): List<VaultTagChip> {
        val counts = this.entries.getTagCounts()
        val chips = ArrayList<VaultTagChip>(counts.size + 1)
        for (tag in this.entries.getSortedTags()) {
            chips.add(VaultTagChip(tag, counts[tag] ?: 0, tag in filter.selectedTags))
        }
        val untagged = entries.count { it.getTags().isEmpty() }
        if (untagged > 0 || filter.untaggedSelected) {
            chips.add(
                VaultTagChip(
                    name = strings.tagChipUntagged,
                    count = untagged,
                    selected = filter.untaggedSelected,
                    isUntagged = true
                )
            )
        }
        return chips
    }

    /**
     * Which empty panel to show, if any. A filtered list with no rows must not read as an empty
     * vault: the two situations need different advice.
     */
    private fun emptyMessages(total: Int, filter: VaultFilter, strings: VaultStrings): Pair<String, String> = when {
        total == 0 -> strings.emptyTitle to strings.emptyDescription
        filter.hasQuery || filter.hasTagFilter -> strings.noMatchesTitle to strings.noMatchesDescription
        filter.category != null -> strings.emptyTabTitle to strings.emptyTabDescription
        else -> strings.emptyTitle to strings.emptyDescription
    }
}
