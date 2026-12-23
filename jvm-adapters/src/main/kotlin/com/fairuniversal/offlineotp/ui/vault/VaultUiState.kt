package com.fairuniversal.offlineotp.ui.vault

import com.fairuniversal.offlineotp.Utilities.Constants
import com.fairuniversal.offlineotp.View.EntryListPresentation
import com.fairuniversal.offlineotp.ui.portable.PortableCardDisplayDefaults
import com.fairuniversal.offlineotp.ui.portable.PortableCardDisplaySelection
import com.fairuniversal.offlineotp.ui.portable.PortableCardLayout
import com.fairuniversal.offlineotp.ui.portable.PortableLabelDisplay
import com.fairuniversal.offlineotp.ui.portable.PortableTapMode
import com.fairuniversal.offlineotp.domain.OtpTiming

/** Display-only search and category selection; carries no session authority. */
data class VaultFilter(
    val query: String = "",
    val searchIncludes: List<Constants.SearchIncludes> = DEFAULT_SEARCH_INCLUDES,
    val category: EntryListPresentation.Category? = null
) {
    val hasQuery: Boolean get() = query.isNotBlank()
    fun withQuery(next: String): VaultFilter = copy(query = next)
    fun withCategory(next: EntryListPresentation.Category?): VaultFilter = copy(category = next)
    /** Clear the search without changing the user's tab. */
    fun clearedFilters(): VaultFilter = copy(query = "")

    companion object {
        fun of(selection: EntryListPresentation.Selection): VaultFilter = VaultFilter(
            query = selection.query, searchIncludes = selection.includes,
            category = selection.category)
        val DEFAULT_SEARCH_INCLUDES: List<Constants.SearchIncludes> = Constants.SearchIncludes.values().toList()
    }
}

/** One tab in the category strip. */
data class VaultCategoryTab(
    val category: EntryListPresentation.Category,
    val count: Int,
    val selected: Boolean
)

/** The core layout a portable one names; unknown names keep the shared default's layout. */
private fun coreCardLayout(layout: PortableCardLayout): Constants.CardLayouts =
    Constants.CardLayouts.values().firstOrNull { it.name == layout.name } ?: Constants.CardLayouts.DEFAULT

/** The core label display a portable one names; unknown names keep the shared default's display. */
private fun coreLabelDisplay(display: PortableLabelDisplay): Constants.LabelDisplay =
    Constants.LabelDisplay.values().firstOrNull { it.name == display.name } ?: Constants.LabelDisplay.TRUNCATE

/**
 * Per-host display settings the projection needs. Android and desktop read their own settings
 * stores and hand the values over, so the shared card logic never reaches for either one.
 *
 * Every default below is the shared one in [PortableCardDisplayDefaults], not a second opinion:
 * [from] is the single mapping from a stored selection, and a field a host leaves untouched must
 * render the same card as a vault that was never configured. It used to be three opinions — this
 * class said 42 dp thumbnails and standard-step countdowns on, the phone's resources said 46 dp and
 * countdowns off, and the desktop's controller said `ui_tap_single` starts at `REVEAL` — so the same
 * `SharedVaultEntryCard` drew two different apps before anyone touched a setting.
 */
data class VaultAppearance(
    /** Show issuer artwork; hosts without the asset pack still render a letter tile. */
    val showThumbnails: Boolean = PortableCardDisplayDefaults.showThumbnails,
    /** Android may retain its existing toolbar, tabs and tag drawer during migration. */
    val showControls: Boolean = true,
    val cardLayout: Constants.CardLayouts = coreCardLayout(PortableCardDisplayDefaults.layout),
    /** SP, not pixels: platform font scaling remains the renderer's responsibility. */
    val labelSizeSp: Int? = PortableCardDisplayDefaults.labelSizeSp.takeIf { it > 0 },
    /** DP; the mapper resolves a stored `0` ("no explicit size") to the shared default. */
    val thumbnailSizeDp: Float = PortableCardDisplayDefaults.thumbnailSizeDp.toFloat(),
    /** Long-label behaviour, from the user's settings. */
    val labelDisplay: Constants.LabelDisplay = coreLabelDisplay(PortableCardDisplayDefaults.labelDisplay),
    /** Whether the code is shown in groups at all; [tokenGroupSize] is the size of a group. */
    val groupTokens: Boolean = PortableCardDisplayDefaults.tokenGroupSize != 0,
    /** The chunk size codes are grouped at; [groupTokens] decides whether grouping happens. */
    val tokenGroupSize: Int? = PortableCardDisplayDefaults.tokenGroupSize,
    val showIssuer: Boolean = !PortableCardDisplayDefaults.hideIssuer,
    val showPreviousToken: Boolean = PortableCardDisplayDefaults.showPreviousToken,
    /** Non-default token steps always keep a countdown even when the standard-step one is off. */
    val showIndividualCountdowns: Boolean = PortableCardDisplayDefaults.showIndividualCountdowns,
    /** Hides the global 30-second rollover progress bar at the top of the vault when true. */
    val hideGlobalTimeout: Boolean = PortableCardDisplayDefaults.hideGlobalTimeout,
    /** Requests focus on the vault search box when the unlocked screen opens. */
    val focusSearchOnStart: Boolean = PortableCardDisplayDefaults.focusSearchOnStart,
    val hideCountdownWhenMasked: Boolean = false,
    /**
     * The single/double tap gestures from the stored selection. Render inputs, not host
     * opinions: the card adapters turn them into tap keys through the shared
     * `VaultCardTapProjection` (DV-05), so a vault with tap-to-nothing draws unclickable
     * cards on every build instead of cards that are clickable and do nothing.
     */
    val tapSingle: PortableTapMode = PortableCardDisplayDefaults.tapSingle,
    val tapDouble: PortableTapMode = PortableCardDisplayDefaults.tapDouble,
    /**
     * How many seconds before rollover a code is flagged as expiring: the one window
     * [OtpTiming.EXPIRY_WARNING_SECONDS] states, which the engine's `Entry.EXPIRY_TIME`, the Android
     * card and the iPhone's card all read.
     */
    val expiringSeconds: Int = OtpTiming.expiringSeconds(PortableCardDisplayDefaults.highlightExpiringTokens)
) {
    private val portableLayout: PortableCardLayout
        get() = PortableCardLayout.values().firstOrNull { it.name == cardLayout.name } ?: PortableCardLayout.DEFAULT

    private val portableLabelDisplay: PortableLabelDisplay
        get() = PortableLabelDisplay.values().firstOrNull { it.name == labelDisplay.name } ?: PortableLabelDisplay.TRUNCATE

    val labelMaxLines: Int get() = portableLabelDisplay.labelMaxLines(portableLayout)
    val scrollLabels: Boolean get() = portableLabelDisplay.scrollLabels
    val codeBelowIdentity: Boolean get() = portableLayout.codeBelowIdentity
    val cardVerticalPaddingDp: Int get() = portableLayout.cardVerticalPaddingDp

    companion object {
        /**
         * The one mapping from a stored [PortableCardDisplaySelection] to render inputs.
         *
         * Android's controller and the desktop's presenter both call this; neither keeps its own
         * field list any more. That list was the drift: the phone passed fourteen settings, the
         * desktop's host passed `cardLayout` and left the rest to this class's defaults, and the
         * desktop's `hideCountdownWhenMasked` was never set at all — so a tap-to-reveal vault masked
         * a countdown on the phone and printed the seconds on the desktop.
         *
         * `0` in a stored selection still means "no explicit size": a `0` label size keeps the
         * theme's sizes ([labelSizeSp] `null`), and a `0` thumbnail size draws
         * [PortableCardDisplayDefaults.thumbnailSizeDp]. "Never chosen" and "explicitly default"
         * therefore render the same card on every build, which is what
         * `VaultAppearanceDefaultsTest` pins.
         */
        fun from(selection: PortableCardDisplaySelection, showControls: Boolean = true): VaultAppearance {
            val customThumbnailDp = PortableCardLayout.normalizeThumbnailSizeDp(selection.thumbnailSizeDp)
            return VaultAppearance(
                showThumbnails = selection.showThumbnails,
                showControls = showControls,
                cardLayout = coreCardLayout(selection.layout),
                labelSizeSp = PortableTapMode.normalizeLabelSizeSp(selection.labelSizeSp).takeIf { it > 0 },
                thumbnailSizeDp = (customThumbnailDp.takeIf { it > 0 }
                    ?: PortableCardDisplayDefaults.thumbnailSizeDp).toFloat(),
                labelDisplay = coreLabelDisplay(selection.labelDisplay),
                groupTokens = selection.tokenGroupSize != 0,
                // A stored `null` is "never chosen" and `3` is the same choice spelled out: both
                // render the shared three-character grouping, so both map to one value here.
                tokenGroupSize = selection.tokenGroupSize?.takeIf { it > 0 }
                    ?: PortableCardDisplayDefaults.tokenGroupSize,
                showIssuer = !selection.hideIssuer,
                showPreviousToken = selection.showPreviousToken,
                showIndividualCountdowns = selection.showIndividualCountdowns,
                hideGlobalTimeout = selection.hideGlobalTimeout,
                focusSearchOnStart = selection.focusSearchOnStart,
                // Tap-to-reveal is what the phone's `getTapToReveal()` reads: a reveal on either
                // gesture. The phone already passes it to this rule; the desktop never did.
                hideCountdownWhenMasked = selection.tapSingle == PortableTapMode.REVEAL ||
                    selection.tapDouble == PortableTapMode.REVEAL,
                tapSingle = selection.tapSingle,
                tapDouble = selection.tapDouble,
                expiringSeconds = OtpTiming.expiringSeconds(selection.highlightExpiringTokens)
            )
        }
    }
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
