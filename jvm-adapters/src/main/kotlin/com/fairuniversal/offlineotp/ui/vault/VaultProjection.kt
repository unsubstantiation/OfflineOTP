package com.fairuniversal.offlineotp.ui.vault

import com.fairuniversal.offlineotp.Database.Entry
import com.fairuniversal.offlineotp.Database.EntryList
import com.fairuniversal.offlineotp.domain.EntryListSelection
import com.fairuniversal.offlineotp.domain.EntryMovePolicy
import com.fairuniversal.offlineotp.domain.EntryMoveRow
import com.fairuniversal.offlineotp.View.EntryListPresentation
import com.fairuniversal.offlineotp.ui.portable.VaultRolloverProjection
import com.fairuniversal.offlineotp.ui.portable.VaultEmptyStateKind
import com.fairuniversal.offlineotp.ui.portable.vaultEmptyStateKind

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
     * Points the shared presentation at [filter]: category and order, then search and refresh.
     *
     * Hosts with a synchronous filter call this and then [snapshot]. A host whose search is
     * asynchronous (Android runs it off the main thread and re-checks the presentation revision)
     * keeps that path and calls [snapshot] only, so this never overrides a revision check.
     */
    fun applyFilter(filter: VaultFilter): VaultProjection {
        appliedFilter = filter
        dirty = false
        presentation.setCategory(filter.category)
        presentation.setSearch(filter.query, filter.searchIncludes)
        presentation.refresh()
        return this
    }

    /** The revealed rows of the whole vault, on screen or not: the reveal timeout withdraws each. */
    fun revealedIds(): List<Long> =
        entries.getEntries().filter { it.areDetailsVisible() }.map { it.getListId() }

    /** Whether one row's protected content may be shown, copied or edited. */
    fun isRevealed(id: Long): Boolean =
        entries.getEntries().any { it.getListId() == id && it.areDetailsVisible() }

    /**
     * Builds the frame for [filter] at [nowMillis].
     *
     * What a row shows follows the entry's own `details_visible` ([VaultCards.of]), so every host's
     * frame conceals the same rows without passing a reveal set or a policy of its own.
     */
    fun snapshot(
        filter: VaultFilter,
        nowMillis: Long,
        appearance: VaultAppearance = VaultAppearance(),
        strings: VaultStrings = VaultStrings.English
    ): VaultUiState {
        // A mutation invalidates the rows; the frame that follows rebuilds them with the selection
        // this projection last applied, so every host gets fresh rows without re-filtering on every
        // clock tick.
        if (dirty) {
            dirty = false
            appliedFilter?.let { applyFilter(it) }
        }
        val nowSeconds = nowMillis / 1000L
        // One answer per frame, from the rule a press will be decided by: the arrows a host draws
        // and the move it accepts are the same predicate (`EntryMovePolicy.canMove`), so no client
        // can offer a move another one refuses.
        val canMove = canMoveNow()
        val cards = ArrayList<VaultCardState>(presentation.size())
        for (index in 0 until presentation.size()) {
            cards.add(card(presentation.get(index), nowSeconds, appearance, index, presentation.size(), canMove))
        }
        val all = entries.getEntries()
        val empty = emptyMessages(all.size, filter, strings)
        val rollover = VaultRolloverProjection.project(nowMillis, all.isNotEmpty(), appearance.expiringSeconds * 1000L)
        val globalProgress = rollover.progress
        val globalExpiring = rollover.expiring
        return VaultUiState(
            filter = filter,
            categories = EntryListPresentation.Category.entries.map { category ->
                VaultCategoryTab(
                    category = category,
                    count = all.count { EntryListPresentation.categoryOf(it) == category },
                    selected = category == filter.category
                )
            },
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
     * refreshes the cached code here (recomputed only when the step changed) before asking for the card. A token failure must not
     * take the whole list down with it, hence the `runCatching`.
     */
    private fun card(entry: Entry, nowSeconds: Long, appearance: VaultAppearance,
        index: Int, count: Int, canMove: Boolean): VaultCardState {
        if (VaultCards.hasCode(entry)) runCatching { entry.updateOTPAt(nowSeconds, false) }
        return VaultCards.of(entry, nowSeconds * 1000L, appearance).copy(
            canMoveUp = canMove && index > 0,
            canMoveDown = canMove && index < count - 1
        )
    }

    /**
     * The shared reorder predicate, fed with what this frame is about to draw: the rows in the
     * vault's own order and the same rows in the order the presentation shows them.
     */
    private fun canMoveNow(): Boolean {
        val current = presentation.selection()
        val stored = entries.getEntries().map { EntryMoveRow(it.getListId(), it.getType().name) }
        val displayed = (0 until presentation.size()).map { presentation.get(it).getListId() }
        return EntryMovePolicy.canMove(stored, displayed,
            EntryListSelection(current.category?.name, current.query, current.includes.map { it.name }))
    }

    /**
     * Which empty panel to show, if any. A filtered list with no rows must not read as an empty
     * vault: the two situations need different advice.
     */
    private fun emptyMessages(total: Int, filter: VaultFilter, strings: VaultStrings): Pair<String, String> =
        when (vaultEmptyStateKind(
            hasEntries = total > 0,
            hasQuery = filter.hasQuery,
            hasCategory = filter.category != null
        )) {
            VaultEmptyStateKind.VAULT -> strings.emptyTitle to strings.emptyDescription
            VaultEmptyStateKind.FILTERED -> strings.noMatchesTitle to strings.noMatchesDescription
            VaultEmptyStateKind.CATEGORY -> strings.emptyTabTitle to strings.emptyTabDescription
        }
}
