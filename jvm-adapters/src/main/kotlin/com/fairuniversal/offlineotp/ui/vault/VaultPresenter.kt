package com.fairuniversal.offlineotp.ui.vault

import com.fairuniversal.offlineotp.ui.portable.PortableCardDisplayDefaults
import com.fairuniversal.offlineotp.ui.portable.PortableCardDisplaySelection
import com.fairuniversal.offlineotp.ui.portable.PortableTapMode
import com.fairuniversal.offlineotp.ui.portable.RevealClock

/**
 * The state a vault screen keeps between frames, in one place for every host.
 *
 * Shared selection and reveal state for hosts of the Compose vault screen.
 *
 * This class holds no toolkit, no clipboard and no persistence: those arrive as callbacks. It owns
 * only the decisions — the filter transitions ([VaultFilter]'s own helpers), when a revealed row is
 * withdrawn again ([RevealClock]) and the ordering of "clear what is on screen, then let the host
 * lock" — and exposes them to a screen as [actions]. Which rows are revealed is vault data the
 * projection reads; this class keeps no second list of them.
 *
 * [onChange] is the host's chance to re-render: every mutation calls it once, so a host that is not
 * observing this object still learns that a frame is stale.
 */
class VaultPresenter(
    private val projection: VaultProjection,
    initialFilter: VaultFilter,
    val strings: VaultStrings = VaultStrings.English,
    appearance: VaultAppearance = VaultAppearance(),
    /** Advances an HOTP counter and persists it. Null hides the action. */
    private val advanceCounter: ((VaultCardState) -> Unit)? = null,
    /** Opens PIN input; the host validates and persists the eventual submission. */
    private val enterPin: ((VaultCardState) -> Unit)? = null,
    /** Requests confirmation; persistence and live-id checks remain host responsibilities. */
    private val deleteEntry: ((VaultCardState) -> Unit)? = null,
    /** Locks the vault, after the revealed rows have already been forgotten. */
    private val lockVault: (() -> Unit)? = null,
    private val onChange: (() -> Unit)? = null,
    private val addEntry: (() -> Unit)? = null,
    private val editEntry: ((VaultCardState) -> Unit)? = null,
    private val editCounter: ((VaultCardState) -> Unit)? = null,
    /**
     * Persists whether these rows are revealed (`details_visible`) and answers whether that was
     * written. The host leaves a row concealed when the write fails.
     */
    private val setRevealed: (Set<Long>, Boolean) -> Boolean = { _, _ -> false },
    /** The row an open editor or dialog belongs to, which the reveal timeout must not hide. */
    private val openEntry: () -> Long? = { null }
) {

    /** The selection currently shown. Change it through the [actions], never by assigning here. */
    var filter: VaultFilter = initialFilter
        private set

    var appearance: VaultAppearance = appearance
        private set

    /**
     * The gestures a card binds before the host applies its stored selection: the product defaults,
     * where a single tap does nothing. They were `REVEAL`/`NOTHING` here — the desktop's own opinion —
     * so a host that forgot to seed the selection revealed codes on a tap the phone ignores.
     */
    var tapSingle: PortableTapMode = PortableCardDisplayDefaults.tapSingle
        private set

    var tapDouble: PortableTapMode = PortableCardDisplayDefaults.tapDouble
        private set

    var tapToRevealTimeoutSeconds: Int = 0
        private set

    fun setHideIssuer(hideIssuer: Boolean) {
        if (locked) return
        appearance = appearance.copy(showIssuer = !hideIssuer)
        onChange?.invoke()
    }

    /**
     * The one writer for a complete stored selection.
     *
     * Both hosts seed a session with it, the card display dialog saves through it, and a preference
     * import re-reads through it. It owns the whole outcome — the rendered appearance, the tap
     * gestures the action row binds, and the reveal timeout's clock — so no host can apply half of a
     * selection and leave the other half at a default of its own.
     */
    fun setDisplaySelection(selection: PortableCardDisplaySelection) {
        if (locked) return
        appearance = VaultAppearance.from(selection)
        tapSingle = selection.tapSingle
        tapDouble = selection.tapDouble
        tapToRevealTimeoutSeconds = PortableTapMode.normalizeRevealTimeoutSeconds(selection.tapToRevealTimeoutSeconds)
        onChange?.invoke()
    }

    private val clock = RevealClock()
    private var lastClockMillis: Long? = null
    private var locked = false

    init {
        projection.applyFilter(initialFilter)
    }

    /**
     * One frame at [nowMillis]: rows whose reveal time is up are concealed first.
     *
     * The presenter is the single filter owner. A vault mutation invalidates the projection, which
     * then re-applies this presenter's last selection once, so a frame never shows rows from a
     * filter nobody selected and a quiet frame costs no re-filter. */
    fun frame(nowMillis: Long): VaultUiState {
        if (locked) return VaultUiState()
        lastClockMillis = nowMillis
        val expired = clock.expired(projection.revealedIds(), tapToRevealTimeoutSeconds, nowMillis, openEntry())
        if (expired.isNotEmpty()) setRevealed(expired.toSet(), false)
        return projection.snapshot(filter, nowMillis, appearance, strings)
    }

    /** Applies [next] to the shared projection and remembers it as the current selection. */
    fun applyFilter(next: VaultFilter) {
        if (locked) return
        filter = next
        projection.applyFilter(next)
        onChange?.invoke()
    }

    /** Reveals or hides one row through the host, which persists the choice. */
    fun toggleReveal(id: Long) {
        if (locked) return
        val show = !isRevealed(id)
        if (setRevealed(setOf(id), show) && show) lastClockMillis?.let { clock.opened(id, it) }
        onChange?.invoke()
    }

    /** Whether [id]'s protected content may be shown, copied or edited. */
    fun isRevealed(id: Long): Boolean = !locked && projection.isRevealed(id)

    /** A card command that needs the row revealed now, not in the frame it was drawn from. */
    private fun whenRevealed(action: ((VaultCardState) -> Unit)?): ((VaultCardState) -> Unit)? =
        action?.let { run -> { card -> if (isRevealed(card.id)) run(card) } }

    /**
     * Terminal for this presenter: clear display state before handing lock to the host. Old
     * callbacks become inert and frames become empty even if the host's cleanup throws. A new
     * unlocked session must create a new presenter. Call on the host's UI thread.
     */
    fun lock() {
        if (locked) return
        locked = true
        clock.clear()
        filter = VaultFilter()
        try {
            lockVault?.invoke()
        } finally {
            onChange?.invoke()
        }
    }

    /** The screen's callbacks, wired to this presenter and to the host's optional hooks. */
    fun actions(copyEntry: ((VaultCardState) -> Unit)? = null,
                copyAccount: ((VaultCardState) -> Unit)? = null,
                copyPassword: ((VaultCardState) -> Unit)? = null,
                moveEntry: ((VaultCardState, Int) -> Unit)? = null,
                configureAutoLock: (() -> Unit)? = null,
                exportEncrypted: (() -> Unit)? = null,
                restoreEncrypted: (() -> Unit)? = null,
                importUri: (() -> Unit)? = null,
                scanQr: (() -> Unit)? = null,
                importQrImage: (() -> Unit)? = null,
                addOtpTool: ((String) -> Unit)? = null,
                quickUnlock: (() -> Unit)? = null,
                copyToBackground: ((VaultCardState) -> Unit)? = copyEntry,
                sendKeystrokes: ((VaultCardState) -> Unit)? = copyEntry,
                importPasswords: (() -> Unit)? = null,
                importEmail: (() -> Unit)? = null,
                importThunderbird: (() -> Unit)? = null,
                viewEmailDetails: ((VaultCardState) -> Unit)? = null,
                configureLayout: (() -> Unit)? = null,
                configureSearchFields: (() -> Unit)? = null,
                configureAppearance: (() -> Unit)? = null,
                configureLanguage: (() -> Unit)? = null,
                importSshBoss: (() -> Unit)? = null,
                exportSshBoss: (() -> Unit)? = null,
                enrollHardwareUnlock: (() -> Unit)? = null,
                removeHardwareUnlock: (() -> Unit)? = null,
                hardwareCopy: (() -> Unit)? = null,
                hardwareOath: (() -> Unit)? = null,
                storageLocation: (() -> Unit)? = null,
                changePassword: (() -> Unit)? = null,
                exportArchives: (() -> Unit)? = null,
                exportPasswords: (() -> Unit)? = null,
                exportEmail: (() -> Unit)? = null,
                exportThunderbird: (() -> Unit)? = null,
                exportPreferences: (() -> Unit)? = null,
                importPreferences: (() -> Unit)? = null,
                toggleHideIssuer: (() -> Unit)? = null,
                toggleBackupTimestamp: (() -> Unit)? = null,
                openAbout: (() -> Unit)? = null,
                openSettings: (() -> Unit)? = null,
                openBackups: (() -> Unit)? = null,
                automaticBackup: (() -> Unit)? = null): VaultActions = VaultActions(
        onAutomaticBackup = automaticBackup,
        onImportPreferences = importPreferences,
        onToggleHideIssuer = toggleHideIssuer,
        onToggleBackupTimestamp = toggleBackupTimestamp,
        onOpenAbout = openAbout,
        onOpenSettings = openSettings,
        onOpenBackups = openBackups,
        onEnrollHardwareUnlock = enrollHardwareUnlock,
        onRemoveHardwareUnlock = removeHardwareUnlock,
        onHardwareCopy = hardwareCopy,
        onHardwareOath = hardwareOath,
        onStorageLocation = storageLocation,
        onChangePassword = changePassword,
        onExportArchives = exportArchives,
        onExportPasswords = exportPasswords,
        onExportEmail = exportEmail,
        onExportThunderbird = exportThunderbird,
        onExportPreferences = exportPreferences,
        onExportSshBoss = exportSshBoss,
        onImportSshBoss = importSshBoss,
        onConfigureLayout = configureLayout,
        onConfigureSearchFields = configureSearchFields,
        onConfigureAppearance = configureAppearance,
        onConfigureLanguage = configureLanguage,
        onViewEmailDetails = whenRevealed(viewEmailDetails?.let { view -> { card -> if (card.kind == VaultEntryKind.EMAILS) view(card) } }),
        onImportEmail = importEmail,
        onImportThunderbird = importThunderbird,
        onImportPasswords = importPasswords,
        onImportUri = importUri,
        onScanQr = scanQr,
        onImportQrImage = importQrImage,
        onAddOtpTool = addOtpTool,
        onQuickUnlock = quickUnlock,
        onRestoreEncrypted = restoreEncrypted,
        onExportEncrypted = exportEncrypted,
        onConfigureAutoLock = configureAutoLock,
        onMoveUp = moveEntry?.let { move -> { card -> move(card, -1) } },
        onMoveDown = moveEntry?.let { move -> { card -> move(card, 1) } },
        onAddEntry = addEntry,
        onEditEntry = whenRevealed(editEntry),
        onEditCounter = whenRevealed(editCounter?.let { edit -> { card -> if (card.counter != null) edit(card) } }),
        onCopyToken = whenRevealed(copyEntry) ?: {},
        onCopyAccount = whenRevealed(copyAccount),
        onCopyPassword = whenRevealed(copyPassword),
        onToggleReveal = { card -> toggleReveal(card.id) },
        onCardTap = if (tapSingle == PortableTapMode.REVEAL && tapDouble == PortableTapMode.NOTHING) null else { card ->
            dispatchTap(tapSingle, card, copyEntry, copyToBackground, sendKeystrokes)
        },
        onCardDoubleTap = if (tapDouble == PortableTapMode.NOTHING) null else { card ->
            dispatchTap(tapDouble, card, copyEntry, copyToBackground, sendKeystrokes)
        },
        onNextCounter = whenRevealed(advanceCounter),
        onEnterPin = whenRevealed(enterPin),
        onDelete = whenRevealed(deleteEntry),
        onQueryChange = { query -> applyFilter(filter.withQuery(query)) },
        onSelectCategory = { category -> applyFilter(filter.withCategory(category)) },
        onClearFilters = {
            if (!locked) {
                val next = filter.clearedFilters()
                applyFilter(next)
            }
        },
        onLock = { lock() }
    ).guarded { !locked }

    private fun dispatchTap(
        mode: PortableTapMode,
        card: VaultCardState,
        copyEntry: ((VaultCardState) -> Unit)?,
        copyToBackground: ((VaultCardState) -> Unit)?,
        sendKeystrokes: ((VaultCardState) -> Unit)?
    ) {
        if (locked) return
        when (mode) {
            PortableTapMode.NOTHING -> Unit
            PortableTapMode.REVEAL -> toggleReveal(card.id)
            PortableTapMode.COPY -> whenRevealed(copyEntry)?.invoke(card)
            PortableTapMode.COPY_BACKGROUND -> whenRevealed(copyToBackground)?.invoke(card)
            PortableTapMode.SEND_KEYSTROKES -> whenRevealed(sendKeystrokes)?.invoke(card)
        }
    }

    // The selection is display state; keep filters and ids out of diagnostics, but they are not
    // secrets, so the shape is enough.
    override fun toString(): String =
        "VaultPresenter(category=${filter.category}, revealed=${projection.revealedIds().size}, " +
            "filtered=${filter.hasQuery})"
}
