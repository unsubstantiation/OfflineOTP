package com.fairuniversal.offlineotp.desktop.control

import com.fairuniversal.offlineotp.Utilities.Constants
import com.fairuniversal.offlineotp.ui.portable.PortableCardDisplaySelection
import com.fairuniversal.offlineotp.ui.portable.PortableTapMode
import com.fairuniversal.offlineotp.ui.portable.PortableCardLayout
import com.fairuniversal.offlineotp.ui.portable.PortableLabelDisplay

/** Save before applying to the presenter; stale/expired requests cannot change the current view. */
class DesktopLayoutSettings(
    private val state: DesktopVaultState,
    private val read: () -> Constants.CardLayouts,
    private val write: (Constants.CardLayouts) -> Boolean,
    private val readHideIssuer: () -> Boolean = { false },
    private val writeHideIssuer: (Boolean) -> Boolean = { true },
    private val readShowPreviousToken: () -> Boolean = { true },
    private val writeShowPreviousToken: (Boolean) -> Boolean = { true },
    private val readTokenGroupSize: () -> Int? = { null },
    private val writeTokenGroupSize: (Int?) -> Boolean = { true },
    private val readShowIndividualTimeouts: () -> Boolean = { true },
    private val writeShowIndividualTimeouts: (Boolean) -> Boolean = { true },
    private val readLabelDisplay: () -> Constants.LabelDisplay = { Constants.LabelDisplay.TRUNCATE },
    private val writeLabelDisplay: (Constants.LabelDisplay) -> Boolean = { true },
    private val readShowThumbnails: () -> Boolean = { true },
    private val writeShowThumbnails: (Boolean) -> Boolean = { true },
    private val readLabelSizeSp: () -> Int = { 0 },
    private val writeLabelSizeSp: (Int) -> Boolean = { true },
    private val readHighlightToken: () -> Boolean = { true },
    private val writeHighlightToken: (Boolean) -> Boolean = { true },
    private val readTapSingle: () -> PortableTapMode = { PortableTapMode.REVEAL },
    private val writeTapSingle: (PortableTapMode) -> Boolean = { true },
    private val readTapDouble: () -> PortableTapMode = { PortableTapMode.NOTHING },
    private val writeTapDouble: (PortableTapMode) -> Boolean = { true },
    private val readHideGlobalTimeout: () -> Boolean = { false },
    private val writeHideGlobalTimeout: (Boolean) -> Boolean = { true },
    private val readTapToRevealTimeout: () -> Int = { 0 },
    private val writeTapToRevealTimeout: (Int) -> Boolean = { true },
    private val readThumbnailSizeDp: () -> Int = { 0 },
    private val writeThumbnailSizeDp: (Int) -> Boolean = { true },
    private val readFocusSearchOnStart: () -> Boolean = { false },
    private val writeFocusSearchOnStart: (Boolean) -> Boolean = { true },
    private val readMinimizeOnCopy: () -> Boolean = { false },
    private val writeMinimizeOnCopy: (Boolean) -> Boolean = { true },
    private val writeSelection: ((PortableCardDisplaySelection) -> Boolean)? = null
) {
    class Request internal constructor(
        val current: Constants.CardLayouts,
        val hideIssuer: Boolean = false,
        val showPreviousToken: Boolean = true,
        val tokenGroupSize: Int? = null,
        val showIndividualTimeouts: Boolean = true,
        val labelDisplay: Constants.LabelDisplay = Constants.LabelDisplay.TRUNCATE,
        val showThumbnails: Boolean = true,
        val labelSizeSp: Int = 0,
        val highlightToken: Boolean = true,
        val tapSingle: PortableTapMode = PortableTapMode.REVEAL,
        val tapDouble: PortableTapMode = PortableTapMode.NOTHING,
        val hideGlobalTimeout: Boolean = false,
        val tapToRevealTimeoutSeconds: Int = 0,
        val thumbnailSizeDp: Int = 0,
        val focusSearchOnStart: Boolean = false,
        val minimizeOnCopy: Boolean = false
    ) {
        /** Engine enum conversion only; common SettingsSurface owns form/callback assembly. */
        val displaySelection: PortableCardDisplaySelection get() = PortableCardDisplaySelection(
            layout = PortableCardLayout.valueOf(current.name), hideIssuer = hideIssuer,
            showPreviousToken = showPreviousToken, tokenGroupSize = tokenGroupSize,
            showIndividualCountdowns = showIndividualTimeouts,
            labelDisplay = PortableLabelDisplay.valueOf(labelDisplay.name), showThumbnails = showThumbnails,
            labelSizeSp = labelSizeSp, highlightExpiringTokens = highlightToken,
            tapSingle = tapSingle, tapDouble = tapDouble, hideGlobalTimeout = hideGlobalTimeout,
            tapToRevealTimeoutSeconds = tapToRevealTimeoutSeconds, thumbnailSizeDp = thumbnailSizeDp,
            focusSearchOnStart = focusSearchOnStart, minimizeOnCopy = minimizeOnCopy)
        var failed = false
            internal set
    }
    var pending: Request? = null
        private set
    private var closed = false
    fun open() {
        if (!closed && !state.isLocked) {
            pending = Request(
                read(),
                readHideIssuer(),
                readShowPreviousToken(),
                readTokenGroupSize(),
                readShowIndividualTimeouts(),
                readLabelDisplay(),
                readShowThumbnails(),
                readLabelSizeSp(),
                readHighlightToken(),
                readTapSingle(),
                readTapDouble(),
                readHideGlobalTimeout(),
                readTapToRevealTimeout(),
                readThumbnailSizeDp(),
                readFocusSearchOnStart(),
                readMinimizeOnCopy()
            )
        }
    }
    fun dismiss(request: Request) { if (pending === request) pending = null }
    fun close() { closed = true; pending = null }

    /** Exceptions from a settings write become [false], never a thrown save. */
    private fun caught(block: () -> Boolean): () -> Boolean =
        { try { block() } catch (_: Exception) { false } }

    /**
     * The shared atomicity rule for every save path: the steps run in order and a failed step stops
     * the cascade, so a half-saved appearance never reports itself saved. A stale or expired
     * request aborts without marking [Request.failed]; only a completed cascade that reached a
     * failing step marks the request failed. Check the old deadline even on failure, before
     * touching a dialog or live appearance — the guard may synchronously close/replace the
     * request, so identity is re-checked afterwards.
     */
    private fun cascade(request: Request, active: () -> Boolean, steps: List<() -> Boolean>): Boolean {
        if (!valid(request) || !active() || !valid(request)) return false
        var ok = true
        for (step in steps) {
            if (!ok) break
            ok = step()
        }
        if (!active() || !valid(request)) return false
        if (!ok) { request.failed = true; return false }
        return true
    }

    /** Selection-carrying steps shared by the overloads that save more than the layout alone. */
    private fun layoutSteps(layout: Constants.CardLayouts): MutableList<() -> Boolean> =
        mutableListOf(caught { write(layout) })

    fun submit(request: Request, layout: Constants.CardLayouts, active: () -> Boolean,
               apply: (Constants.CardLayouts) -> Unit): Boolean {
        if (!cascade(request, active, layoutSteps(layout))) return false
        pending = null; apply(layout); return true
    }
    fun submit(
        request: Request,
        layout: Constants.CardLayouts,
        hideIssuer: Boolean,
        active: () -> Boolean,
        apply: (Constants.CardLayouts, Boolean) -> Unit
    ): Boolean {
        val steps = layoutSteps(layout).apply { add(caught { writeHideIssuer(hideIssuer) }) }
        if (!cascade(request, active, steps)) return false
        pending = null; apply(layout, hideIssuer); return true
    }
    fun submit(
        request: Request,
        layout: Constants.CardLayouts,
        hideIssuer: Boolean,
        showPreviousToken: Boolean,
        tokenGroupSize: Int?,
        active: () -> Boolean,
        apply: (Constants.CardLayouts, Boolean, Boolean, Int?) -> Unit
    ): Boolean {
        val steps = layoutSteps(layout).apply {
            add(caught { writeHideIssuer(hideIssuer) })
            add(caught { writeShowPreviousToken(showPreviousToken) })
            add(caught { writeTokenGroupSize(tokenGroupSize) })
        }
        if (!cascade(request, active, steps)) return false
        pending = null; apply(layout, hideIssuer, showPreviousToken, tokenGroupSize); return true
    }
    fun submit(
        request: Request,
        layout: Constants.CardLayouts,
        hideIssuer: Boolean,
        showPreviousToken: Boolean,
        tokenGroupSize: Int?,
        showIndividualTimeouts: Boolean,
        active: () -> Boolean,
        apply: (Constants.CardLayouts, Boolean, Boolean, Int?, Boolean) -> Unit
    ): Boolean {
        val steps = layoutSteps(layout).apply {
            add(caught { writeHideIssuer(hideIssuer) })
            add(caught { writeShowPreviousToken(showPreviousToken) })
            add(caught { writeTokenGroupSize(tokenGroupSize) })
            add(caught { writeShowIndividualTimeouts(showIndividualTimeouts) })
        }
        if (!cascade(request, active, steps)) return false
        pending = null; apply(layout, hideIssuer, showPreviousToken, tokenGroupSize, showIndividualTimeouts); return true
    }
    fun submit(
        request: Request,
        layout: Constants.CardLayouts,
        hideIssuer: Boolean,
        showPreviousToken: Boolean,
        tokenGroupSize: Int?,
        showIndividualTimeouts: Boolean,
        labelDisplay: Constants.LabelDisplay,
        showThumbnails: Boolean,
        active: () -> Boolean,
        apply: (Constants.CardLayouts, Boolean, Boolean, Int?, Boolean, Constants.LabelDisplay, Boolean) -> Unit
    ): Boolean {
        val steps = layoutSteps(layout).apply {
            add(caught { writeHideIssuer(hideIssuer) })
            add(caught { writeShowPreviousToken(showPreviousToken) })
            add(caught { writeTokenGroupSize(tokenGroupSize) })
            add(caught { writeShowIndividualTimeouts(showIndividualTimeouts) })
            add(caught { writeLabelDisplay(labelDisplay) })
            add(caught { writeShowThumbnails(showThumbnails) })
        }
        if (!cascade(request, active, steps)) return false
        pending = null
        apply(layout, hideIssuer, showPreviousToken, tokenGroupSize, showIndividualTimeouts, labelDisplay, showThumbnails)
        return true
    }
    fun submit(
        request: Request,
        layout: Constants.CardLayouts,
        hideIssuer: Boolean,
        showPreviousToken: Boolean,
        tokenGroupSize: Int?,
        showIndividualTimeouts: Boolean,
        labelDisplay: Constants.LabelDisplay,
        showThumbnails: Boolean,
        labelSizeSp: Int,
        highlightToken: Boolean,
        tapSingle: PortableTapMode,
        tapDouble: PortableTapMode,
        active: () -> Boolean,
        apply: (
            Constants.CardLayouts,
            Boolean,
            Boolean,
            Int?,
            Boolean,
            Constants.LabelDisplay,
            Boolean,
            Int,
            Boolean,
            PortableTapMode,
            PortableTapMode
        ) -> Unit
    ): Boolean {
        val steps = layoutSteps(layout).apply {
            add(caught { writeHideIssuer(hideIssuer) })
            add(caught { writeShowPreviousToken(showPreviousToken) })
            add(caught { writeTokenGroupSize(tokenGroupSize) })
            add(caught { writeShowIndividualTimeouts(showIndividualTimeouts) })
            add(caught { writeLabelDisplay(labelDisplay) })
            add(caught { writeShowThumbnails(showThumbnails) })
            add(caught { writeLabelSizeSp(labelSizeSp) })
            add(caught { writeHighlightToken(highlightToken) })
            add(caught { writeTapSingle(tapSingle) })
            add(caught { writeTapDouble(tapDouble) })
        }
        if (!cascade(request, active, steps)) return false
        pending = null
        apply(
            layout,
            hideIssuer,
            showPreviousToken,
            tokenGroupSize,
            showIndividualTimeouts,
            labelDisplay,
            showThumbnails,
            labelSizeSp,
            highlightToken,
            tapSingle,
            tapDouble
        )
        return true
    }

    fun submit(
        request: Request,
        selection: PortableCardDisplaySelection,
        active: () -> Boolean,
        apply: (PortableCardDisplaySelection) -> Unit
    ): Boolean {
        if (writeSelection != null) {
            if (!cascade(request, active, listOf(caught { writeSelection.invoke(selection) }))) return false
            pending = null; apply(selection); return true
        }
        val resolvedLayout = Constants.CardLayouts.values()
            .firstOrNull { it.name == selection.layout.name } ?: Constants.CardLayouts.DEFAULT
        val resolvedLabelDisplay = Constants.LabelDisplay.values()
            .firstOrNull { it.name == selection.labelDisplay.name } ?: Constants.LabelDisplay.TRUNCATE
        val steps = layoutSteps(resolvedLayout).apply {
            add(caught { writeHideIssuer(selection.hideIssuer) })
            add(caught { writeShowPreviousToken(selection.showPreviousToken) })
            add(caught { writeTokenGroupSize(selection.tokenGroupSize) })
            add(caught { writeShowIndividualTimeouts(selection.showIndividualCountdowns) })
            add(caught { writeLabelDisplay(resolvedLabelDisplay) })
            add(caught { writeShowThumbnails(selection.showThumbnails) })
            add(caught { writeLabelSizeSp(selection.labelSizeSp) })
            add(caught { writeHighlightToken(selection.highlightExpiringTokens) })
            add(caught { writeTapSingle(selection.tapSingle) })
            add(caught { writeTapDouble(selection.tapDouble) })
            add(caught { writeHideGlobalTimeout(selection.hideGlobalTimeout) })
            add(caught { writeTapToRevealTimeout(selection.tapToRevealTimeoutSeconds) })
            add(caught { writeThumbnailSizeDp(selection.thumbnailSizeDp) })
            add(caught { writeFocusSearchOnStart(selection.focusSearchOnStart) })
            add(caught { writeMinimizeOnCopy(selection.minimizeOnCopy) })
        }
        if (!cascade(request, active, steps)) return false
        pending = null
        apply(selection)
        return true
    }

    private fun valid(request: Request) = !closed && !state.isLocked && pending === request

    companion object {
        /**
         * Wires the controller's stored/saved settings into one [DesktopLayoutSettings] — the
         * single binding list shared by the Compose host and the tests, so a new setting is
         * wired here exactly once.
         */
        fun from(state: DesktopVaultState, controller: VaultController): DesktopLayoutSettings =
            DesktopLayoutSettings(
                state,
                controller::savedCardLayout,
                controller::trySaveCardLayout,
                controller::savedHideIssuer,
                controller::trySaveHideIssuer,
                controller::savedShowPreviousToken,
                controller::trySaveShowPreviousToken,
                controller::savedTokenGroupSize,
                controller::trySaveTokenGroupSize,
                controller::savedShowIndividualTimeouts,
                controller::trySaveShowIndividualTimeouts,
                controller::savedLabelDisplay,
                controller::trySaveLabelDisplay,
                controller::savedShowThumbnails,
                controller::trySaveShowThumbnails,
                controller::savedLabelSizeSp,
                controller::trySaveLabelSizeSp,
                controller::savedHighlightToken,
                controller::trySaveHighlightToken,
                controller::savedTapSingle,
                controller::trySaveTapSingle,
                controller::savedTapDouble,
                controller::trySaveTapDouble,
                controller::savedHideGlobalTimeout,
                controller::trySaveHideGlobalTimeout,
                controller::savedTapToRevealTimeoutSeconds,
                controller::trySaveTapToRevealTimeoutSeconds,
                controller::savedThumbnailSizeDp,
                controller::trySaveThumbnailSizeDp,
                controller::savedFocusSearchOnStart,
                controller::trySaveFocusSearchOnStart,
                controller::savedMinimizeOnCopy,
                controller::trySaveMinimizeOnCopy,
                writeSelection = controller::trySaveCardDisplaySelection
            )
    }
}
