package com.fairuniversal.offlineotp.ui.vault

import com.fairuniversal.offlineotp.Utilities.Constants
import com.fairuniversal.offlineotp.View.EntryListPresentation
import com.fairuniversal.offlineotp.ui.portable.PortableCardLayout
import com.fairuniversal.offlineotp.ui.portable.PortableLabelDisplay
import com.fairuniversal.offlineotp.domain.OtpTiming

/** Display-only search, category and order selection; carries no session authority. */
data class VaultFilter(
    val query: String = "",
    val searchIncludes: List<Constants.SearchIncludes> = DEFAULT_SEARCH_INCLUDES,
    val sortMode: Constants.SortMode = Constants.SortMode.UNSORTED,
    val category: EntryListPresentation.Category? = null
) {
    val hasQuery: Boolean get() = query.isNotBlank()
    fun withQuery(next: String): VaultFilter = copy(query = next)
    fun withCategory(next: EntryListPresentation.Category?): VaultFilter = copy(category = next)
    fun withSortMode(next: Constants.SortMode): VaultFilter = copy(sortMode = next)
    /** Clear the search without changing the user's tab or order. */
    fun clearedFilters(): VaultFilter = copy(query = "")

    companion object {
        fun of(selection: EntryListPresentation.Selection): VaultFilter = VaultFilter(
            query = selection.query, searchIncludes = selection.includes,
            category = selection.category, sortMode = selection.sortMode)
        val DEFAULT_SEARCH_INCLUDES: List<Constants.SearchIncludes> = Constants.SearchIncludes.values().toList()
    }
}

/** One tab in the category strip. */
data class VaultCategoryTab(
    val category: EntryListPresentation.Category,
    val count: Int,
    val selected: Boolean
)

/** One list order, for the shared sort menu. */
data class VaultSortOption(
    val mode: Constants.SortMode,
    val selected: Boolean
)

/**
 * Per-host display settings the projection needs. Android and desktop read their own settings
 * stores and hand the values over, so the shared card logic never reaches for either one.
 */
data class VaultAppearance(
    /** Show issuer artwork; hosts without the asset pack still render a letter tile. */
    val showThumbnails: Boolean = true,
    /** Android may retain its existing toolbar, tabs and tag drawer during migration. */
    val showControls: Boolean = true,
    val cardLayout: Constants.CardLayouts = Constants.CardLayouts.DEFAULT,
    /** SP, not pixels: platform font scaling remains the renderer's responsibility. */
    val labelSizeSp: Int? = null,
    /** DP; Android converts the stored pixel dimension using its display density. */
    val thumbnailSizeDp: Float = 42f,
    /** Long-label behaviour, from the user's settings. */
    val labelDisplay: Constants.LabelDisplay = Constants.LabelDisplay.TRUNCATE,
    /** Group a six-digit code into halves. */
    val groupTokens: Boolean = true,
    /** Null keeps the desktop half-split convention; a value uses Android right-aligned groups. */
    val tokenGroupSize: Int? = null,
    val showIssuer: Boolean = true,
    val showPreviousToken: Boolean = true,
    /** Non-default token steps always keep a countdown even when the standard-step one is off. */
    val showIndividualCountdowns: Boolean = true,
    /** Hides the global 30-second rollover progress bar at the top of the vault when true. */
    val hideGlobalTimeout: Boolean = false,
    /** Requests focus on the vault search box when the unlocked screen opens. */
    val focusSearchOnStart: Boolean = false,
    val hideCountdownWhenMasked: Boolean = false,
    /**
     * How many seconds before rollover a code is flagged as expiring: the one window
     * [OtpTiming.EXPIRY_WARNING_SECONDS] states, which the engine's `Entry.EXPIRY_TIME`, the Android
     * card and the iPhone's card all read.
     */
    val expiringSeconds: Int = OtpTiming.EXPIRY_WARNING_SECONDS
) {
    private val portableLayout: PortableCardLayout
        get() = PortableCardLayout.values().firstOrNull { it.name == cardLayout.name } ?: PortableCardLayout.DEFAULT

    private val portableLabelDisplay: PortableLabelDisplay
        get() = PortableLabelDisplay.values().firstOrNull { it.name == labelDisplay.name } ?: PortableLabelDisplay.TRUNCATE

    val labelMaxLines: Int get() = portableLabelDisplay.labelMaxLines(portableLayout)
    val scrollLabels: Boolean get() = portableLabelDisplay.scrollLabels
    val codeBelowIdentity: Boolean get() = portableLayout.codeBelowIdentity
    val cardVerticalPaddingDp: Int get() = portableLayout.cardVerticalPaddingDp
}

/**
 * One immutable frame of the vault screen.
 *
 * Everything the composables need is here, so a host only has to rebuild this value when its
 * entries, filter or clock step changes. [cards] borrow nothing: they are plain strings computed
 * for this frame, which is what lets a Compose recomposition drop a locked frame safely.
 */
data class VaultUiState(
    val filter: VaultFilter = VaultFilter(),
    val categories: List<VaultCategoryTab> = emptyList(),
    val sortOptions: List<VaultSortOption> = emptyList(),
    val cards: List<VaultCardState> = emptyList(),
    val emptyTitle: String = "",
    val emptyDescription: String = "",
    /** Total entries in the vault, used for the header count. */
    val totalEntries: Int = 0,
    /** Standard 30-second TOTP window fraction (`0f..1f`), or `0f` when the vault is empty. */
    val globalProgress: Float = 0f,
    /** True during the final rollover warning window of the global 30-second step. */
    val globalExpiring: Boolean = false
) {
    val isEmpty: Boolean get() = cards.isEmpty()

    // Card ids are not secrets, but keep the diagnostics scoped to the shape of the frame.
    override fun toString(): String =
        "VaultUiState(cards=${cards.size}, categories=${categories.size}, " +
            "filtered=${filter.hasQuery})"
}
