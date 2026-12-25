package com.fairuniversal.offlineotp.desktop.control

import com.fairuniversal.offlineotp.ui.portable.AppPlatform
import com.fairuniversal.offlineotp.ui.portable.CardDisplayFlow
import com.fairuniversal.offlineotp.ui.portable.CardDisplayPort
import com.fairuniversal.offlineotp.ui.portable.PortableCardDisplaySelection
import com.fairuniversal.offlineotp.ui.portable.PlatformLimits
import com.fairuniversal.offlineotp.ui.portable.PortableCardLayout
import com.fairuniversal.offlineotp.ui.portable.PortableLabelDisplay

/** Native slot, typed snapshot, atomic storage and live-presentation capabilities only. */
class DesktopLayoutSettings(
    private val state: DesktopVaultState,
    private val read: () -> PortableCardDisplaySelection,
    private val writeSelection: (PortableCardDisplaySelection) -> Boolean
) {
    class Request internal constructor(val displaySelection: PortableCardDisplaySelection, internal val generation: Long) {
        internal var flow: CardDisplayFlow? = null
        val failed: Boolean get() = flow?.failed == true
    }
    var pending: Request? = null
        private set
    private var closed = false

    /**
     * The stored selection a session starts from — the one value the presenter and the dialog both
     * read. Reading it here, rather than field by field in the host, is what keeps the desktop's
     * first frame identical to the phone's.
     */
    fun storedSelection(): PortableCardDisplaySelection = read()

    fun open() {
        if (closed || state.isLocked) return
        pending?.flow?.close()
        pending = Request(read(), state.generation)
    }
    fun dismiss(request: Request) {
        request.flow?.close()
        if (pending === request) pending = null
    }
    fun close() { closed = true; pending?.flow?.close(); pending = null }

    fun flow(request: Request, active: () -> Boolean): CardDisplayFlow? {
        if (!valid(request)) return null
        return request.flow ?: CardDisplayFlow(object : CardDisplayPort {
            private val epoch = request.generation
            override fun generation() = state.generation
            override fun authorized() = active() && valid(request) && state.generation == epoch
            override fun persist(selection: PortableCardDisplaySelection) = authorized() && writeSelection(selection)
        }, request.displaySelection, unavailableTaps = desktopUnavailableTaps()).also { request.flow = it }
    }

    fun submit(request: Request, selection: PortableCardDisplaySelection, active: () -> Boolean,
               apply: (PortableCardDisplaySelection) -> Unit): Boolean {
        val operation = flow(request, active) ?: return false
        if (!operation.submit(selection) || !valid(request)) return false
        pending = null
        apply(operation.selection)
        return true
    }

    private fun valid(request: Request) = !closed && !state.isLocked && pending === request

    companion object {
        fun from(state: DesktopVaultState, controller: VaultController): DesktopLayoutSettings =
            DesktopLayoutSettings(state, { snapshot(controller) }, controller::trySaveCardDisplaySelection)

        /** Native stored types to the common presentation snapshot, without form policy. */
        internal fun snapshot(controller: VaultController) = PortableCardDisplaySelection(
            layout = PortableCardLayout.valueOf(controller.savedCardLayout().name),
            hideIssuer = controller.savedHideIssuer(), showPreviousToken = controller.savedShowPreviousToken(),
            tokenGroupSize = com.fairuniversal.offlineotp.ui.portable.PortableCodeFormat.normalizeGroupSize(
                controller.savedTokenGroupSize()), showIndividualCountdowns = controller.savedShowIndividualTimeouts(),
            labelDisplay = PortableLabelDisplay.valueOf(controller.savedLabelDisplay().name),
            showThumbnails = controller.savedShowThumbnails(), labelSizeSp = controller.savedLabelSizeSp(),
            highlightExpiringTokens = controller.savedHighlightToken(), tapSingle = controller.savedTapSingle(),
            tapDouble = controller.savedTapDouble(), hideGlobalTimeout = controller.savedHideGlobalTimeout(),
            tapToRevealTimeoutSeconds = controller.savedTapToRevealTimeoutSeconds(), thumbnailSizeDp = controller.savedThumbnailSizeDp(),
            focusSearchOnStart = controller.savedFocusSearchOnStart(), minimizeOnCopy = controller.savedMinimizeOnCopy()
        )
    }
}

/** Tap gestures this desktop system cannot carry out, from the one shared platform statement:
 * a Wayland session lets no app type into another, so send-keystrokes is unavailable there. */
private fun desktopUnavailableTaps(): Set<com.fairuniversal.offlineotp.ui.portable.PortableTapMode> {
    val osName = System.getProperty("os.name").orEmpty()
    val platform = when {
        osName.startsWith("Windows", ignoreCase = true) -> AppPlatform.WINDOWS
        osName.startsWith("Mac", ignoreCase = true) -> AppPlatform.MACOS
        else -> AppPlatform.LINUX
    }
    val canSendKeys = System.getenv("WAYLAND_DISPLAY").isNullOrEmpty() &&
        !System.getenv("XDG_SESSION_TYPE").equals("wayland", ignoreCase = true)
    return PlatformLimits.of(platform, canSendKeys).unavailableTaps
}
