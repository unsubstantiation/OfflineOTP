@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package com.fairuniversal.offlineotp.ui.vault

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.window.ComposeUIViewController
import com.fairuniversal.offlineotp.ui.portable.*
import com.fairuniversal.offlineotp.ui.theme.ForestTheme
import platform.UIKit.UIViewController

/**
 * The surfaces that are pages rather than dialogs.
 *
 * Settings and backups are a whole screen on Android and the desktop, and they are the same screen
 * here now: the shared page composable, with the shared Back row, rather than a sheet that redrew
 * their sections. A dialog opened from one of these pages stays over the page.
 */
private val PAGE_SURFACE_KEYS = setOf(VaultSurfaceKeys.SETTINGS, VaultSurfaceKeys.BACKUPS)

/** Which shared surface a refusal came from, so its message lands on that surface. */
private enum class SurfaceSlot { PAGE, DIALOG }

/**
 * The iOS host still renders the shared dialogs in English. One value is enough, and it keeps the email toggle
 * row comparison and the dialog's own button wording reading from the same source instead of one Kotlin
 * literal in the host each.
 */
private val emailDetailsStrings = SharedEmailDetailsStrings()

/**
 * The entry form's wording, for the one part of it this host renders itself: the QR overlay the edit form
 * opens. The form's own fields are `SharedManualEntryDialog`'s, and the surface behind it — including
 * whether it is the edit form — is built by the contract, so nothing here reads the surface's title.
 */
private val manualEntryStrings = SharedManualEntryStrings()

private val autoLockStrings = AutoLockStrings()
private val storageLocationStrings = StorageLocationStrings()

/** Native vault actions. Every value here is re-checked by the host against its live session. */
interface PortableVaultActions {
    fun selectTab(position: Int)
    fun search(text: String)
    fun toggleTag(tag: String)
    fun clearTags()
    fun toggleTagRule()
    fun tool(action: String)
    fun card(index: Int, action: String)
}

/**
 * Native dialog actions. [action] returns null on success, or a safe user-facing message when the
 * host refused the request; the shared form keeps the draft and shows that message.
 */
interface PortableSurfaceActions {
    fun change(key: String, value: String)
    fun action(key: String): String?
}

/**
 * The main-thread bridge for the whole unlocked iOS UI, including its dialogs. One Compose
 * composition owns the screen; native UIKit adapters own only file/camera pickers and Keychain I/O.
 */
class PortableVaultPresentation {
    private var active by mutableStateOf(true)
    private val delivery = VaultFrameDelivery()
    private var frameTicket by mutableStateOf(0L)
    private var vault by mutableStateOf(PortableVaultState.EMPTY)
    private var cardLayout by mutableStateOf(PortableCardLayout.DEFAULT)
    private var artwork by mutableStateOf<VaultArtwork?>(null)
    /**
     * The page on this build, and the dialog over it.
     *
     * Settings and backups are pages, not sheets: Android and the desktop draw
     * `SharedVaultToolsScreen` inside their own frame and iOS draws the same composable here, so the
     * three builds show one page rather than two pages and a dialog that copied their rows. Keeping
     * the page in its own slot is what lets a dialog opened from it — About, auto-lock, the hardware
     * pages — close back onto the page instead of onto the vault, which is what the other two builds
     * do and what a sheet could not express.
     */
    private var page by mutableStateOf<PortableSurfaceState?>(null)
    private var pageEpoch by mutableStateOf(0)
    private var dialog by mutableStateOf<PortableSurfaceState?>(null)
    private var dialogEpoch by mutableStateOf(0)

    /** Registers a read-only bundle XML loader for shared `thumb_*.xml` vector artwork. */
    fun registerArtworkXmlLoader(loader: (String) -> String?) {
        artwork = BundledVectorVaultArtwork(loader)
    }

    /** Replaces the frame without replacing the composition. */
    fun updateVault(state: PortableVaultState) {
        if (!active) return
        frameTicket = delivery.publish()
        vault = state
    }

    /** Updates the Compose vault card density/layout (`DEFAULT`, `COMPACT`, or `FULL`). */
    fun updateCardLayout(layout: String) {
        if (!active) return
        cardLayout = PortableCardLayout.values().firstOrNull { it.name == layout } ?: PortableCardLayout.DEFAULT
    }

    /**
     * Opens or replaces the visible page or dialog. A null state closes the one on top.
     *
     * A page key replaces the page and clears any dialog over it; any other key is a dialog, which
     * leaves the page in place. A null state while a dialog is open is the dialog closing: the page it
     * covered stays, exactly as it does on Android and the desktop. A null state with no dialog open
     * closes the page, which is the page's own Back row.
     */
    fun updateSurface(state: PortableSurfaceState?) {
        if (!active) return
        when {
            state == null && dialog != null -> dialog = null
            state == null -> { page = null; dialog = null }
            state.key in PAGE_SURFACE_KEYS -> {
                if (state.key != page?.key) pageEpoch++
                page = state.keepingMessage(from = page)
                dialog = null
            }
            else -> {
                if (state.key != dialog?.key) dialogEpoch++
                dialog = state.keepingMessage(from = dialog)
            }
        }
    }

    /**
     * The host rebuilds its frame every second; a validation message from the last action must
     * survive that rebuild until the draft changes or the surface closes.
     */
    private fun PortableSurfaceState.keepingMessage(from: PortableSurfaceState?): PortableSurfaceState =
        if (from?.key == key && message.isEmpty()) copy(message = from.message) else this

    /** Hide/revoke a session/background frame without making the reusable composition terminal. */
    fun clearFrame() {
        delivery.invalidate()
        vault = PortableVaultState.EMPTY
        page = null
        dialog = null
        pageEpoch++
        dialogEpoch++
    }

    fun close() {
        active = false
        delivery.close()
        vault = PortableVaultState.EMPTY
        artwork = null
        page = null
        dialog = null
        pageEpoch++
        dialogEpoch++
    }

    private fun invokeSurfaceAction(
        surfaceActions: PortableSurfaceActions,
        key: String,
        slot: SurfaceSlot = SurfaceSlot.DIALOG
    ): String? {
        val failure = try {
            surfaceActions.action(key)
        } catch (_: Exception) {
            "The action could not be completed. Nothing was changed."
        }
        // A refusal belongs to the surface that asked, not to whichever one is on top.
        if (active && failure != null) {
            when (slot) {
                SurfaceSlot.PAGE -> page = page?.copy(message = failure)
                SurfaceSlot.DIALOG -> dialog = dialog?.copy(message = failure)
            }
        }
        return failure
    }

    fun viewController(
        vaultActions: PortableVaultActions,
        surfaceActions: PortableSurfaceActions
    ): UIViewController = ComposeUIViewController {
        ForestTheme {
            if (active) {
                val ticket = frameTicket
                fun current() = active && delivery.current(ticket)
                PortableVaultScreen(
                    state = vault,
                    onTab = { position -> if (current()) vaultActions.selectTab(position) },
                    onQuery = { text -> if (current()) vaultActions.search(text) },
                    onTag = { tag -> if (current()) vaultActions.toggleTag(tag) },
                    onClearTags = { if (current()) vaultActions.clearTags() },
                    onTool = { action -> if (current()) vaultActions.tool(action) },
                    onCard = { index, action -> if (current()) vaultActions.card(index, action) },
                    onDismissToast = { if (current()) vaultActions.tool("dismissToast") },
                    cardLayout = cardLayout,
                    artwork = artwork
                )
                val openPage = page
                val openDialog = dialog
                if (openPage != null || openDialog != null) {
                    Box(Modifier.fillMaxSize()) {
                        if (openPage != null) {
                            val epoch = pageEpoch
                            fun pageCurrent() = active && epoch == pageEpoch && page?.key == openPage.key
                            val guarded = object : PortableSurfaceActions {
                                override fun change(key: String, value: String) { if (pageCurrent()) surfaceActions.change(key, value) }
                                override fun action(key: String): String? = if (pageCurrent()) surfaceActions.action(key) else "Reopen this page."
                            }
                            // The same page composable Android and the desktop draw in their frames.
                            SharedVaultToolsScreen(
                                title = openPage.title,
                                description = sharedToolsDescription(openPage.key),
                                groups = openPage.asToolGroups(),
                                warning = openPage.message,
                                busy = openPage.busy,
                                onSelectTool = { key -> if (pageCurrent()) invokeSurfaceAction(guarded, key, SurfaceSlot.PAGE) },
                                onBack = { if (pageCurrent()) invokeSurfaceAction(guarded, "dismiss", SurfaceSlot.PAGE) }
                            )
                        }
                        if (openDialog != null) {
                            val epoch = dialogEpoch
                            fun dialogCurrent() = active && epoch == dialogEpoch && dialog?.key == openDialog.key
                            val guarded = object : PortableSurfaceActions {
                                override fun change(key: String, value: String) { if (dialogCurrent()) surfaceActions.change(key, value) }
                                override fun action(key: String): String? = if (dialogCurrent()) surfaceActions.action(key) else "Reopen this dialog."
                            }
                            RenderSharedSurface(
                                dialog = openDialog,
                                dialogKey = "${openDialog.key}:$dialogEpoch",
                                artwork = artwork,
                                surfaceActions = guarded,
                                onAction = { key -> if (dialogCurrent()) invokeSurfaceAction(guarded, key) else "Reopen this dialog." },
                                onDismiss = { if (dialogCurrent()) invokeSurfaceAction(guarded, "dismiss") }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RenderSharedSurface(
    dialog: PortableSurfaceState,
    dialogKey: String,
    artwork: VaultArtwork?,
    surfaceActions: PortableSurfaceActions,
    onAction: (String) -> String?,
    onDismiss: () -> Unit
) {
    val rows = dialog.sections.flatMap { it.rows }
    fun row(key: String): PortableRow? = rows.firstOrNull { it.key == key }
    fun rowValue(key: String): String = row(key)?.value.orEmpty()
    fun rowDetail(key: String): String = row(key)?.detail.orEmpty()
    fun confirm() { onAction("confirm") }

    when (dialog.key) {
        "appearance" -> AppearanceDialog(
            inputKey = dialogKey,
            current = rowValue("theme"),
            blackInAuto = rowValue("blackInAuto") == "true",
            onSave = { theme, blackAuto ->
                surfaceActions.change("theme", theme)
                surfaceActions.change("blackInAuto", if (blackAuto) "true" else "false")
                confirm()
            },
            onDismiss = onDismiss,
            error = dialog.message.ifEmpty { null }
        )
        "about" -> AboutDialog(
            version = rowValue("build").ifEmpty { rowValue("info") },
            onDismiss = onDismiss,
            libraries = AboutLibraries.ios,
            onOpenLink = { url -> onAction("link:$url") == null }
        )
        "autoLock" -> AutoLockDialog(
            inputKey = dialogKey,
            currentSeconds = rowValue("seconds").toIntOrNull() ?: 0,
            options = AutoLockOptions.seconds,
            failed = dialog.message.isNotEmpty(),
            onSave = { seconds ->
                surfaceActions.change("seconds", seconds.toString())
                confirm()
            },
            onDismiss = onDismiss,
            relockOnBackground = row("relockOnBackground")?.let { it.value == "true" || it.checked },
            relockOnBackgroundLabel = "Lock immediately when app enters background",
            strings = autoLockStrings,
            onSaveWithBackground = if (row("relockOnBackground") != null) {
                { seconds, relockBackground ->
                    surfaceActions.change("seconds", seconds.toString())
                    surfaceActions.change("relockOnBackground", if (relockBackground) "true" else "false")
                    confirm()
                }
            } else {
                null
            }
        )
        "passwordChange" -> PasswordChangeDialog(
            inputKey = dialogKey,
            busy = dialog.busy,
            result = null,
            invalid = dialog.message.isNotEmpty(),
            maxFieldChars = PortableInputBounds.MAX_TEXT_CHARS,
            requiresUnlock = false,
            errorText = dialog.message.ifEmpty { null },
            onSubmit = { current, next, confirmation ->
                surfaceActions.change("current", current)
                surfaceActions.change("next", next)
                surfaceActions.change("confirmation", confirmation)
                confirm()
            },
            onDismiss = onDismiss
        )
        "biometricEnable" -> BiometricEnableDialog(
            title = dialog.title,
            detail = dialog.sections.firstOrNull()?.title.orEmpty().ifEmpty {
                "Enter the vault password to turn this on."
            },
            passwordLabel = row("password")?.title ?: "Vault password",
            confirmLabel = dialog.confirmLabel,
            cancelLabel = dialog.dismissLabel,
            initialError = dialog.message.ifEmpty { null },
            onConfirm = { password ->
                surfaceActions.change("password", password)
                onAction("confirm")
            },
            onDismiss = onDismiss
        )
        "prefsExportConfirm" -> PreferencesExportDialog(
            inputKey = dialogKey,
            busy = dialog.busy,
            onConfirm = { confirm() },
            onDismiss = onDismiss,
            errorText = dialog.message.ifEmpty { null }
        )
        "prefsConfirm" -> PreferencesImportDialog(
            busy = dialog.busy,
            count = rowValue("count").toIntOrNull(),
            skipped = rowValue("skipped").toIntOrNull() ?: 0,
            failed = dialog.message.isNotEmpty(),
            platformName = "iOS",
            failureText = dialog.message.ifEmpty { null },
            onConfirm = ::confirm,
            onDismiss = onDismiss
        )
        "delete" -> SharedVaultEntryDialog(
            kind = PortableEntryDialogKind.DELETE,
            entryId = rowValue("entryId").toLongOrNull() ?: 0L,
            inputKey = dialogKey,
            failed = false,
            onDismiss = onDismiss,
            onConfirm = ::confirm,
            onPinSubmit = {},
            deleteTitle = dialog.title,
            deleteMessage = row("info")?.title ?: dialog.message,
            deleteConfirmLabel = dialog.confirmLabel,
            cancelLabel = dialog.dismissLabel
        )
        "thunderbirdConfirm" -> EntryConfirmationDialog(
            title = dialog.title,
            busy = dialog.busy,
            error = dialog.message.ifEmpty { null },
            message = row("info")?.title ?: dialog.message,
            confirmLabel = dialog.confirmLabel,
            dismissLabel = dialog.dismissLabel,
            onConfirm = ::confirm,
            onDismiss = onDismiss
        )
        "pinEdit" -> SharedEntryPinDialog(
            entryId = rowValue("entryId").toLongOrNull() ?: -1L,
            title = dialog.title,
            inputLabel = row("pin")?.title ?: "PIN",
            confirmLabel = dialog.confirmLabel,
            dismissLabel = dialog.dismissLabel,
            maxLength = PortableInputBounds.MAX_TAG_CHARS,
            busy = dialog.busy,
            initialValue = "",
            error = dialog.message.ifEmpty { null },
            inputKey = dialogKey,
            onSubmit = { pin ->
                surfaceActions.change("pin", pin)
                confirm()
            },
            onDismiss = onDismiss
        )
        "counterEdit" -> EntryCounterDialog(
            inputKey = dialogKey,
            initialCounter = rowValue("counter").ifEmpty { "0" },
            title = dialog.title,
            inputLabel = row("counter")?.title ?: "Counter",
            confirmLabel = dialog.confirmLabel,
            dismissLabel = dialog.dismissLabel,
            isValid = PortableOtpFieldInput::validCounterText,
            busy = dialog.busy,
            error = dialog.message.ifEmpty { null },
            onSubmit = { text ->
                surfaceActions.change("counter", text)
                confirm()
            },
            onDismiss = onDismiss
        )
        "tagEdit" -> {
            val tagRows = rows.filter { it.key.startsWith("tag:") }
            val currentCsv = rowValue("tags")
            val currentSet = currentCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }.toSet()
            val states = LinkedHashMap<String, Boolean>()
            val counts = LinkedHashMap<String, Int>()
            for (tagRow in tagRows) {
                val tag = tagRow.title
                states[tag] = tagRow.checked || tag in currentSet
                tagRow.value.toIntOrNull()?.let { counts[tag] = it }
            }
            for (tag in currentSet) {
                if (tag !in states) states[tag] = true
            }
            TagsDialog(
                inputKey = dialogKey,
                initialStates = states,
                title = dialog.title,
                confirmLabel = dialog.confirmLabel,
                dismissLabel = dialog.dismissLabel,
                maxTagChars = PortableInputBounds.MAX_TAG_CHARS,
                tagCounts = counts,
                errorText = dialog.message.ifEmpty { null },
                dismissOnConfirm = false,
                onTagCreated = {},
                onSelectionConfirmed = { selectedStates ->
                    val chosen = selectedStates.filterValues { it }.keys.joinToString(", ")
                    surfaceActions.change("tags", chosen)
                    confirm()
                },
                onDismiss = onDismiss
            )
        }
        "sort" -> {
            val sortRows = rows.filter { it.key.startsWith("sort:") }
            EntryCopyDialog(
                fields = sortRows.map { it.title },
                title = dialog.title,
                cancelLabel = dialog.dismissLabel,
                onSelect = { index ->
                    sortRows.getOrNull(index)?.let { onAction(it.key) }
                },
                onDismiss = onDismiss
            )
        }
        "cardLayout" -> {
            val current = PortableCardLayout.values().firstOrNull { it.name == rowValue("layout") }
                ?: PortableCardLayout.DEFAULT
            val currentLabelDisplay = PortableLabelDisplay.values().firstOrNull { it.name == rowValue("labelDisplay") }
                ?: PortableLabelDisplay.TRUNCATE
            SharedCardLayoutDialog(
                inputKey = dialogKey,
                current = current,
                failed = dialog.message.isNotEmpty(),
                busy = dialog.busy,
                error = dialog.message.ifEmpty { null },
                onSave = { selected ->
                    surfaceActions.change("layout", selected.name)
                    confirm()
                },
                onDismiss = onDismiss,
                hideIssuer = rowValue("hideIssuer") == "true",
                showPreviousToken = rowValue("showPreviousToken") != "false",
                tokenGroupSize = rowValue("tokenGroupSize").toIntOrNull()?.takeIf { it == 0 || it == 2 || it == 3 } ?: 3,
                allowDefaultGrouping = false,
                onSaveDisplay = { selected, hideIssuer, showPreviousToken, tokenGroupSize ->
                    surfaceActions.change("layout", selected.name)
                    surfaceActions.change("hideIssuer", if (hideIssuer) "true" else "false")
                    surfaceActions.change("showPreviousToken", if (showPreviousToken) "true" else "false")
                    surfaceActions.change("tokenGroupSize", (tokenGroupSize ?: 3).toString())
                    confirm()
                },
                showIndividualCountdowns = rowValue("showIndividualTimeouts") != "false",
                onSaveCardDisplay = { selected, hideIssuer, showPreviousToken, tokenGroupSize, showIndividual ->
                    surfaceActions.change("layout", selected.name)
                    surfaceActions.change("hideIssuer", if (hideIssuer) "true" else "false")
                    surfaceActions.change("showPreviousToken", if (showPreviousToken) "true" else "false")
                    surfaceActions.change("tokenGroupSize", (tokenGroupSize ?: 3).toString())
                    surfaceActions.change("showIndividualTimeouts", if (showIndividual) "true" else "false")
                    confirm()
                },
                labelDisplay = currentLabelDisplay,
                showThumbnails = rowValue("showThumbnails") != "false",
                onSaveFullDisplay = { selected, hideIssuer, showPreviousToken, tokenGroupSize, showIndividual, chosenLabelDisplay, showThumbnails ->
                    surfaceActions.change("layout", selected.name)
                    surfaceActions.change("hideIssuer", if (hideIssuer) "true" else "false")
                    surfaceActions.change("showPreviousToken", if (showPreviousToken) "true" else "false")
                    surfaceActions.change("tokenGroupSize", (tokenGroupSize ?: 3).toString())
                    surfaceActions.change("showIndividualTimeouts", if (showIndividual) "true" else "false")
                    surfaceActions.change("labelDisplay", chosenLabelDisplay.name)
                    surfaceActions.change("showThumbnails", if (showThumbnails) "true" else "false")
                    confirm()
                },
                labelSizeSp = PortableTapMode.normalizeLabelSizeSp(rowValue("labelSizeSp").toIntOrNull() ?: 0),
                highlightExpiringTokens = rowValue("highlightToken") != "false",
                tapSingle = PortableTapMode.fromName(rowValue("tapSingle"), PortableTapMode.REVEAL),
                tapDouble = PortableTapMode.fromName(rowValue("tapDouble"), PortableTapMode.NOTHING),
                onSaveCompleteDisplay = { selected, hideIssuer, showPreviousToken, tokenGroupSize, showIndividual, chosenLabelDisplay, showThumbnails, chosenLabelSize, highlightToken, chosenTapSingle, chosenTapDouble ->
                    surfaceActions.change("layout", selected.name)
                    surfaceActions.change("hideIssuer", if (hideIssuer) "true" else "false")
                    surfaceActions.change("showPreviousToken", if (showPreviousToken) "true" else "false")
                    surfaceActions.change("tokenGroupSize", (tokenGroupSize ?: 3).toString())
                    surfaceActions.change("showIndividualTimeouts", if (showIndividual) "true" else "false")
                    surfaceActions.change("labelDisplay", chosenLabelDisplay.name)
                    surfaceActions.change("showThumbnails", if (showThumbnails) "true" else "false")
                    surfaceActions.change("labelSizeSp", chosenLabelSize.toString())
                    surfaceActions.change("highlightToken", if (highlightToken) "true" else "false")
                    surfaceActions.change("tapSingle", chosenTapSingle.name)
                    surfaceActions.change("tapDouble", chosenTapDouble.name)
                    confirm()
                },
                hideGlobalTimeout = rowValue("hideGlobalTimeout") == "true",
                tapToRevealTimeoutSeconds = PortableTapMode.normalizeRevealTimeoutSeconds(
                    rowValue("tapToRevealTimeoutSeconds").toIntOrNull() ?: 0
                ),
                thumbnailSizeDp = PortableCardLayout.normalizeThumbnailSizeDp(
                    rowValue("thumbnailSizeDp").toIntOrNull() ?: 0
                ),
                focusSearchOnStart = rowValue("focusSearchOnStart") == "true",
                onSaveSelection = { selection ->
                    surfaceActions.change("layout", selection.layout.name)
                    surfaceActions.change("hideIssuer", if (selection.hideIssuer) "true" else "false")
                    surfaceActions.change("showPreviousToken", if (selection.showPreviousToken) "true" else "false")
                    surfaceActions.change("tokenGroupSize", (selection.tokenGroupSize ?: 3).toString())
                    surfaceActions.change("showIndividualTimeouts", if (selection.showIndividualCountdowns) "true" else "false")
                    surfaceActions.change("labelDisplay", selection.labelDisplay.name)
                    surfaceActions.change("showThumbnails", if (selection.showThumbnails) "true" else "false")
                    surfaceActions.change("labelSizeSp", selection.labelSizeSp.toString())
                    surfaceActions.change("highlightToken", if (selection.highlightExpiringTokens) "true" else "false")
                    surfaceActions.change("tapSingle", selection.tapSingle.name)
                    surfaceActions.change("tapDouble", selection.tapDouble.name)
                    surfaceActions.change("hideGlobalTimeout", if (selection.hideGlobalTimeout) "true" else "false")
                    surfaceActions.change("tapToRevealTimeoutSeconds", selection.tapToRevealTimeoutSeconds.toString())
                    surfaceActions.change("thumbnailSizeDp", selection.thumbnailSizeDp.toString())
                    surfaceActions.change("focusSearchOnStart", if (selection.focusSearchOnStart) "true" else "false")
                    confirm()
                }
            )
        }
        "usedTokensNotice" -> HideableDialog(
            inputKey = dialogKey,
            title = dialog.title,
            message = dialog.message,
            dontShowAgainLabel = row("dontShowAgain")?.title ?: "Don't show this message again",
            confirmLabel = dialog.confirmLabel.ifEmpty { dialog.dismissLabel.ifEmpty { "OK" } },
            initialHidden = rowValue("dontShowAgain") == "true" || row("dontShowAgain")?.checked == true,
            onHiddenChanged = { hidden ->
                surfaceActions.change("dontShowAgain", if (hidden) "true" else "false")
            },
            onDismiss = {
                if (dialog.showConfirm) confirm() else onDismiss()
            }
        )
        "passwordImportChoice" -> {
            val count = rowValue("previewCount").toIntOrNull()
            SharedPasswordImportDialog(
                inputKey = dialogKey,
                busy = dialog.busy,
                count = count,
                failed = dialog.message.isNotEmpty(),
                onRead = { mode ->
                    val rawMode = if (mode == PortablePasswordImportMode.ARCHIVE) "archive" else "individual"
                    surfaceActions.change("passwordImportMode", rawMode)
                    onAction("passwordImportPreview")
                },
                onConfirm = ::confirm,
                onDismiss = onDismiss
            )
        }
        "fairEmailExportSelect", "thunderbirdExportSelect", "searchIncludes" -> {
            val choiceRows = rows.filter { it.key.startsWith("choice:") }
            val initialSelected = choiceRows.indices.filter { choiceRows[it].checked }.toSet()
            MultiChoiceSelectionDialog(
                inputKey = dialogKey,
                title = dialog.title,
                message = dialog.sections.firstOrNull()?.title.orEmpty(),
                items = choiceRows.map { it.title },
                confirmLabel = dialog.confirmLabel,
                dismissLabel = dialog.dismissLabel,
                initialSelected = initialSelected,
                busy = dialog.busy,
                error = dialog.message.ifEmpty { null },
                onConfirm = { selected ->
                    val mapped = selected.sorted().mapNotNull { idx ->
                        choiceRows.getOrNull(idx)?.key?.removePrefix("choice:")
                    }.joinToString(",")
                    surfaceActions.change("selectedIndices", mapped)
                    confirm()
                },
                onDismiss = onDismiss
            )
        }
        "backupExportDialog" -> EncryptedExportDialog(
            inputKey = dialogKey,
            busy = dialog.busy,
            error = dialog.message.ifEmpty { null },
            onSubmit = { first, second ->
                surfaceActions.change("backupPassword", first)
                surfaceActions.change("backupConfirm", second)
                confirm()
            },
            onDismiss = onDismiss
        )
        "restore" -> {
            val count = rowValue("previewCount").toIntOrNull()
            EncryptedRestoreDialog(
                inputKey = dialogKey,
                busy = dialog.busy,
                count = count,
                failed = dialog.message.isNotEmpty(),
                errorText = dialog.message.ifEmpty { null },
                onDecodeSelected = { password, format ->
                    surfaceActions.change("restoreFormat", format)
                    surfaceActions.change("password", password)
                    onAction("restorePreview")
                },
                onDecode = { password ->
                    surfaceActions.change("password", password)
                    onAction("restorePreview")
                },
                onConfirm = { replace ->
                    surfaceActions.change("replace", if (replace) "true" else "false")
                    confirm()
                },
                onDismiss = onDismiss
            )
        }
        "fairEmailImport" -> {
            val count = rowValue("previewCount").toIntOrNull()
            EmailImportDialog(
                inputKey = dialogKey,
                busy = dialog.busy,
                count = count,
                failed = dialog.message.isNotEmpty(),
                onRead = { password ->
                    surfaceActions.change("password", password)
                    onAction("fairEmailPreview")
                },
                onConfirm = ::confirm,
                onDismiss = onDismiss
            )
        }
        "linScpExport" -> {
            val choiceRows = rows.filter { it.key.startsWith("linScpExportSelect:") }
            LinScpExportDialog(
                inputKey = dialogKey,
                choices = choiceRows.map { it.title },
                busy = dialog.busy,
                error = dialog.message.ifEmpty { null },
                onSubmit = { selected, plainText, first, second ->
                    val entryIndices = selected.sorted().mapNotNull { idx ->
                        choiceRows.getOrNull(idx)?.key?.removePrefix("linScpExportSelect:")
                    }.joinToString(",")
                    surfaceActions.change("linScpSelectedIndices", entryIndices)
                    surfaceActions.change("linScpPlain", if (plainText) "true" else "false")
                    surfaceActions.change("linScpExportPassword", first)
                    surfaceActions.change("linScpExportConfirm", second)
                    confirm()
                },
                onDismiss = onDismiss
            )
        }
        "linScpImport" -> {
            val choiceRows = rows.filter { it.key.startsWith("linScpSelect:") }
            val count = choiceRows.size.takeIf { it > 0 }
            val keySelected = rowDetail("linScpKey") == "Key selected"
            LinScpImportDialog(
                inputKey = dialogKey,
                busy = dialog.busy,
                count = count,
                failed = dialog.message.isNotEmpty(),
                keySelected = keySelected,
                onChooseKey = { onAction("linScpKey") },
                onClearKey = { onAction("linScpClearKey") },
                onRead = { password ->
                    surfaceActions.change("linScpPassword", password)
                    onAction("linScpRead")
                },
                onConfirm = { selected ->
                    surfaceActions.change("linScpImportSelected", selected.sorted().joinToString(","))
                    confirm()
                },
                onDismiss = onDismiss,
                choices = choiceRows.map { it.title },
                secretLabel = "Backup password or base64 sessions.key",
                allowKeyFileSelection = true
            )
        }
        "uriImport" -> {
            val collecting = rowValue("collecting") == "true"
            val imageBusy = rowValue("imageBusy") == "true"
            val imageReady = rowValue("imageReady") == "true"
            val imageFailed = rowValue("imageFailed") == "true"
            val cameraSupported = rowValue("cameraSupported") == "true"
            UriImportDialog(
                inputKey = dialogKey,
                message = dialog.message.ifEmpty { rowValue("migrationNotice").ifEmpty { null } },
                collecting = collecting,
                imageBusy = imageBusy,
                imageReady = imageReady,
                imageFailed = imageFailed,
                onChooseImage = { onAction("qrImage") },
                onScanCamera = if (cameraSupported) { { onAction("qrCamera") } } else null,
                onDiscardImage = { onAction("qrImageDiscard") },
                onImportImage = { allowAdditional ->
                    surfaceActions.change("allowAdditional", if (allowAdditional) "true" else "false")
                    onAction("qrImageImport")
                },
                onSubmit = { uri, allowAdditional ->
                    surfaceActions.change("uri", uri)
                    surfaceActions.change("allowAdditional", if (allowAdditional) "true" else "false")
                    confirm()
                },
                onDismiss = onDismiss
            )
        }
        "qr", "qrFromEdit" -> {
            val matrixSize = rowValue("matrixSize").toIntOrNull() ?: 0
            val matrixBits = rowValue("matrixBits")
            if (matrixSize > 0 && matrixBits.length >= matrixSize * matrixSize) {
                QrCodeDialog(
                    title = dialog.title,
                    matrixSize = matrixSize,
                    matrixBits = matrixBits,
                    confirmLabel = dialog.confirmLabel,
                    onDismiss = onDismiss
                )
            } else {
                PortableSurfaceDialog(
                    state = dialog,
                    onChange = { key, value -> surfaceActions.change(key, value) },
                    onAction = { key -> onAction(key) },
                    onDismiss = onDismiss
                )
            }
        }
        "archiveExport" -> {
            val archiveRows = rows.filter { it.key.startsWith("archiveExportSelect:") }
            ArchiveExportDialog(
                labels = archiveRows.map { it.title },
                onSelect = { index ->
                    archiveRows.getOrNull(index)?.let { onAction(it.key) }
                },
                onDismiss = onDismiss
            )
        }
        "passwordExport" -> {
            val groupRows = rows.filter { it.key.startsWith("pwGroup:") }
            PasswordExportDialog(
                groups = groupRows.map { it.title },
                foreign = rowValue("foreign").toIntOrNull() ?: 0,
                archives = rowValue("archives").toIntOrNull() ?: 0,
                onSelect = { index ->
                    groupRows.getOrNull(index)?.let { onAction(it.key) }
                },
                onDismiss = onDismiss
            )
        }
        "thumbnailEdit" -> {
            val names = rowValue("catalog").split(",").map { it.trim() }.filter { it.isNotEmpty() }
            SharedThumbnailPickerDialog(
                title = dialog.title,
                selected = rowValue("selected"),
                catalogNames = names,
                artwork = artwork,
                busy = dialog.busy,
                message = dialog.message,
                unchangedLabel = rowValue("unchangedLabel").ifEmpty { "Reset to Default" },
                onSelect = { chosen ->
                    surfaceActions.change("thumbnail", chosen)
                    confirm()
                },
                onDismiss = onDismiss
            )
        }
        "storageLocation" -> StorageLocationDialog(
            directory = rowValue("directory"),
            filenames = rows.filter { it.key.startsWith("file:") }.map { it.title },
            onDismiss = onDismiss,
            title = dialog.title,
            guidance = listOf(
                "The app container holds the encrypted vault, automatic backup, and portable preferences. Keep device backups encrypted. External exports may contain plaintext secrets and are not listed here.",
                "Files live inside this app's private iOS sandbox container. Use password-encrypted backups to move accounts to another device."
            ),
            strings = storageLocationStrings
        )
        "emailEdit" -> {
            val accountFields = rows.filter { it.key.startsWith("acct:") }.map { row ->
                val parts = row.key.split(":", limit = 4)
                val kind = parts.getOrElse(2) { PortableEmailField.KIND_TEXT }
                val fieldName = parts.getOrElse(3) { row.title }
                PortableEmailField(name = fieldName, value = row.value, kind = kind)
            }
            val identityGroups = linkedMapOf<Int, MutableList<PortableEmailField>>()
            rows.filter { it.key.startsWith("id:") }.forEach { row ->
                val parts = row.key.split(":", limit = 5)
                val idIdx = parts.getOrNull(1)?.toIntOrNull() ?: 0
                val kind = parts.getOrElse(3) { PortableEmailField.KIND_TEXT }
                val fieldName = parts.getOrElse(4) { row.title }
                identityGroups.getOrPut(idIdx) { mutableListOf() }
                    .add(PortableEmailField(name = fieldName, value = row.value, kind = kind))
            }
            val orderedIdentities = identityGroups.entries.sortedBy { it.key }.map { it.value.toList() }
            SharedEmailEditDialog(
                inputKey = dialogKey,
                busy = dialog.busy,
                initial = PortableEmailEditDraft(
                    issuer = rowValue("issuer"),
                    label = rowValue("label"),
                    hiddenLabel = rowValue("hiddenLabel"),
                    tags = rowValue("tags"),
                    thumbnail = rowValue("thumbnail"),
                    account = accountFields,
                    identities = orderedIdentities
                ),
                thumbnailNames = rowValue("thumbnailCatalog").split(",").filter { it.isNotEmpty() },
                artwork = artwork,
                error = dialog.message.ifEmpty { null },
                onSubmit = { draft ->
                    surfaceActions.change("issuer", draft.issuer)
                    surfaceActions.change("label", draft.label)
                    surfaceActions.change("hiddenLabel", draft.hiddenLabel)
                    surfaceActions.change("tags", draft.tags)
                    surfaceActions.change("thumbnail", draft.thumbnail)
                    draft.account.forEachIndexed { fIdx, field ->
                        surfaceActions.change("acctVal:$fIdx", field.value)
                    }
                    draft.identities.forEachIndexed { idIdx, fields ->
                        fields.forEachIndexed { fIdx, field ->
                            surfaceActions.change("idVal:$idIdx:$fIdx", field.value)
                        }
                    }
                    confirm()
                },
                onDismiss = onDismiss,
                onManageTags = { onAction("tags") },
                onViewDetails = { onAction("details") },
                onDelete = { onAction("delete") }
            )
        }
        "emailPasswordEdit" -> {
            val count = (rowValue("identityCount").toIntOrNull() ?: 1).coerceAtLeast(1)
            SharedEmailPasswordDialog(
                inputKey = dialogKey,
                initial = PortableEmailPasswordDraft(
                    incoming = "",
                    outgoing = List(count) { "" }
                ),
                busy = dialog.busy,
                failed = dialog.message.isNotEmpty(),
                errorText = dialog.message.ifEmpty { null },
                onSubmit = { draft ->
                    surfaceActions.change("inPass", draft.incoming)
                    draft.outgoing.forEachIndexed { idx, pw ->
                        surfaceActions.change("outPass:$idx", pw)
                    }
                    confirm()
                },
                onDismiss = onDismiss
            )
        }
        "emailSettingsEdit" -> {
            val count = (rowValue("identityCount").toIntOrNull() ?: 1).coerceAtLeast(1)
            val removable = rowValue("removableIndices")
                .split(",")
                .mapNotNull { it.trim().toIntOrNull() }
                .toSet()
            val outgoing = (0 until count).map { idx ->
                PortableEmailConnectionDraft(
                    host = rowValue("outHost:$idx"),
                    port = rowValue("outPort:$idx"),
                    encryption = rowValue("outEnc:$idx").toIntOrNull() ?: 0,
                    username = rowValue("outUser:$idx"),
                    authentication = rowValue("outAuth:$idx").ifEmpty { "0" }
                )
            }
            val identities = (0 until count).map { idx ->
                PortableEmailIdentityDraft(
                    name = rowValue("outName:$idx"),
                    address = rowValue("outAddr:$idx")
                )
            }
            val addedCount = (rowValue("addedCount").toIntOrNull() ?: 0)
                .coerceIn(0, PortableInputBounds.MAX_EMAIL_IDENTITIES)
            val addedIdentities = (0 until addedCount).map { addedIdx ->
                PortableAddedEmailIdentityDraft(
                    identity = PortableEmailIdentityDraft(
                        name = rowValue("addName:$addedIdx"),
                        address = rowValue("addAddr:$addedIdx")
                    ),
                    connection = PortableEmailConnectionDraft(
                        host = rowValue("addHost:$addedIdx"),
                        port = rowValue("addPort:$addedIdx").ifEmpty { "587" },
                        encryption = rowValue("addEnc:$addedIdx").toIntOrNull() ?: 1,
                        username = rowValue("addUser:$addedIdx"),
                        authentication = rowValue("addAuth:$addedIdx").ifEmpty { "1" }
                    ),
                    password = ""
                )
            }
            SharedEmailSettingsDialog(
                inputKey = dialogKey,
                busy = dialog.busy,
                initial = PortableEmailSettingsDraft(
                    protocol = rowValue("protocol").toIntOrNull() ?: 0,
                    incoming = PortableEmailConnectionDraft(
                        host = rowValue("inHost"),
                        port = rowValue("inPort"),
                        encryption = rowValue("inEnc").toIntOrNull() ?: 0,
                        username = rowValue("inUser"),
                        authentication = rowValue("inAuth").ifEmpty { "0" }
                    ),
                    outgoing = outgoing,
                    identities = identities,
                    accountName = rowValue("accountName"),
                    removedIdentities = emptySet(),
                    removableIdentities = removable,
                    primaryIdentityIndex = rowValue("primaryIndex").toIntOrNull(),
                    addedIdentities = addedIdentities
                ),
                failed = dialog.message.isNotEmpty(),
                errorText = dialog.message.ifEmpty { null },
                onSubmit = { draft ->
                    draft.accountName?.let { surfaceActions.change("accountName", it) }
                    surfaceActions.change("protocol", draft.protocol.toString())
                    surfaceActions.change("inHost", draft.incoming.host)
                    surfaceActions.change("inPort", draft.incoming.port)
                    surfaceActions.change("inEnc", draft.incoming.encryption.toString())
                    surfaceActions.change("inUser", draft.incoming.username)
                    draft.incoming.authentication?.let { surfaceActions.change("inAuth", it) }
                    surfaceActions.change("removedIndices", draft.removedIdentities.sorted().joinToString(","))
                    surfaceActions.change("primaryIndex", draft.primaryIdentityIndex?.toString().orEmpty())
                    surfaceActions.change("addedCount", draft.addedIdentities.size.toString())
                    draft.outgoing.forEachIndexed { idx, conn ->
                        surfaceActions.change("outHost:$idx", conn.host)
                        surfaceActions.change("outPort:$idx", conn.port)
                        surfaceActions.change("outEnc:$idx", conn.encryption.toString())
                        surfaceActions.change("outUser:$idx", conn.username)
                        conn.authentication?.let { surfaceActions.change("outAuth:$idx", it) }
                    }
                    draft.identities?.forEachIndexed { idx, sender ->
                        surfaceActions.change("outName:$idx", sender.name)
                        surfaceActions.change("outAddr:$idx", sender.address)
                    }
                    draft.addedIdentities.forEachIndexed { addedIdx, added ->
                        surfaceActions.change("addName:$addedIdx", added.identity.name)
                        surfaceActions.change("addAddr:$addedIdx", added.identity.address)
                        surfaceActions.change("addHost:$addedIdx", added.connection.host)
                        surfaceActions.change("addPort:$addedIdx", added.connection.port)
                        surfaceActions.change("addEnc:$addedIdx", added.connection.encryption.toString())
                        surfaceActions.change("addUser:$addedIdx", added.connection.username)
                        surfaceActions.change("addAuth:$addedIdx", added.connection.authentication ?: "1")
                        surfaceActions.change("addPass:$addedIdx", added.password)
                    }
                    confirm()
                },
                onDismiss = onDismiss
            )
        }
        "emailEditor" -> SharedEmailAccountDialog(
            busy = dialog.busy,
            inputKey = dialogKey,
            initial = PortableEmailAccountDraft(
                name = rowValue("name"),
                address = rowValue("address"),
                protocol = rowValue("inProtoNum").toIntOrNull() ?: 0,
                incomingHost = rowValue("inHost"),
                incomingPort = rowValue("inPort").ifEmpty { "993" },
                incomingEncryption = rowValue("inEncNum").toIntOrNull() ?: 0,
                incomingAuth = rowValue("inAuth").ifEmpty { "1" },
                incomingUser = rowValue("inUser"),
                incomingPassword = "",
                outgoingHost = rowValue("outHost"),
                outgoingPort = rowValue("outPort").ifEmpty { "465" },
                outgoingEncryption = rowValue("outEncNum").toIntOrNull() ?: 0,
                outgoingAuth = rowValue("outAuth").ifEmpty { "1" },
                outgoingUser = rowValue("outUser"),
                outgoingPassword = "",
                tags = rowValue("tags"),
                thumbnail = rowValue("thumbnail")
            ),
            editing = rowValue(VaultOperationSurfaces.editingKey) == "true",
            error = dialog.message.ifEmpty { null },
            thumbnailNames = rowValue("thumbnailCatalog").split(",").filter { it.isNotEmpty() },
            artwork = artwork,
            onSwitchToManual = if (dialog.title != "Edit email account") {
                { onAction("switchToManualEditor") }
            } else {
                null
            },
            onSwitchToPassword = if (dialog.title != "Edit email account") {
                { onAction("switchToPasswordEditor") }
            } else {
                null
            },
            onSwitchToUriImport = if (dialog.title != "Edit email account") {
                { onAction("switchToUriImport") }
            } else {
                null
            },
            onSubmit = { draft ->
                surfaceActions.change("name", draft.name)
                surfaceActions.change("address", draft.address)
                surfaceActions.change("inProto", draft.protocol.toString())
                surfaceActions.change("inHost", draft.incomingHost)
                surfaceActions.change("inPort", draft.incomingPort)
                surfaceActions.change("inEnc", draft.incomingEncryption.toString())
                surfaceActions.change("inAuth", draft.incomingAuth)
                surfaceActions.change("inUser", draft.incomingUser)
                surfaceActions.change("inPass", draft.incomingPassword)
                surfaceActions.change("outHost", draft.outgoingHost)
                surfaceActions.change("outPort", draft.outgoingPort)
                surfaceActions.change("outEnc", draft.outgoingEncryption.toString())
                surfaceActions.change("outAuth", draft.outgoingAuth)
                surfaceActions.change("outUser", draft.outgoingUser)
                surfaceActions.change("outPass", draft.outgoingPassword)
                surfaceActions.change("tags", draft.tags)
                surfaceActions.change("thumbnail", draft.thumbnail)
                confirm()
            },
            onDismiss = onDismiss
        )
        "passwordCreate" -> SharedPasswordEntryDialog(
            inputKey = dialogKey,
            initial = PortablePasswordEditDraft(
                url = rowValue("url"),
                username = rowValue("username"),
                password = "",
                issuer = rowValue("issuer"),
                tags = rowValue("tags"),
                thumbnail = rowValue("thumbnail"),
                note = rowValue("note")
            ),
            failed = dialog.message.isNotEmpty(),
            busy = dialog.busy,
            editing = false,
            errorText = dialog.message.ifEmpty { null },
            thumbnailNames = rowValue("thumbnailCatalog").split(",").filter { it.isNotEmpty() },
            artwork = artwork,
            onSwitchToManual = { onAction("switchToManualEditor") },
            onSwitchToEmail = { onAction("switchToEmailEditor") },
            onSwitchToUriImport = { onAction("switchToUriImport") },
            onSubmit = { draft ->
                surfaceActions.change("issuer", draft.issuer)
                surfaceActions.change("url", draft.url)
                surfaceActions.change("username", draft.username)
                surfaceActions.change("password", draft.password)
                surfaceActions.change("note", draft.note)
                surfaceActions.change("tags", draft.tags)
                surfaceActions.change("thumbnail", draft.thumbnail)
                confirm()
            },
            onDismiss = onDismiss
        )
        "editor" -> {
            // The mode is a row the contract sets, not a title this host would have to recognise.
            val editingEntry = rowValue(VaultOperationSurfaces.editingKey) == "true"
            SharedManualEntryDialog(
                busy = dialog.busy,
                inputKey = dialogKey,
                initial = PortableEntryDraft(
                    kind = rowValue("type").ifEmpty { "TOTP" },
                    issuer = rowValue("issuer"),
                    label = rowValue("label"),
                    hiddenLabel = rowValue("hiddenLabel"),
                    secret = rowValue("secret"),
                    digits = rowValue("digits").ifEmpty { "6" },
                    period = rowValue("period").ifEmpty { "30" },
                    counter = rowValue("counter").ifEmpty { "0" },
                    algorithm = rowValue("algorithm").ifEmpty { "SHA1" },
                    pin = rowValue("pin"),
                    publicKey = rowValue("publicKey"),
                    privateKey = rowValue("privateKey"),
                    sshHost = rowValue("sshHost"),
                    sshPort = rowValue("sshPort"),
                    sshUsername = rowValue("sshUsername"),
                    sshPassword = rowValue("sshPassword"),
                    tags = rowValue("tags"),
                    thumbnail = rowValue("thumbnail")
                ),
                editing = editingEntry,
                error = dialog.message.ifEmpty { null },
                onSwitchToPassword = if (!editingEntry) {
                    { onAction("switchToPasswordEditor") }
                } else {
                    null
                },
                onSwitchToEmail = if (!editingEntry) {
                    { onAction("switchToEmailEditor") }
                } else {
                    null
                },
                onSwitchToUriImport = if (!editingEntry) {
                    { onAction("switchToUriImport") }
                } else {
                    null
                },
                thumbnailNames = rowValue("thumbnailCatalog").split(",").filter { it.isNotEmpty() },
                artwork = artwork,
                onShowQrCode = if (editingEntry && rowValue("canShowQr") == "true") {
                    { onAction("qrFromEdit") }
                } else {
                    null
                },
                onManageTags = if (editingEntry) {
                    { onAction("tags") }
                } else {
                    null
                },
                onViewDetails = if (editingEntry && rowValue("type") != "NOTE") {
                    { onAction("details") }
                } else {
                    null
                },
                onDelete = if (editingEntry) {
                    { onAction("delete") }
                } else {
                    null
                },
                onSubmit = { draft ->
                    surfaceActions.change("type", draft.kind)
                    surfaceActions.change("issuer", draft.issuer)
                    surfaceActions.change("label", draft.label)
                    surfaceActions.change("hiddenLabel", draft.hiddenLabel)
                    surfaceActions.change("secret", draft.secret)
                    surfaceActions.change("digits", draft.digits)
                    surfaceActions.change("period", draft.period)
                    surfaceActions.change("counter", draft.counter)
                    surfaceActions.change("algorithm", draft.algorithm)
                    surfaceActions.change("pin", draft.pin)
                    surfaceActions.change("publicKey", draft.publicKey)
                    surfaceActions.change("privateKey", draft.privateKey)
                    surfaceActions.change("sshHost", draft.sshHost)
                    surfaceActions.change("sshPort", draft.sshPort)
                    surfaceActions.change("sshUsername", draft.sshUsername)
                    surfaceActions.change("sshPassword", draft.sshPassword)
                    surfaceActions.change("tags", draft.tags)
                    surfaceActions.change("thumbnail", draft.thumbnail)
                    surfaceActions.change("clearHiddenLabel", if (draft.clearHiddenLabel) "true" else "false")
                    surfaceActions.change("clearPin", if (draft.clearPin) "true" else "false")
                    surfaceActions.change("clearSshPassword", if (draft.clearSshPassword) "true" else "false")
                    confirm()
                },
                onDismiss = onDismiss
            )
            if (rowValue("showingQr") == "true") {
                val qrSize = rowValue("qrMatrixSize").toIntOrNull() ?: 0
                val qrBits = rowValue("qrMatrixBits")
                if (qrSize > 0 && qrBits.length >= qrSize * qrSize) {
                    QrCodeDialog(
                        title = manualEntryStrings.qrTitle,
                        matrixSize = qrSize,
                        matrixBits = qrBits,
                        confirmLabel = manualEntryStrings.close,
                        onDismiss = { onAction("closeQrFromEdit") }
                    )
                }
            }
        }
        else -> when {
            dialog.key.startsWith("passwordEdit:") && rows.isNotEmpty() -> {
                val extraRows = rows.filter { it.key.startsWith("pwCol:") }
                val extraFields = extraRows.map { row ->
                    val parts = row.key.split(":", limit = 4)
                    val kind = parts.getOrElse(2) { PortableEmailField.KIND_TEXT }
                    val colName = parts.getOrElse(3) { row.title }
                    PortableEmailField(name = colName, value = row.value, kind = kind)
                }
                SharedPasswordEntryDialog(
                    inputKey = dialogKey,
                    initial = PortablePasswordEditDraft(
                        url = rowValue("url"),
                        username = rowValue("username"),
                        password = "",
                        issuer = rowValue("issuer"),
                        label = rowValue("label"),
                        tags = rowValue("tags"),
                        thumbnail = rowValue("thumbnail"),
                        extraFields = extraFields,
                        customColumnsMode = rowValue("customColumnsMode") == "true",
                        archiveMode = rowValue("archiveMode") == "true",
                        archiveSizeBytes = rowValue("archiveSizeBytes").toIntOrNull() ?: 0
                    ),
                    failed = dialog.message.isNotEmpty(),
                    busy = dialog.busy,
                    errorText = dialog.message.ifEmpty { null },
                    thumbnailNames = rowValue("thumbnailCatalog").split(",").filter { it.isNotEmpty() },
                    artwork = artwork,
                    onManageTags = { onAction("tags") },
                    onViewDetails = if (rowValue("archiveMode") != "true") {
                        { onAction("details") }
                    } else {
                        null
                    },
                    onExportArchive = if (rowValue("archiveMode") == "true") {
                        { onAction("exportArchive") }
                    } else {
                        null
                    },
                    onDelete = { onAction("delete") },
                    onSubmit = { draft ->
                        surfaceActions.change("url", draft.url)
                        surfaceActions.change("username", draft.username)
                        surfaceActions.change("password", draft.password)
                        surfaceActions.change("issuer", draft.issuer)
                        surfaceActions.change("label", draft.label)
                        surfaceActions.change("tags", draft.tags)
                        surfaceActions.change("thumbnail", draft.thumbnail)
                        draft.extraFields.forEachIndexed { idx, field ->
                            surfaceActions.change("pwColVal:$idx", field.value)
                        }
                        confirm()
                    },
                    onDismiss = onDismiss
                )
            }
            dialog.key.startsWith("details:") && rows.any { it.key.startsWith("emailDetail:") } -> {
                val entryIdx = dialog.key.removePrefix("details:")
                // The rows the email surface supplies are the whole list: no build shows a tags row here, and
                // the "info:Tags" key this used to look for is emitted by nothing.
                val detailRows = rows.filter { it.key.startsWith("emailDetail:") }
                    .map { detail -> PortableDetailRow(label = detail.title, value = detail.value) }
                val toggleRow = rows.firstOrNull { it.key.startsWith("toggleEmailSecrets:") }
                SharedEmailDetailsDialog(
                    rows = detailRows,
                    secretsVisible = toggleRow?.title == emailDetailsStrings.hideSecrets,
                    onToggleSecrets = { onAction(toggleRow?.key ?: "toggleEmailSecrets:$entryIdx") },
                    onEditSettings = { onAction("editEmailSettings:$entryIdx") },
                    onEditPasswords = { onAction("editEmailPasswords:$entryIdx") },
                    onDismiss = onDismiss,
                    strings = emailDetailsStrings
                )
            }
            (dialog.key.startsWith("more:") || dialog.key.startsWith("copySelect:")) && rows.isNotEmpty() -> EntryCopyDialog(
                fields = rows.map { it.title },
                title = dialog.title,
                cancelLabel = dialog.dismissLabel,
                onSelect = { index ->
                    rows.getOrNull(index)?.let { onAction(it.key) }
                },
                onDismiss = onDismiss
            )
            dialog.key.startsWith("details:") && rows.isNotEmpty() -> {
                val infoLines = rows.filter { it.kind == PortableRow.KIND_INFO }.map { row ->
                    if (row.value.isNotEmpty()) "${row.title}: ${row.value}" else row.title
                }
                val actionRows = rows.filter { it.kind != PortableRow.KIND_INFO && it.enabled }
                EntryDetailsDialog(
                    title = dialog.title,
                    body = infoLines.joinToString("\n"),
                    confirmLabel = dialog.dismissLabel,
                    actions = actionRows.map { row ->
                        if (row.detail.isNotEmpty()) "${row.title} (${row.detail})" else row.title
                    },
                    onAction = { index ->
                        actionRows.getOrNull(index)?.let { onAction(it.key) }
                    },
                    onDismiss = onDismiss
                )
            }
            else -> PortableSurfaceDialog(
                state = dialog,
                onChange = { key, value -> surfaceActions.change(key, value) },
                onAction = { key -> onAction(key) },
                onDismiss = onDismiss
            )
        }
    }
}
