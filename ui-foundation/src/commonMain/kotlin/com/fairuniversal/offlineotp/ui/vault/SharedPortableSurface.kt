package com.fairuniversal.offlineotp.ui.vault

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import com.fairuniversal.offlineotp.ui.portable.*
import com.fairuniversal.offlineotp.ui.unlock.HardwareEnrollmentAction

/**
 * Native dialog actions. [action] returns null on success, or a safe user-facing message when the
 * host refused the request; the shared form keeps the draft and shows that message.
 */
interface PortableSurfaceActions {
    fun change(key: String, value: String)
    fun action(key: String): String?
}

/** Page/dialog projection only. Native adapters retain slot lifetimes and validate every action. */
class PortablePageRequest(val state: PortableSurfaceState, val onAction: (String) -> Unit) {
    override fun toString(): String = "PortablePageRequest(redacted)"
}

/** Platform metadata is explicit; the shared owner never guesses a host from a title or key. */
class PortableDialogRequest(
    val state: PortableSurfaceState,
    val platformName: String,
    val libraries: List<PortableLibraryNotice>,
    val strings: PortableSurfaceRendererStrings,
    val dialogKey: String,
    val artwork: VaultArtwork?,
    val surfaceActions: PortableSurfaceActions,
    val onAction: (String) -> String?,
    val onDismiss: () -> Unit
) {
    override fun toString(): String = "PortableDialogRequest(redacted)"
}

/**
 * Common page/dialog stacking and leaf assembly. A dialog overlays the originating page; an empty
 * projection emits no frame. Requests carry guarded callbacks, not native session authority.
 */
@Composable
fun PortableSurfaceLayersContent(page: PortablePageRequest?, dialog: PortableDialogRequest?) {
    if (page == null && dialog == null) return
    Box(Modifier.fillMaxSize()) {
        if (page != null) {
            val openPage = page.state
            SharedVaultToolsScreen(
                title = openPage.title,
                description = sharedToolsDescription(openPage.key),
                groups = openPage.asToolGroups(),
                warning = openPage.message,
                busy = openPage.busy,
                onSelectTool = page.onAction,
                onBack = { page.onAction("dismiss") }
            )
        }
        if (dialog != null) RenderSharedSurface(
            dialog = dialog.state,
            platformName = dialog.platformName,
            libraries = dialog.libraries,
            strings = dialog.strings,
            dialogKey = dialog.dialogKey,
            artwork = dialog.artwork,
            surfaceActions = dialog.surfaceActions,
            onAction = dialog.onAction,
            onDismiss = dialog.onDismiss
        )
    }
}

/**
 * The portable surface renderer currently uses default English dialog values. One value is enough, and it keeps the email toggle
 * row comparison and the dialog's own button wording reading from the same source instead of one Kotlin
 * literal in the renderer each.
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

/** Common selection and argument assembly for portable surfaces. Native adapters must validate
 * each callback against the originating surface lifetime/session before passing it here.
 * Platform name and dependency notices are explicit values, never inferred by this renderer.
 */
@Composable
fun RenderSharedSurface(
    dialog: PortableSurfaceState,
    platformName: String,
    libraries: List<PortableLibraryNotice>,
    strings: PortableSurfaceRendererStrings,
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
        "automaticBackup" -> {
            val presentation = dialog.automaticBackup
            if (presentation == null) {
                // Missing typed metadata never falls back to actionable generic rows.
                ConfirmationSurfaceContent(ConfirmationSurface.Message(
                    title = dialog.title, message = dialog.message,
                    confirmLabel = dialog.dismissLabel, dismissLabel = dialog.dismissLabel,
                    onConfirm = onDismiss, onDismiss = onDismiss))
            } else {
                val state = presentation.state
                val words = presentation.words
                fun enable(copy: Boolean, password: String, confirmation: String, minutes: Int, keep: Int): Boolean {
                    return try {
                        surfaceActions.change("automaticVaultCopy", copy.toString())
                        surfaceActions.change("automaticMinutes", minutes.toString())
                        surfaceActions.change("automaticKeep", keep.toString())
                        surfaceActions.change("automaticPassword", password)
                        surfaceActions.change("automaticConfirmation", confirmation)
                        onAction("automaticEnable") == null
                    } finally {
                        surfaceActions.change("automaticPassword", "")
                        surfaceActions.change("automaticConfirmation", "")
                    }
                }
                AutomaticBackupSurfaceContent(AutomaticBackupSurface(
                    inputKey = dialogKey, initialFolder = state.folder,
                    enabled = state.enabled, busy = state.workerBusy, submitting = dialog.busy,
                    status = listOf(state.status, dialog.message).filter { it.isNotEmpty() }.distinct().joinToString("\n"),
                    remembered = state.remembered,
                    initialMinutes = rowValue("automaticMinutes").toIntOrNull() ?: state.minutes.coerceIn(1, 1440).toInt(),
                    initialRetention = rowValue("automaticKeep").toIntOrNull() ?: state.keep.coerceIn(1, 100).toInt(),
                    vaultCopyEnabled = state.vaultCopy,
                    initialVaultCopy = row("automaticVaultCopy")?.checked ?: state.vaultCopy,
                    onEnable = { _, password, confirmation, minutes, keep -> enable(false, password, confirmation, minutes, keep) },
                    onEnableSnapshots = { _, minutes, keep -> enable(true, "", "", minutes, keep) },
                    onChooseFolder = { onAction("automaticChooseFolder") },
                    onDisable = { onAction("automaticDisable") },
                    onRunNow = { onAction("automaticRun") }, onDismiss = onDismiss,
                    strings = AutomaticBackupDialogStrings(
                        title = dialog.title, policyNote = words.overview, destinationNote = words.detail,
                        folderField = words.destination, chooseDestination = words.chooseFolder,
                        useSeparateExport = words.backupPasswordEncryption, useFullVaultCopies = words.vaultCopyToggle,
                        vaultCopyNote = words.copyInfo, passwordField = words.password, confirmPasswordField = words.confirmation,
                        intervalField = words.minutes, retentionField = words.keep,
                        invalidMessage = words.invalidMessage,
                        encryptionLine = { kind -> words.encryption + ": " + kind },
                        encryptionVaultCopy = words.vaultCopyEncryption, encryptionPassword = words.backupPasswordEncryption,
                        destinationLine = { folder -> words.destination + ": " + folder },
                        intervalLine = { minutes, keep -> words.policy + ": " + words.intervalValue(minutes.toLong(), keep.toLong()) },
                        backUpNow = words.backUpNow,
                        disableAndForget = if (state.enabled) words.disableAndForget else words.forget,
                        enableAndRemember = words.enable, close = words.close)))
            }
        }

        "hardwareRemove" -> HardwareSurfaceContent(HardwareSurface.Removal(
            phase = HardwareRemovalPhase.values().firstOrNull { it.name == rowValue("hardwareRemoveInfo") }
                ?: HardwareRemovalPhase.FAILED,
            onRemove = { onAction("hardwareRemoveConfirm") }, onDismiss = onDismiss,
            strings = HardwareOperationStrings(
                removalTitle = dialog.title, removeQuestion = row("hardwareRemoveInfo")?.title.orEmpty(),
                removeAction = row("hardwareRemoveConfirm")?.title.orEmpty(),
                removed = dialog.message.ifEmpty { VaultSentences.hardware.removeDone },
                removalFailed = dialog.message.ifEmpty { VaultSentences.hardware.removeRecordFailed },
                close = dialog.confirmLabel, cancel = dialog.dismissLabel)
        ))
        "hardwareOath" -> {
            val renameWarning = row("hardwareRenameWarning")
            val deleteWarning = row("hardwareDeleteWarning")
            val busy = row("hardwarePassword")?.enabled == false
            var attempt by remember(dialogKey, renameWarning?.value, deleteWarning?.value) { mutableStateOf(0) }
            var refusal by remember(dialogKey, renameWarning?.value, deleteWarning?.value) { mutableStateOf<String?>(null) }
            // A host-side validation refusal starts a clean shared form, not a stuck consumed
            // confirmation. No PIN/draft survives this retry identity change.
            fun complete(message: String?) {
                if (message != null) { refusal = message; attempt++ }
            }
            when {
                renameWarning != null -> HardwareAccountConfirmationSurfaceContent(
                    HardwareAccountConfirmationSurface.Rename(
                        inputKey = listOf(dialogKey, "rename", renameWarning.value, attempt), label = "", busy = busy, capable = renameWarning.enabled,
                        onConfirm = { pin, issuer, name ->
                            try {
                                surfaceActions.change("hardwarePassword", pin.concatToString())
                                surfaceActions.change("hardwareRenameIssuer", issuer)
                                surfaceActions.change("hardwareRenameName", name)
                                surfaceActions.change("hardwareRenameConfirmation", "RENAME")
                                complete(onAction("hardwareRenameConfirm"))
                            } finally {
                                pin.fill('\u0000')
                                surfaceActions.change("hardwarePassword", "")
                            }
                        }, onDismiss = onDismiss, errorText = refusal ?: dialog.message.ifEmpty { null },
                        strings = HardwareOathDialogStrings(
                            renameNote = { renameWarning.title },
                            newIssuerField = row("hardwareRenameIssuer")?.title.orEmpty(),
                            newNameField = row("hardwareRenameName")?.title.orEmpty(),
                            renamePasswordField = row("hardwarePassword")?.title.orEmpty(),
                            renameConfirmField = row("hardwareRenameConfirmation")?.title.orEmpty(),
                            renameAction = row("hardwareRenameConfirm")?.title.orEmpty(), cancel = dialog.dismissLabel)
                    ))
                deleteWarning != null -> HardwareAccountConfirmationSurfaceContent(
                    HardwareAccountConfirmationSurface.Delete(
                        inputKey = listOf(dialogKey, "delete", deleteWarning.value, attempt), label = "", busy = busy,
                        onConfirm = { pin ->
                            try {
                                surfaceActions.change("hardwarePassword", pin.concatToString())
                                surfaceActions.change("hardwareDeleteConfirmation", "DELETE")
                                complete(onAction("hardwareDeleteConfirm"))
                            } finally {
                                pin.fill('\u0000')
                                surfaceActions.change("hardwarePassword", "")
                            }
                        }, onDismiss = onDismiss, errorText = refusal ?: dialog.message.ifEmpty { null },
                        strings = HardwareOathDialogStrings(
                            deleteNote = { deleteWarning.title },
                            deletePasswordField = row("hardwarePassword")?.title.orEmpty(),
                            deleteConfirmField = row("hardwareDeleteConfirmation")?.title.orEmpty(),
                            deleteAction = row("hardwareDeleteConfirm")?.title.orEmpty(), cancel = dialog.dismissLabel)
                    ))
                else -> {
                    val accounts = rows.filter { it.key.startsWith("hardwareAccount:") }.mapNotNull { account ->
                        val index = account.key.substringAfter(':').toIntOrNull() ?: return@mapNotNull null
                        val calculate = row("hardwareCalculate:$index") ?: return@mapNotNull null
                        val rename = row("hardwareRenameSelect:$index")
                        val delete = row("hardwareDeleteSelect:$index")
                        HardwareOathAccountAction(index, account.title, account.value != "false",
                            calculate.title, calculate.detail, calculate.enabled,
                            rename?.title.orEmpty(), rename?.enabled == true,
                            delete?.title.orEmpty(), delete?.enabled == true, renameDetail = rename?.detail.orEmpty())
                    }
                    val controls = HardwareOathTransportControls(
                        busy = busy,
                        reads = rows.filter { it.key == "hardwareNFC" || it.key == "hardwareUSB" }.map {
                            HardwareOathReadAction(it.key, it.title, it.enabled)
                        }, accounts = accounts,
                        counterConsentLabel = row("hardwareCounterConsent")?.title.orEmpty(),
                        code = row("hardwareCode")?.value?.ifEmpty { null },
                        copyLabel = row("hardwareCopy")?.title.orEmpty(), copyEnabled = row("hardwareCopy")?.enabled == true,
                        onRead = { transport, pin, consent ->
                            try {
                                surfaceActions.change("hardwarePassword", pin.concatToString())
                                surfaceActions.change("hardwareCounterConsent", consent.toString())
                                complete(onAction(transport))
                            } finally {
                                pin.fill('\u0000'); surfaceActions.change("hardwarePassword", "")
                                surfaceActions.change("hardwareCounterConsent", "false")
                            }
                        },
                        onCalculate = { index, pin, consent ->
                            try {
                                surfaceActions.change("hardwarePassword", pin.concatToString())
                                surfaceActions.change("hardwareCounterConsent", consent.toString())
                                complete(onAction("hardwareCalculate:$index"))
                            } finally {
                                pin.fill('\u0000'); surfaceActions.change("hardwarePassword", "")
                                surfaceActions.change("hardwareCounterConsent", "false")
                            }
                        },
                        onSelectRename = { complete(onAction("hardwareRenameSelect:$it")) },
                        onSelectDelete = { complete(onAction("hardwareDeleteSelect:$it")) },
                        onCopy = { complete(onAction("hardwareCopy")) }, onDismiss = onDismiss,
                        codeLabel = row("hardwareCode")?.title.orEmpty())
                    HardwareSurfaceContent(HardwareSurface.Oath(
                        inputKey = listOf(dialogKey, "reader", attempt), labels = accounts.map { it.label },
                        codes = accounts.map { null }, counters = accounts.map { it.counterBased }, busy = busy,
                        message = refusal ?: if (busy) null else dialog.message.ifEmpty { null },
                        onSubmit = { pin, _ -> pin.fill('\u0000') }, onDismiss = controls::dismiss,
                        transportControls = controls,
                        strings = HardwareOathDialogStrings(title = dialog.title,
                            introNote = listOf(row("hardwareInfo")?.title.orEmpty(), rowDetail("hardwareInfo"))
                                .filter { it.isNotEmpty() }.joinToString("\n\n"),
                            passwordField = row("hardwarePassword")?.title.orEmpty(),
                            waiting = if (busy) dialog.message else "", close = dialog.dismissLabel)
                    ))
                }
            }
        }
        "hardwareSeedCopy" -> {
            val candidates = rows.filter { it.key.startsWith("hardwareSeedSelect:") }
            val selected = row("hardwareSeedSelected")
            HardwareSurfaceContent(HardwareSurface.SeedCopyTransports(
                inputKey = dialogKey, labels = if (selected == null) candidates.map { it.title } else listOf(selected.detail),
                selected = if (selected == null) -1 else 0, busy = dialog.busy,
                message = dialog.message.ifEmpty { null }, selectionNotice = rowDetail("hardwareSeedInfo"),
                requireTouchLabel = row("hardwareSeedTouch")?.title,
                consentLabel = row("hardwareSeedConsent")?.title,
                initialRequireTouch = row("hardwareSeedTouch")?.checked ?: DEFAULT_HARDWARE_COPY_REQUIRE_TOUCH,
                actions = rows.filter { it.key == "hardwareSeedNFC" || it.key == "hardwareSeedUSB" }.map {
                    // Consent is local to the shared form, not the old row toggle. Native effects
                    // still verify and consume explicit one-operation consent before writing.
                    HardwareCopyTransport(it.key, it.title, it.enabled)
                },
                onSelect = { index -> candidates.getOrNull(index)?.takeIf { it.enabled }?.let { onAction(it.key) } },
                onSubmit = { transport, pin, touch, consent ->
                    try {
                        surfaceActions.change("hardwareSeedPassword", pin.concatToString())
                        surfaceActions.change("hardwareSeedTouch", touch.toString())
                        surfaceActions.change("hardwareSeedConsent", consent.toString())
                        onAction(transport)
                    } finally { pin.fill('\u0000') }
                }, onDismiss = onDismiss,
                strings = HardwareCopyStrings(title = dialog.title,
                    chooseNote = row("hardwareSeedInfo")?.title.orEmpty(),
                    empty = row("hardwareSeedEmpty")?.title.orEmpty(),
                    passwordLabel = row("hardwareSeedPassword")?.title.orEmpty(),
                    transportNotice = rowDetail("hardwareSeedInfo"), dismiss = dialog.dismissLabel)
            ))
        }
        "hardwareEnroll" -> HardwareSurfaceContent(HardwareSurface.EnrollmentTransports(
            inputKey = dialogKey, busy = dialog.busy, title = dialog.title,
            primaryWarning = row("hardwareEnrollInfo")?.title.orEmpty(),
            secondaryWarning = rowDetail("hardwareEnrollInfo"),
            pinLabel = row("hardwareFidoPIN")?.title.orEmpty(),
            busyLabel = dialog.message, cancelLabel = dialog.dismissLabel,
            message = if (dialog.busy) null else dialog.message.ifEmpty { null },
            actions = rows.filter { it.key == "hardwareEnrollNFC" || it.key == "hardwareEnrollUSB" }.map {
                HardwareEnrollmentAction(it.key, it.title, it.enabled)
            },
            onSubmit = { transport, pin ->
                try {
                    surfaceActions.change("hardwareFidoPIN", pin.concatToString())
                    onAction(transport)
                } finally { pin.fill('\u0000') }
            }, onDismiss = onDismiss
        ))

        "appearance" -> SettingsSurfaceContent(SettingsSurface.Appearance(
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
        ))
        "about" -> SettingsSurfaceContent(SettingsSurface.About(
            version = rowValue("build").ifEmpty { rowValue("info") },
            onDismiss = onDismiss,
            libraries = libraries,
            onOpenLink = { url -> onAction("link:$url") == null }
        ))
        "autoLock" -> SettingsSurfaceContent(SettingsSurface.AutoLock(
            inputKey = dialogKey,
            currentSeconds = rowValue("seconds").toIntOrNull() ?: 0,
            failed = dialog.message.isNotEmpty(),
            onSave = { seconds, relockBackground ->
                surfaceActions.change("seconds", seconds.toString())
                if (row("relockOnBackground") != null) {
                    surfaceActions.change("relockOnBackground", if (relockBackground) "true" else "false")
                }
                confirm()
            },
            onDismiss = onDismiss,
            relockOnBackground = row("relockOnBackground")?.let { it.value == "true" || it.checked },
            relockOnBackgroundLabel = strings.relockOnBackground,
            strings = autoLockStrings
        ))
        "passwordChange" -> PasswordChangeSurfaceContent(PasswordChangeSurface.Form(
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
        ))
        "biometricEnable" -> SettingsSurfaceContent(SettingsSurface.Biometric(
            inputKey = dialogKey,
            busy = dialog.busy,
            title = dialog.title,
            detail = dialog.sections.firstOrNull()?.title.orEmpty().ifEmpty {
                strings.biometricPasswordNote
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
        ))
        "prefsExportConfirm" -> TransferSurfaceContent(TransferSurface.Preferences(
            inputKey = dialogKey,
            busy = dialog.busy,
            onConfirm = { confirm() },
            onDismiss = onDismiss,
            errorText = dialog.message.ifEmpty { null }
        ))
        "prefsConfirm" -> ImportSurfaceContent(ImportSurface.Preferences(
            busy = dialog.busy,
            count = rowValue("count").toIntOrNull(),
            skipped = rowValue("skipped").toIntOrNull() ?: 0,
            failed = dialog.message.isNotEmpty(),
            platformName = platformName,
            failureText = dialog.message.ifEmpty { null },
            onConfirm = ::confirm,
            onDismiss = onDismiss
        ))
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
        "thunderbirdConfirm" -> ImportSurfaceContent(ImportSurface.Thunderbird(
            title = dialog.title,
            busy = dialog.busy,
            count = rowValue("previewCount").toIntOrNull(),
            failed = dialog.message.isNotEmpty(),
            // A rejected install retains the decoded preview and may be retried; a desktop read
            // failure has no preview and uses the default close-only policy instead.
            retryAllowed = true,
            errorText = dialog.message.ifEmpty { null },
            message = row("info")?.title ?: dialog.message,
            confirmLabel = dialog.confirmLabel,
            dismissLabel = dialog.dismissLabel,
            onConfirm = ::confirm,
            onDismiss = onDismiss
        ))
        "pinEdit" -> EntryActionSurfaceContent(EntryActionSurface.Pin(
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
        ))
        "counterEdit" -> EntryActionSurfaceContent(EntryActionSurface.Number(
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
        ))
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
            EntryActionSurfaceContent(EntryActionSurface.Tags(
                inputKey = dialogKey,
                initialStates = states, busy = dialog.busy,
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
            ))
        }
        "sort" -> {
            val sortRows = rows.filter { it.key.startsWith("sort:") }
            ActionChooserSurfaceContent(ActionChooserSurface(
                fields = sortRows.map { it.title },
                busy = dialog.busy,
                enabledIndices = sortRows.indices.filter { sortRows[it].enabled }.toSet(),
                title = dialog.title,
                cancelLabel = dialog.dismissLabel,
                onSelect = { index ->
                    sortRows.getOrNull(index)?.let { onAction(it.key) }
                },
                onDismiss = onDismiss
            ))
        }
        "cardLayout" -> {
            val current = PortableCardLayout.values().firstOrNull { it.name == rowValue("layout") }
                ?: PortableCardLayout.DEFAULT
            val currentLabelDisplay = PortableLabelDisplay.values().firstOrNull { it.name == rowValue("labelDisplay") }
                ?: PortableLabelDisplay.TRUNCATE
            SettingsSurfaceContent(SettingsSurface.CardDisplay(
                inputKey = dialogKey,
                current = PortableCardDisplaySelection(
                    layout = current, hideIssuer = rowValue("hideIssuer") == "true",
                    showPreviousToken = rowValue("showPreviousToken") != "false",
                    tokenGroupSize = rowValue("tokenGroupSize").toIntOrNull()?.takeIf { it == 0 || it == 2 || it == 3 } ?: 3,
                    showIndividualCountdowns = rowValue("showIndividualTimeouts") != "false",
                    labelDisplay = currentLabelDisplay, showThumbnails = rowValue("showThumbnails") != "false",
                    labelSizeSp = PortableTapMode.normalizeLabelSizeSp(rowValue("labelSizeSp").toIntOrNull() ?: 0),
                    highlightExpiringTokens = rowValue("highlightToken") != "false",
                    tapSingle = PortableTapMode.fromName(rowValue("tapSingle"), PortableTapMode.REVEAL),
                    tapDouble = PortableTapMode.fromName(rowValue("tapDouble"), PortableTapMode.NOTHING),
                    hideGlobalTimeout = rowValue("hideGlobalTimeout") == "true",
                    tapToRevealTimeoutSeconds = PortableTapMode.normalizeRevealTimeoutSeconds(rowValue("tapToRevealTimeoutSeconds").toIntOrNull() ?: 0),
                    thumbnailSizeDp = PortableCardLayout.normalizeThumbnailSizeDp(rowValue("thumbnailSizeDp").toIntOrNull() ?: 0),
                    focusSearchOnStart = rowValue("focusSearchOnStart") == "true"),
                failed = dialog.message.isNotEmpty(), busy = dialog.busy,
                error = dialog.message.ifEmpty { null }, allowDefaultGrouping = false,
                onDismiss = onDismiss,
                onSave = { selection ->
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
            ))
        }

        "usedTokensNotice" -> ConfirmationSurfaceContent(ConfirmationSurface.Hideable(
            inputKey = dialogKey,
            title = dialog.title,
            message = dialog.message,
            dontShowAgainLabel = row("dontShowAgain")?.title ?: strings.dontShowAgain,
            confirmLabel = dialog.confirmLabel.ifEmpty { dialog.dismissLabel.ifEmpty { "OK" } },
            initialHidden = rowValue("dontShowAgain") == "true" || row("dontShowAgain")?.checked == true,
            onHiddenChanged = { hidden ->
                surfaceActions.change("dontShowAgain", if (hidden) "true" else "false")
            },
            onDismiss = {
                if (dialog.showConfirm) confirm() else onDismiss()
            }
        ))
        "passwordImportChoice" -> {
            val count = rowValue("previewCount").toIntOrNull()
            ImportSurfaceContent(ImportSurface.Password(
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
            ))
        }
        "fairEmailExportSelect", "thunderbirdExportSelect" -> {
            val choiceRows = rows.filter { it.key.startsWith("choice:") }
            val initialSelected = choiceRows.indices.filter { choiceRows[it].checked }.toSet()
            CredentialExportSelectionContent(CredentialExportSelection(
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
            ))
        }
        "searchIncludes" -> {
            val choiceRows = rows.filter { it.key.startsWith("choice:") }
            val initialSelected = choiceRows.indices.filter { choiceRows[it].checked }.toSet()
            ConfirmationSurfaceContent(ConfirmationSurface.MultiChoice(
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
            ))
        }
        "backupExportDialog" -> TransferSurfaceContent(TransferSurface.BackupExport(
            inputKey = dialogKey,
            busy = dialog.busy,
            error = dialog.message.ifEmpty { null },
            onSubmit = { first, second ->
                surfaceActions.change("backupPassword", first)
                surfaceActions.change("backupConfirm", second)
                confirm()
            },
            onDismiss = onDismiss
        ))
        "restore" -> {
            val count = rowValue("previewCount").toIntOrNull()
            TransferSurfaceContent(TransferSurface.Restore(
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
            ))
        }
        "fairEmailImport" -> {
            val count = rowValue("previewCount").toIntOrNull()
            ImportSurfaceContent(ImportSurface.Email(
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
            ))
        }
        "sshBossExport" -> {
            val choiceRows = rows.filter { it.key.startsWith("sshBossExportSelect:") }
            TransferSurfaceContent(TransferSurface.SshBoss(
                inputKey = dialogKey,
                choices = choiceRows.map { it.title },
                busy = dialog.busy,
                error = dialog.message.ifEmpty { null },
                onSubmit = { selected, plainText, first, second ->
                    val entryIndices = selected.sorted().mapNotNull { idx ->
                        choiceRows.getOrNull(idx)?.key?.removePrefix("sshBossExportSelect:")
                    }.joinToString(",")
                    surfaceActions.change("sshBossSelectedIndices", entryIndices)
                    surfaceActions.change("sshBossPlain", if (plainText) "true" else "false")
                    surfaceActions.change("sshBossExportPassword", first)
                    surfaceActions.change("sshBossExportConfirm", second)
                    confirm()
                },
                onDismiss = onDismiss
            ))
        }
        "sshBossImport" -> {
            val choiceRows = rows.filter { it.key.startsWith("sshBossSelect:") }
            val count = choiceRows.size.takeIf { it > 0 }
            val keySelected = rowDetail("sshBossKey") == "Key selected"
            ImportSurfaceContent(ImportSurface.SshBoss(
                inputKey = dialogKey,
                busy = dialog.busy,
                count = count,
                failed = dialog.message.isNotEmpty(),
                keySelected = keySelected,
                onChooseKey = { onAction("sshBossKey") },
                onClearKey = { onAction("sshBossClearKey") },
                onRead = { password ->
                    surfaceActions.change("sshBossPassword", password)
                    onAction("sshBossRead")
                },
                onConfirm = { selected ->
                    surfaceActions.change("sshBossImportSelected", selected.sorted().joinToString(","))
                    confirm()
                },
                onDismiss = onDismiss,
                choices = choiceRows.map { it.title },
                secretLabel = strings.backupPasswordOrKey,
                allowKeyFileSelection = true
            ))
        }
        "uriImport" -> {
            val collecting = rowValue("collecting") == "true"
            val imageBusy = rowValue("imageBusy") == "true"
            val imageReady = rowValue("imageReady") == "true"
            val imageFailed = rowValue("imageFailed") == "true"
            val cameraSupported = rowValue("cameraSupported") == "true"
            UriImportFlowContent(ImportSurface.Uri(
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
            ))
        }
        "qr", "qrFromEdit" -> {
            val matrixSize = rowValue("matrixSize").toIntOrNull() ?: 0
            val matrixBits = rowValue("matrixBits")
            EntryActionSurfaceContent(EntryActionSurface.QrMatrix(
                title = dialog.title, matrixSize = matrixSize, matrixBits = matrixBits,
                confirmLabel = dialog.confirmLabel, onDismiss = onDismiss,
                unavailableMessage = (listOf(dialog.message) + rows.filter {
                    it.kind == PortableRow.KIND_INFO && it.key !in setOf("matrixSize", "matrixBits")
                }.map { it.title }).filter { it.isNotEmpty() }.joinToString("\n")))
        }

        "archiveExport" -> {
            val archiveRows = rows.filter { it.key.startsWith("archiveExportSelect:") }
            TransferSurfaceContent(TransferSurface.Archive(
                labels = archiveRows.map { it.title },
                onSelect = { index ->
                    archiveRows.getOrNull(index)?.let { onAction(it.key) }
                },
                onDismiss = onDismiss
            ))
        }
        "passwordExport" -> {
            val groupRows = rows.filter { it.key.startsWith("pwGroup:") }
            TransferSurfaceContent(TransferSurface.Password(
                groups = groupRows.map { it.title },
                foreign = rowValue("foreign").toIntOrNull() ?: 0,
                archives = rowValue("archives").toIntOrNull() ?: 0,
                onSelect = { index ->
                    groupRows.getOrNull(index)?.let { onAction(it.key) }
                },
                onDismiss = onDismiss
            ))
        }
        "thumbnailEdit" -> {
            val names = rowValue("catalog").split(",").map { it.trim() }.filter { it.isNotEmpty() }
            EntryActionSurfaceContent(EntryActionSurface.Artwork(
                title = dialog.title,
                selected = rowValue("selected"),
                catalogNames = names,
                artwork = artwork,
                busy = dialog.busy,
                message = dialog.message,
                unchangedLabel = rowValue("unchangedLabel").ifEmpty { strings.resetArtwork },
                onSelect = { chosen ->
                    surfaceActions.change("thumbnail", chosen)
                    confirm()
                },
                onDismiss = onDismiss
            ))
        }
        "storageLocation" -> SettingsSurfaceContent(SettingsSurface.Storage(
            directory = rowValue("directory"),
            filenames = rows.filter { it.key.startsWith("file:") }.map { it.title },
            onDismiss = onDismiss,
            title = dialog.title,
            guidance = listOf(
                strings.storageGuidance,
                strings.storageDetail
            ),
            strings = storageLocationStrings
        ))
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
            EmailEditorSurfaceContent(EmailEditorSurface.Account(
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
            ))
        }
        "emailPasswordEdit" -> {
            val count = (rowValue("identityCount").toIntOrNull() ?: 1).coerceAtLeast(1)
            EmailEditorSurfaceContent(EmailEditorSurface.Credentials(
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
            ))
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
            EmailEditorSurfaceContent(EmailEditorSurface.Connections(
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
            ))
        }
        "emailEditor" -> EntryEditorSurfaceContent(EntryEditorSurface.Email(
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
            onSwitchToManual = { onAction("switchToManualEditor") },
            onSwitchToPassword = { onAction("switchToPasswordEditor") },
            onSwitchToUriImport = { onAction("switchToUriImport") },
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
        ))
        "passwordCreate" -> EntryEditorSurfaceContent(EntryEditorSurface.Password(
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
        ))
        "editor" -> {
            // The mode is a row the contract sets, not a title this host would have to recognise.
            val editingEntry = rowValue(VaultOperationSurfaces.editingKey) == "true"
            EntryEditorSurfaceContent(EntryEditorSurface.Manual(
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
                onSwitchToPassword = { onAction("switchToPasswordEditor") },
                onSwitchToEmail = { onAction("switchToEmailEditor") },
                onSwitchToUriImport = { onAction("switchToUriImport") },
                thumbnailNames = rowValue("thumbnailCatalog").split(",").filter { it.isNotEmpty() },
                artwork = artwork,
                onShowQrCode = if (rowValue("canShowQr") == "true") {
                    { onAction("qrFromEdit") }
                } else {
                    null
                },
                onManageTags = { onAction("tags") },
                onViewDetails = { onAction("details") },
                onDelete = { onAction("delete") },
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
            ))
            if (rowValue("showingQr") == "true") {
                val qrSize = rowValue("qrMatrixSize").toIntOrNull() ?: 0
                val qrBits = rowValue("qrMatrixBits")
                EntryActionSurfaceContent(EntryActionSurface.QrMatrix(
                    title = manualEntryStrings.qrTitle, matrixSize = qrSize, matrixBits = qrBits,
                    confirmLabel = manualEntryStrings.close,
                    onDismiss = { onAction("closeQrFromEdit") }))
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
                EntryEditorSurfaceContent(EntryEditorSurface.Password(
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
                    onViewDetails = { onAction("details") },
                    onExportArchive = { onAction("exportArchive") },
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
                ))
            }
            dialog.key.startsWith("details:") && rows.any { it.key.startsWith("emailDetail:") || it.key.startsWith("toggleEmailSecrets:") } -> {
                val entryIdx = dialog.key.removePrefix("details:")
                // The rows the email surface supplies are the whole list: no build shows a tags row here, and
                // the "info:Tags" key this used to look for is emitted by nothing.
                val detailRows = rows.filter { it.key.startsWith("emailDetail:") }
                    .map { detail -> PortableDetailRow(label = detail.title, value = detail.value) }
                val toggleRow = rows.firstOrNull { it.key.startsWith("toggleEmailSecrets:") }
                EmailEditorSurfaceContent(EmailEditorSurface.Details(
                    rows = detailRows, busy = dialog.busy,
                    secretsVisible = toggleRow?.checked == true,
                    onToggleSecrets = toggleRow?.takeIf { it.enabled }?.let { toggle -> { onAction(toggle.key); Unit } },
                    onEditSettings = { onAction("editEmailSettings:$entryIdx") },
                    onEditPasswords = { onAction("editEmailPasswords:$entryIdx") },
                    onDismiss = onDismiss,
                    strings = emailDetailsStrings
                ))
            }
            (dialog.key.startsWith("more:") || dialog.key.startsWith("copySelect:")) && rows.isNotEmpty() -> ActionChooserSurfaceContent(ActionChooserSurface(
                fields = rows.map { it.title },
                busy = dialog.busy,
                enabledIndices = rows.indices.filter { rows[it].enabled }.toSet(),
                title = dialog.title,
                cancelLabel = dialog.dismissLabel,
                onSelect = { index ->
                    rows.getOrNull(index)?.let { onAction(it.key) }
                },
                onDismiss = onDismiss
            ))
            dialog.key.startsWith("details:") && rows.isNotEmpty() -> {
                val infoLines = rows.filter { it.kind == PortableRow.KIND_INFO }.map { row ->
                    if (row.value.isNotEmpty()) "${row.title}: ${row.value}" else row.title
                }
                val actionRows = rows.filter { it.kind != PortableRow.KIND_INFO && it.enabled }
                EntryActionSurfaceContent(EntryActionSurface.Details(
                    title = dialog.title,
                    body = infoLines.joinToString("\n"), busy = dialog.busy,
                    confirmLabel = dialog.dismissLabel,
                    actions = actionRows.map { row ->
                        if (row.detail.isNotEmpty()) "${row.title} (${row.detail})" else row.title
                    },
                    onAction = { index ->
                        actionRows.getOrNull(index)?.let { onAction(it.key) }
                    },
                    onDismiss = onDismiss
                ))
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
