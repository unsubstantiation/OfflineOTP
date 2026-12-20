package com.fairuniversal.offlineotp.ui.vault

import com.fairuniversal.offlineotp.ui.portable.EntryEditorRouting
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import com.fairuniversal.offlineotp.ui.host.NoticePage
import com.fairuniversal.offlineotp.Utilities.EmailEditInput

/**
 * The unlocked vault, one view for every JVM host.
 *
 * This file used to be two: `VaultScreen.kt` drew the compose screen and an Android-only
 * `ComposeView` subclass mounted it and owned the entry editors. Both now live here. The screen is [VaultView]; the editor stack is [VaultViewHost], a plain state
 * holder a host creates outside the composition, mounts with [VaultViewHost.Content], and drives
 * through the same `show*`/`owns*`/`clear*` calls the Activity used to make on the View.
 *
 * The host still owns the window: Android attaches a plain `ComposeView`, the desktop window
 * composes [VaultView] directly, and iOS keeps its portable controller. Nothing here holds a
 * session, key, storage handle or settings object; every interaction leaves through [VaultActions]
 * and the host re-checks its authority when it arrives.
 */

/** One screen assembly for JVM and portable hosts. Adapters supply translated values and stable
 * identities; only the shared renderer chooses widgets and slot layout.
 */
@Composable
fun VaultView(
    state: VaultUiState,
    strings: VaultStrings,
    actions: VaultActions,
    modifier: Modifier = Modifier,
    appearance: VaultAppearance = VaultAppearance(),
    artwork: VaultArtwork? = null,
    toast: String = "",
    onDismissToast: (() -> Unit)? = null
) {
    val tools = VaultTool.available(actions)
    val addLabel = strings.addEntryTitle(state.filter.category)
    SharedVaultScreenContent(
        cards = state.cards, key = { it.id }, filterKey = state.filter,
        canMove = { card, direction -> if (direction < 0) card.canMoveUp && actions.onMoveUp != null else card.canMoveDown && actions.onMoveDown != null },
        onMove = { card, direction -> if (direction < 0) actions.onMoveUp?.invoke(card) else actions.onMoveDown?.invoke(card) },
        cardContent = { vaultCardContent(it, strings, appearance, actions) },
        onCardCommand = { card, command -> dispatchVaultCardCommand(card, command, actions) },
        title = strings.appTitle, countLabel = countLabel(state, strings),
        lock = VaultScreenAction(strings.lockAction, invoke = actions.onLock),
        showControls = appearance.showControls, hasEntries = state.totalEntries > 0,
        globalProgress = state.globalProgress, globalExpiring = state.globalExpiring,
        hideGlobalTimeout = appearance.hideGlobalTimeout,
        toolGroups = vaultToolGroups(actions, strings),
        add = actions.onAddEntry?.let { VaultScreenAction(strings.addEntry, invoke = it) },
        toolsLabel = strings.tools, closeToolsLabel = strings.closeTools,
        onTool = { key -> tools.firstOrNull { it.name == key }?.invoke(actions) },
        query = state.filter.query, searchHint = strings.searchHint,
        focusSearchOnStart = appearance.focusSearchOnStart, onQuery = actions.onQueryChange,
        tabs = state.categories.map { strings.categoryCount(it.category, it.count) to it.selected },
        onTab = { index -> state.categories.getOrNull(index)?.let { actions.onSelectCategory(it.category) } },
        // The rows carry the arrows on the JVM clients too: one shared control, supplied here.
        reorder = SharedReorderStrings(strings.moveUp, strings.moveDown),
        clearFilters = if (state.filter.hasQuery)
            VaultScreenAction(strings.clearFilters, strings.clearFiltersDescription, actions.onClearFilters) else null,
        emptyTitle = state.emptyTitle, emptyMessage = state.emptyDescription,
        emptyAction = if (!state.filter.hasQuery)
            actions.onAddEntry?.let { VaultScreenAction(addLabel, invoke = it) } else null,
        modifier = modifier, toast = toast, onDismissToast = onDismissToast, artwork = artwork,
        codeStrings = vaultCodeAreaStrings(strings)
    )
}

/** `12 entries` / `3 of 12` in the app bar — the rule is `VaultStrings.countLabel`, not a local one. */
private fun countLabel(state: VaultUiState, strings: VaultStrings): String =
    strings.countLabel(state.cards.size, state.totalEntries)

/**
 * The vault screen plus the shared entry editors, as one owned session.
 *
 * Android drives dialogs from Activities, so it creates this outside the composition and mounts
 * [Content]; the desktop keeps its dialog ownership in the window and composes [VaultView]
 * directly. The frame and callbacks are guarded exactly as before: a late frame or a callback from
 * an older frame cannot reach a screen this host has already ended.
 */
class VaultViewHost(
    private val strings: VaultStrings,
    actions: VaultActions,
    private val appearance: VaultAppearance = VaultAppearance(),
    artworkLoader: ((String) -> ImageBitmap?)? = null,
    /** Wording for the shared email editor this host opens; a host with translations passes its own. */
    private val emailStrings: EmailDialogStrings = EmailDialogStrings(),
    /** Wording for the shared SSHBoss export prompt; the same rule as [emailStrings]. */
    private val sshBossStrings: SshBossExportStrings = SshBossExportStrings(),
    /** Wording for the shared SSHBoss import prompt; the same rule as [emailStrings]. */
    private val sshBossImportStrings: SshBossImportStrings = SshBossImportStrings(),
    /** Wording for the shared email-account form; the same rule as [emailStrings]. */
    private val emailAccountStrings: SharedEmailAccountStrings = SharedEmailAccountStrings(),
    /** Wording for the shared artwork picker every entry form embeds; the same rule again. */
    private val pickerStrings: SharedThumbnailPickerStrings = SharedThumbnailPickerStrings()
) : NoticePage {

    private val artwork: VaultArtwork? = artworkLoader?.let { loader -> VaultArtwork { name -> loader(name) } }

    private var notice by mutableStateOf("")
    private var noticeRevision by mutableStateOf(0L)

    override fun showNotice(message: String): Long {
        if (!ended) { noticeRevision++; notice = message }
        return noticeRevision
    }

    override fun dismissNotice(revision: Long) {
        if (!ended && noticeRevision == revision) notice = ""
    }

    /** Optional host callback opening the shared OTP URI import dialog from the creation form. */
    var onOpenUriImport: (() -> Unit)? = null

    // A Compose snapshot state owned by the host: platform code writes frames, the composition
    // reads them. The initial frame is empty, so nothing is disclosed before the host renders once.
    private val host = VaultFrameHost(actions)
    private var frame by mutableStateOf(host.frame)
    private var renderedActions by mutableStateOf(host.actions)

    private class EmailCreation(
        val key: Any,
        val onSwitchToManual: (() -> Unit)?,
        val onSwitchToPassword: (() -> Unit)?,
        val submit: (EmailEntryInput) -> String?
    )
    private var emailCreation by mutableStateOf<EmailCreation?>(null)
    fun showEmailCreation(
        key: Any,
        onSwitchToManual: (() -> Unit)? = null,
        onSwitchToPassword: (() -> Unit)? = null,
        submit: (EmailEntryInput) -> String?
    ) {
        if (ended) return
        clearEntryEditor()
        emailCreation = EmailCreation(key, onSwitchToManual, onSwitchToPassword, submit)
    }
    fun ownsEmailCreation(key: Any) = !ended && emailCreation?.key === key

    private class PasswordCreation(
        val key: Any,
        val onSwitchToManual: (() -> Unit)?,
        val onSwitchToEmail: (() -> Unit)?,
        val submit: (PasswordEntryInput) -> String?
    )
    private var passwordCreation by mutableStateOf<PasswordCreation?>(null)
    fun showPasswordCreation(
        key: Any,
        onSwitchToManual: (() -> Unit)? = null,
        onSwitchToEmail: (() -> Unit)? = null,
        submit: (PasswordEntryInput) -> String?
    ) {
        if (ended) return
        clearEntryEditor()
        passwordCreation = PasswordCreation(key, onSwitchToManual, onSwitchToEmail, submit)
    }
    fun ownsPasswordCreation(key: Any) = !ended && passwordCreation?.key === key

    private class EmailEditor(
        val initial: EmailEditInput,

        val onViewDetails: (() -> Unit)?,
        val onDelete: (() -> Unit)?,
        val submit: (EmailEditInput) -> String?
    )
    private var emailEditor by mutableStateOf<EmailEditor?>(null)
    fun showEmailEditor(
        initial: EmailEditInput,

        onViewDetails: (() -> Unit)? = null,
        onDelete: (() -> Unit)? = null,
        submit: (EmailEditInput) -> String?
    ) {
        if (ended) return
        clearEntryEditor()
        emailEditor = EmailEditor(initial, onViewDetails, onDelete, submit)
    }
    fun ownsEmailEditor(initial: EmailEditInput) = !ended && emailEditor?.initial === initial

    private class PasswordEditor(
        val initial: PasswordEntryInput,

        val onViewDetails: (() -> Unit)?,
        val onExportArchive: (() -> Unit)?,
        val onDelete: (() -> Unit)?,
        val submit: (PasswordEntryInput) -> String?
    )
    private var passwordEditor by mutableStateOf<PasswordEditor?>(null)
    fun showPasswordEditor(
        initial: PasswordEntryInput,

        onViewDetails: (() -> Unit)? = null,
        onExportArchive: (() -> Unit)? = null,
        onDelete: (() -> Unit)? = null,
        submit: (PasswordEntryInput) -> String?
    ) {
        if (ended) return
        clearEntryEditor()
        passwordEditor = PasswordEditor(initial, onViewDetails, onExportArchive, onDelete, submit)
    }
    fun ownsPasswordEditor(initial: PasswordEntryInput) = !ended && passwordEditor?.initial === initial

    private class SshBossExport(val key: Any, val choices: List<String>,
        val submit: (Set<Int>, Boolean, String, String) -> String?)
    private var sshBossExport by mutableStateOf<SshBossExport?>(null)

    fun showSshBossExport(key: Any, choices: List<String>, submit: (Set<Int>, Boolean, String, String) -> String?) {
        if (ended) return
        clearEntryEditor()
        sshBossExport = SshBossExport(key, choices.toList(), submit)
    }
    fun ownsSshBossExport(key: Any) = !ended && sshBossExport?.key === key

    private class SshBossRead(val key: Any, val secretLabel: String,
        val submit: (String) -> String?, val dispose: () -> Unit)
    private var sshBossRead by mutableStateOf<SshBossRead?>(null)

    /** The read/decrypt stage uses the desktop form; file IO and decoding remain host-owned. */
    fun showSshBossRead(key: Any, secretLabel: String, dispose: () -> Unit, submit: (String) -> String?) {
        if (ended) { dispose(); return }
        clearEntryEditor()
        sshBossRead = SshBossRead(key, secretLabel, submit, dispose)
    }
    fun ownsSshBossRead(key: Any) = !ended && sshBossRead?.key === key

    private class SshBossImport(val key: Any, val choices: List<String>,
        val submit: (Set<Int>) -> String?, val dispose: () -> Unit)
    private var sshBossImport by mutableStateOf<SshBossImport?>(null)

    /** Takes ownership of the staged import until confirmation, replacement, cancellation or lock. */
    fun showSshBossImport(key: Any, choices: List<String>, dispose: () -> Unit, submit: (Set<Int>) -> String?) {
        if (ended) { dispose(); return }
        clearEntryEditor()
        sshBossImport = SshBossImport(key, choices.toList(), submit, dispose)
    }
    fun ownsSshBossImport(key: Any) = !ended && sshBossImport?.key === key
    fun clearSshBossImport() {
        val reading = sshBossRead
        sshBossRead = null
        reading?.dispose?.invoke()
        val previous = sshBossImport
        sshBossImport = null // Revoke callbacks before releasing secret material.
        previous?.dispose?.invoke()
    }

    private var ended = false
    private class Editor(
        val initial: ManualEntryInput,
        val editing: Boolean,
        val onShowQrCode: (() -> Unit)?,
        val onShareKeystrokes: (() -> Unit)?,

        val onViewDetails: (() -> Unit)?,
        val onDelete: (() -> Unit)?,
        var onPasswordSubmit: ((PasswordEntryInput) -> String?)?,
        var onEmailSubmit: ((EmailEntryInput) -> String?)?,
        val submit: (ManualEntryInput) -> String?
    )
    private var editor by mutableStateOf<Editor?>(null)
    private var editError by mutableStateOf<String?>(null)

    /** Uses the same form and draft validation as desktop; the host owns save authority. */
    fun showEntryEditor(
        initial: ManualEntryInput,
        editing: Boolean = true,
        onShowQrCode: (() -> Unit)? = null,
        onShareKeystrokes: (() -> Unit)? = null,

        onViewDetails: (() -> Unit)? = null,
        onDelete: (() -> Unit)? = null,
        onPasswordSubmit: ((PasswordEntryInput) -> String?)? = null,
        onEmailSubmit: ((EmailEntryInput) -> String?)? = null,
        submit: (ManualEntryInput) -> String?
    ) {
        if (ended) return
        clearEntryEditor()
        editor = Editor(initial, editing, onShowQrCode, onShareKeystrokes, onViewDetails, onDelete, onPasswordSubmit, onEmailSubmit, submit)
    }

    /** Attaches password and email creation switchers to the currently owned [initial] creation form. */
    fun setSharedCreationHandlers(
        initial: ManualEntryInput,
        onPasswordSubmit: ((PasswordEntryInput) -> String?)? = null,
        onEmailSubmit: ((EmailEntryInput) -> String?)? = null
    ) {
        val current = editor ?: return
        if (!ended && !current.editing && current.initial === initial) {
            current.onPasswordSubmit = onPasswordSubmit
            current.onEmailSubmit = onEmailSubmit
        }
    }

    fun ownsEntryEditor(initial: ManualEntryInput): Boolean = !ended && editor?.initial === initial

    fun clearEntryEditor() {
        clearSshBossImport()
        editor = null
        emailEditor = null
        emailCreation = null
        passwordCreation = null
        passwordEditor = null
        sshBossExport = null
        editError = null
    }

    @Composable
    fun Content() {
        val revision = noticeRevision
        OfflineOtpWorkspace(overlays = { EntryEditors() }) {
            VaultView(
                state = frame,
                strings = strings,
                actions = renderedActions,
                appearance = appearance,
                artwork = artwork,
                toast = notice,
                onDismissToast = { dismissNotice(revision) }
            )
        }
    }

    @Composable
    private fun EntryEditors() {
        val reading = sshBossRead
        if (reading != null) {
            ImportSurfaceContent(ImportSurface.SshBoss(reading.key, busy = false, count = null, failed = editError != null,
                keySelected = false, onChooseKey = {}, onClearKey = {}, onConfirm = {}, choices = emptyList(),
                secretLabel = reading.secretLabel, allowKeyFileSelection = false,
                strings = sshBossImportStrings,
                onRead = { secret ->
                    if (ownsSshBossRead(reading.key)) {
                        val failure = reading.submit(secret)
                        if (sshBossRead === reading) {
                            if (failure == null) clearEntryEditor() else editError = failure
                        }
                    }
                }, onDismiss = { if (sshBossRead === reading) clearEntryEditor() }))
        }
        val importing = sshBossImport
        if (importing != null) {
            ImportSurfaceContent(ImportSurface.SshBoss(importing.key, busy = false, count = importing.choices.size, failed = editError != null,
                keySelected = false, onChooseKey = {}, onClearKey = {}, onRead = {}, choices = importing.choices,
                onConfirm = { selected ->
                    if (ownsSshBossImport(importing.key)) {
                        val failure = importing.submit(selected)
                        if (sshBossImport === importing) {
                            if (failure == null) clearEntryEditor() else editError = failure
                        }
                    }
                }, onDismiss = { if (sshBossImport === importing) clearEntryEditor() },
                strings = sshBossImportStrings))
        }
        val export = sshBossExport
        if (export != null) {
            TransferSurfaceContent(TransferSurface.SshBoss(export.key, export.choices, busy = false, error = editError, strings = sshBossStrings,
                onSubmit = { selected, plainText, password, confirmation ->
                    if (ownsSshBossExport(export.key)) {
                        val failure = export.submit(selected, plainText, password, confirmation)
                        if (sshBossExport === export) {
                            if (failure == null) clearEntryEditor() else editError = failure
                        }
                    }
                }, onDismiss = { if (sshBossExport === export) clearEntryEditor() }))
        }
        val creatingEmail = emailCreation
        if (creatingEmail != null) {
            EmailEntryDialog(
                inputKey = creatingEmail.key,
                error = editError,
                artwork = artwork,
                onSwitchToManual = creatingEmail.onSwitchToManual?.let { switchToManual ->
                    {
                        if (ownsEmailCreation(creatingEmail.key)) {
                            editError = null
                            switchToManual()
                        }
                    }
                },
                onSwitchToPassword = creatingEmail.onSwitchToPassword?.let { switchToPassword ->
                    {
                        if (ownsEmailCreation(creatingEmail.key)) {
                            editError = null
                            switchToPassword()
                        }
                    }
                },
                onSwitchToUriImport = onOpenUriImport?.let { open ->
                    {
                        if (ownsEmailCreation(creatingEmail.key)) {
                            clearEntryEditor()
                            open()
                        }
                    }
                },
                onSubmit = { input ->
                    if (ownsEmailCreation(creatingEmail.key)) {
                        val failure = creatingEmail.submit(input)
                        if (emailCreation === creatingEmail) {
                            if (failure == null) clearEntryEditor() else editError = failure
                        }
                    }
                },
                onDismiss = { if (emailCreation === creatingEmail) clearEntryEditor() },
                strings = emailAccountStrings,
                pickerStrings = pickerStrings
            )
        }
        val creatingPassword = passwordCreation
        if (creatingPassword != null) {
            PasswordEntryDialog(
                inputKey = creatingPassword.key,
                initial = PasswordEntryInput(),
                failed = editError != null,
                editing = false,
                errorText = editError,
                artwork = artwork,
                onSwitchToManual = creatingPassword.onSwitchToManual?.let { switchToManual ->
                    {
                        if (ownsPasswordCreation(creatingPassword.key)) {
                            editError = null
                            switchToManual()
                        }
                    }
                },
                onSwitchToEmail = creatingPassword.onSwitchToEmail?.let { switchToEmail ->
                    {
                        if (ownsPasswordCreation(creatingPassword.key)) {
                            editError = null
                            switchToEmail()
                        }
                    }
                },
                onSwitchToUriImport = onOpenUriImport?.let { open ->
                    {
                        if (ownsPasswordCreation(creatingPassword.key)) {
                            clearEntryEditor()
                            open()
                        }
                    }
                },
                onSubmit = { input ->
                    if (ownsPasswordCreation(creatingPassword.key)) {
                        val failure = creatingPassword.submit(input)
                        if (passwordCreation === creatingPassword) {
                            if (failure == null) clearEntryEditor() else editError = failure
                        }
                    }
                },
                onDismiss = { if (passwordCreation === creatingPassword) clearEntryEditor() },
                pickerStrings = pickerStrings
            )
        }
        val email = emailEditor
        val password = passwordEditor
        val request = editor
        if (email != null || password != null || request?.editing == true) {
            EntryEditPresentationContent(EntryEditPresentation(
                kind = EntryEditorRouting.edit(email != null, password != null),
                account = { email?.let { current ->
                    emailEditPresentation(current, current.initial, editError,
                        pickerStrings = pickerStrings, artwork = artwork, strings = emailStrings,
                        onViewDetails = current.onViewDetails, onDelete = current.onDelete,
                        onDismiss = { if (emailEditor === current) clearEntryEditor() },
                        onSubmit = { input -> submitEditor({ emailEditor === current }) { current.submit(input) } })
                } },
                password = { password?.let { current ->
                    passwordEntryPresentation(current, current.initial, editError != null,
                        errorText = editError, artwork = artwork, pickerStrings = pickerStrings,
                        onViewDetails = current.onViewDetails, onExportArchive = current.onExportArchive,
                        onDelete = current.onDelete,
                        onDismiss = { if (passwordEditor === current) clearEntryEditor() },
                        onSubmit = { input -> submitEditor({ passwordEditor === current }) { current.submit(input) } })
                } },
                manual = { request?.let { current ->
                    manualEditPresentation(current, current.initial, editError,
                        artwork = artwork, pickerStrings = pickerStrings,
                        onShowQrCode = current.onShowQrCode, onShareKeystrokes = current.onShareKeystrokes,
                        onViewDetails = current.onViewDetails, onDelete = current.onDelete,
                        onDismiss = { if (editor === current) clearEntryEditor() },
                        onSubmit = { input -> submitEditor({ editor === current }) { current.submit(input) } })
                } }
            ))
        } else if (request != null) {
            ManualEntryDialog(inputKey = request, initial = request.initial, editing = request.editing,
                artwork = artwork, error = editError, onDismiss = { if (editor === request) clearEntryEditor() },
                pickerStrings = pickerStrings,
                onModeChanged = { editError = null },
                onShowQrCode = request.onShowQrCode,
                onShareKeystrokes = request.onShareKeystrokes,

                onViewDetails = request.onViewDetails,
                onDelete = request.onDelete,
                onSwitchToUriImport = onOpenUriImport?.let { open ->
                    {
                        if (!ended && editor === request) {
                            clearEntryEditor()
                            open()
                        }
                    }
                },
                onPasswordSubmit = request.onPasswordSubmit?.let { submitPassword ->
                    { input ->
                        if (!ended && editor === request) {
                            val failure = submitPassword(input)
                            if (editor === request) {
                                if (failure == null) clearEntryEditor() else editError = failure
                            }
                        }
                    }
                },
                onEmailSubmit = request.onEmailSubmit?.let { submitEmail ->
                    { input ->
                        if (!ended && editor === request) {
                            val failure = submitEmail(input)
                            if (editor === request) {
                                if (failure == null) clearEntryEditor() else editError = failure
                            }
                        }
                    }
                },
                onSubmit = { input ->
                    if (!ended && editor === request) {
                        val failure = request.submit(input)
                        if (editor === request) {
                            if (failure == null) clearEntryEditor() else editError = failure
                        }
                    }
                })
        }
    }

    /** Submitting may synchronously replace the editor or end this session. */
    private fun submitEditor(current: () -> Boolean, submit: () -> String?) {
        if (ended || !current()) return
        val failure = submit()
        if (!ended && current()) {
            if (failure == null) clearEntryEditor() else editError = failure
        }
    }

    /** Publishes the next frame. Called from the UI thread, like any view mutation. */
    fun render(next: VaultUiState) {
        if (host.render(next)) frame = host.frame
    }

    /** Publish callbacks bound to this exact frame, not to a mutable latest-frame pointer. */
    fun render(next: VaultUiState, actions: VaultActions) {
        if (host.render(next)) {
            renderedActions = host.guard(actions)
            frame = host.frame
        }
    }

    /** End this host's session. Late frames/callbacks are ignored; create a new host on unlock. */
    fun clear() {
        ended = true
        notice = ""
        noticeRevision++
        clearEntryEditor()
        host.close()
        renderedActions = VaultActions()
        frame = host.frame
    }
}
