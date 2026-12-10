package com.fairuniversal.offlineotp.desktop.compose

import com.fairuniversal.offlineotp.desktop.control.DesktopPasswordChange
import com.fairuniversal.offlineotp.desktop.control.DesktopPasswordChangeFlow
import com.fairuniversal.offlineotp.ui.vault.PasswordChangeDialog
import com.fairuniversal.offlineotp.desktop.storage.DesktopStorageLocation
import com.fairuniversal.offlineotp.ui.vault.StorageLocationDialog
import com.fairuniversal.offlineotp.desktop.control.DesktopHardwareUnlock
import com.fairuniversal.offlineotp.ui.unlock.HardwareUnlockDialog
import com.fairuniversal.offlineotp.desktop.control.DesktopHardwareEnrollment
import com.fairuniversal.offlineotp.ui.unlock.HardwareEnrollmentDialog
import com.fairuniversal.offlineotp.desktop.control.DesktopEntryTransaction
import com.fairuniversal.offlineotp.desktop.control.DesktopHardwareRemoval
import com.fairuniversal.offlineotp.desktop.control.DesktopHardwareCopy
import com.fairuniversal.offlineotp.ui.vault.DEFAULT_HARDWARE_COPY_REQUIRE_TOUCH
import com.fairuniversal.offlineotp.ui.vault.HardwareCopyDialog
import com.fairuniversal.offlineotp.desktop.control.DesktopHardwareOath
import com.fairuniversal.offlineotp.desktop.control.HardwareKeyManager
import com.fairuniversal.offlineotp.desktop.hardware.PcscHardwareDiscovery
import com.fairuniversal.offlineotp.desktop.storage.DesktopHardwareUnlockStore
import com.fairuniversal.offlineotp.ui.vault.HardwareOathDialog
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import com.fairuniversal.offlineotp.desktop.control.DesktopQrImageRead
import com.fairuniversal.offlineotp.desktop.control.DesktopEmailDetails
import com.fairuniversal.offlineotp.ui.vault.EmailDetailsDialog
import com.fairuniversal.offlineotp.desktop.control.DesktopPreferencesImport
import com.fairuniversal.offlineotp.ui.vault.PreferencesImportDialog
import com.fairuniversal.offlineotp.Utilities.Constants
import com.fairuniversal.offlineotp.Utilities.PreferencesExport
import com.fairuniversal.offlineotp.desktop.control.DesktopArchiveExport
import com.fairuniversal.offlineotp.ui.vault.ArchiveExportDialog
import com.fairuniversal.offlineotp.desktop.control.DesktopPasswordExport
import com.fairuniversal.offlineotp.ui.vault.PasswordExportDialog
import com.fairuniversal.offlineotp.desktop.control.DesktopEmailExport
import com.fairuniversal.offlineotp.desktop.control.DesktopPreferencesExport
import com.fairuniversal.offlineotp.desktop.control.DesktopLinScpImport
import com.fairuniversal.offlineotp.ui.vault.LinScpImportDialog
import com.fairuniversal.offlineotp.ui.vault.deleteConfirmationMessage
import com.fairuniversal.offlineotp.desktop.control.DesktopEmailImport
import com.fairuniversal.offlineotp.desktop.control.DesktopThunderbirdImport
import com.fairuniversal.offlineotp.desktop.control.DesktopThunderbirdExport
import com.fairuniversal.offlineotp.desktop.control.DesktopEntryActions
import com.fairuniversal.offlineotp.ui.vault.EmailImportDialog
import com.fairuniversal.offlineotp.ui.vault.MultiChoiceSelectionDialog
import com.fairuniversal.offlineotp.ui.vault.EntryDetailsDialog
import com.fairuniversal.offlineotp.ui.vault.QrCodeDialog
import com.fairuniversal.offlineotp.ui.vault.TagsDialog
import com.fairuniversal.offlineotp.ui.vault.ThumbnailPickerDialog
import com.fairuniversal.offlineotp.ui.vault.EntryCounterDialog
import com.fairuniversal.offlineotp.Utilities.InputPolicy
import com.fairuniversal.offlineotp.Utilities.PasswordCsvExport
import com.fairuniversal.offlineotp.Utilities.ThumbnailCatalog
import com.fairuniversal.offlineotp.desktop.control.DesktopPasswordImport
import com.fairuniversal.offlineotp.ui.vault.PasswordImportDialog
import com.fairuniversal.offlineotp.desktop.control.DesktopUriImport
import com.fairuniversal.offlineotp.ui.vault.UriImportDialog
import com.fairuniversal.offlineotp.desktop.control.BackupCoordinator
import com.fairuniversal.offlineotp.desktop.control.DesktopEncryptedRestore
import com.fairuniversal.offlineotp.ui.vault.EncryptedRestoreDialog
import com.fairuniversal.offlineotp.desktop.control.DesktopLinScpExport
import com.fairuniversal.offlineotp.desktop.control.DesktopEncryptedExport
import com.fairuniversal.offlineotp.ui.vault.EncryptedExportDialog
import com.fairuniversal.offlineotp.desktop.control.DesktopLayoutSettings
import com.fairuniversal.offlineotp.ui.vault.CardLayoutDialog
import com.fairuniversal.offlineotp.ui.vault.VaultAppearance
import com.fairuniversal.offlineotp.desktop.control.DesktopAutoLockSettings
import com.fairuniversal.offlineotp.ui.vault.AutoLockDialog
import com.fairuniversal.offlineotp.desktop.control.DesktopSessionLifetime
import com.fairuniversal.offlineotp.Utilities.BoundedInputReader
import com.fairuniversal.offlineotp.Utilities.EncryptedBackupCodec
import com.fairuniversal.offlineotp.Database.VaultJson
import com.fairuniversal.offlineotp.ui.unlock.NewVaultRestoreDialog
import com.fairuniversal.offlineotp.desktop.control.DesktopEntryCreation
import com.fairuniversal.offlineotp.desktop.control.DesktopEntryEditing
import com.fairuniversal.offlineotp.desktop.control.EntryEditor
import com.fairuniversal.offlineotp.desktop.control.DesktopUnlockOperation
import com.fairuniversal.offlineotp.desktop.control.DesktopEntryMove
import com.fairuniversal.offlineotp.desktop.control.DesktopEntryCopy
import com.fairuniversal.offlineotp.Utilities.ExpiringClipboard
import com.fairuniversal.offlineotp.ui.vault.EntryCopyDialog
import com.fairuniversal.offlineotp.ui.vault.EntryConfirmationDialog
import com.fairuniversal.offlineotp.ui.vault.HideableDialog
import com.fairuniversal.offlineotp.ui.vault.VaultEntryKind
import com.fairuniversal.offlineotp.ui.vault.AppearanceDialog
import com.fairuniversal.offlineotp.ui.vault.EmailSettingsDialog
import com.fairuniversal.offlineotp.ui.vault.EmailPasswordDialog
import com.fairuniversal.offlineotp.ui.vault.PasswordEntryDialog
import com.fairuniversal.offlineotp.ui.vault.EntryCreationMode
import com.fairuniversal.offlineotp.ui.vault.ManualEntryDialog
import com.fairuniversal.offlineotp.ui.vault.ManualEntryInput
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import androidx.compose.ui.unit.dp
import com.fairuniversal.offlineotp.desktop.ui.IssuerIcons
import com.fairuniversal.offlineotp.ui.vault.VaultArtwork
import androidx.compose.ui.window.ApplicationScope
import androidx.compose.ui.window.Window
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.toComposeImageBitmap
import javax.imageio.ImageIO
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState

import com.fairuniversal.offlineotp.View.EntryListPresentation
import com.fairuniversal.offlineotp.desktop.control.DesktopVaultState
import com.fairuniversal.offlineotp.desktop.control.VaultController
import com.fairuniversal.offlineotp.desktop.storage.DesktopStorage
import com.fairuniversal.offlineotp.ui.theme.ForestTheme
import com.fairuniversal.offlineotp.ui.unlock.SetupWizardState
import com.fairuniversal.offlineotp.ui.unlock.SharedSetupWizardScreen
import com.fairuniversal.offlineotp.ui.unlock.UnlockScreen
import com.fairuniversal.offlineotp.ui.vault.VaultDialogs
import com.fairuniversal.offlineotp.ui.vault.VaultDialogKind
import com.fairuniversal.offlineotp.ui.vault.VaultEntryDialog
import com.fairuniversal.offlineotp.ui.vault.VaultClock
import com.fairuniversal.offlineotp.ui.vault.VaultPresenter
import com.fairuniversal.offlineotp.ui.vault.VaultFilter
import com.fairuniversal.offlineotp.ui.vault.VaultFilterCombination
import com.fairuniversal.offlineotp.ui.vault.VaultProjection
import com.fairuniversal.offlineotp.ui.vault.VaultScreen
import com.fairuniversal.offlineotp.ui.vault.VaultSecondaryPage
import com.fairuniversal.offlineotp.ui.vault.VaultSecondaryScreen
import com.fairuniversal.offlineotp.ui.vault.rememberNowMillis

import java.util.concurrent.Executors
import java.awt.EventQueue
import java.awt.Toolkit
import java.awt.AWTEvent
import java.awt.Component
import java.awt.event.AWTEventListener
import com.fairuniversal.offlineotp.ui.portable.VaultSentences

/**
 * Compose Desktop entry point: the shared `:ui` screen over the existing portable vault.
 *
 * This is the default desktop host; the Swing UI has been removed. It renders the frame the shared
 * [VaultPresenter] builds and adds only artwork and platform wiring; every card decision (code,
 * copy, password edit, move affordances) is a value on that frame. Widgets come from `:ui`, and
 * unlocking/saving go through the same [VaultController] and [DesktopVaultState] shared engine,
 * preserving the existing vault format.
 *
 * Capability differences and outstanding parity work are recorded in
 * docs/cross-platform-parity-audit-2026-11-20.md. Camera capture uses an optional local FFmpeg
 * adapter. Shared email identity editing and
 * entry actions are wired.
 * Unsupported actions remain capability-gated rather than exposed as no-op controls.
 */
fun main() {
    val directory = DesktopStorage.defaultDirectory()
    val controller = try {
        VaultController(DesktopStorage.open(directory))
    } catch (error: Exception) {
        // No log line, and no Swing (the desktop-compose module is Swing-free by guard): a plain
        // AWT dialog when a graphics environment exists, non-zero exit either way.
        showStartupFailure("OfflineOTP could not open its vault directory: ${error.message ?: error.javaClass.simpleName}")
        System.exit(1)
        return
    }
    application {
        // Resolve the shared theme's appearance before the window mounts so the very first frame is
        // painted from the stored setting. The desktop stores `ui_theme` (`system`, `light`, `dark`,
        // `black`); the value resolves through the shared `forestAppearanceFrom` — the same mapping
        // the iPhone applies — so `system` follows the OS via `isSystemInDarkTheme` like every build.
        com.fairuniversal.offlineotp.ui.theme.ForestThemeState.select(
            com.fairuniversal.offlineotp.ui.theme.forestAppearanceFrom(controller.savedTheme())
        )
        com.fairuniversal.offlineotp.ui.theme.ForestThemeState.selectBlackInAuto(controller.savedThemeBlackAuto())
        ComposeVaultApp(controller, DesktopStorageLocation(directory))
    }
}

/**
 * The desktop's wording: the shared Compose roster in the OS language, falling back to the English
 * defaults exactly as a locale without a resource falls back on the phone. [DesktopStrings] is the one
 * place the wording resolves, so the wording has one home and the OS locale is read once.
 */
private val passwordExportStrings = DesktopStrings.passwordExport
private val backupStrings = DesktopStrings.backup

/** The rest of the shared dialogue wording; none of it is translated anywhere in the app today. */
private val emailDetailsStrings = DesktopStrings.emailDetails
private val autoLockStrings = DesktopStrings.autoLock
private val hardwareCopyStrings = DesktopStrings.hardwareCopy
private val storageLocationStrings = DesktopStrings.storageLocation
private val hardwareUnlockStrings = DesktopStrings.hardwareUnlock

@Composable
private fun ApplicationScope.ComposeVaultApp(controller: VaultController, location: DesktopStorageLocation) {
    var showAbout by remember { mutableStateOf(false) }
    val buildVersion = remember {
        object {}.javaClass.getResourceAsStream("/offlineotp-build-version.txt")
            ?.bufferedReader(Charsets.UTF_8)?.use { it.readText().trim() } ?: VaultSentences.preferences.buildUnavailable
    }
    var session by remember { mutableStateOf<DesktopVaultState?>(null) }
    var closing by remember { mutableStateOf(false) }
    var writePendingNotice by remember { mutableStateOf(false) }
    fun storageAvailable(): Boolean {
        if (!controller.persistenceBusy) return true
        writePendingNotice = true
        return false
    }
    var enrollment by remember { mutableStateOf<DesktopHardwareEnrollment?>(null) }
    var enrollmentActive by remember { mutableStateOf<(() -> Boolean)?>(null) }
    var rekeyRevision by remember { mutableStateOf(0) }
    val rekeyWorker = remember(controller) { Executors.newSingleThreadExecutor { task -> Thread(task, "OfflineOTP rekey") } }
    val rekey = remember(controller) { DesktopPasswordChangeFlow(rekeyWorker,
        { task -> EventQueue.invokeLater(task) }, controller::changePassword, { rekeyRevision++ }) }
    DisposableEffect(rekey) { onDispose { enrollment?.close(); rekey.close(); rekeyWorker.shutdown() } }


    Window(
        onCloseRequest = {
            if (storageAvailable() && rekey.canCloseWindow && enrollment?.busy != true) {
                closing = true
                enrollment?.close()
                rekey.close()
                session?.lock()
                session = null
                exitApplication()
            }
        },
        title = "OfflineOTP",
        icon = remember {
            BitmapPainter(checkNotNull(ImageIO.read(checkNotNull(
                DesktopVaultState::class.java.getResource("/offlineotp.png")
            ) { "Missing bundled application icon" })) { "Invalid bundled application icon" }.toComposeImageBitmap())
        },
        state = rememberWindowState(width = 520.dp, height = 820.dp)
    ) {
        ForestTheme {
            com.fairuniversal.offlineotp.ui.vault.AboutNavigation(onAbout = { showAbout = true }) {
                if (showAbout) com.fairuniversal.offlineotp.ui.vault.AboutDialog(
                    version = buildVersion, onDismiss = { showAbout = false },
                    libraries = com.fairuniversal.offlineotp.ui.vault.AboutLibraries.desktop, onOpenLink = { url ->
                        // Only a link the catalog itself declares may leave the app. Nothing opens on load.
                        com.fairuniversal.offlineotp.ui.vault.AboutLinkTrust.isKnownLink(url) && runCatching {
                            check(java.awt.Desktop.isDesktopSupported())
                            val desktop = java.awt.Desktop.getDesktop()
                            check(desktop.isSupported(java.awt.Desktop.Action.BROWSE))
                            desktop.browse(java.net.URI(url))
                        }.isSuccess
                    })
                @Suppress("UNUSED_VARIABLE") val observedRekeyRevision = rekeyRevision
                val vault = session
                if (vault == null && rekey.canUnlock && enrollment == null) {
                    DesktopUnlockContent(controller, location, window, ::storageAvailable) { loaded ->
                        if (closing || !storageAvailable()) DesktopUnlockOperation.discard(loaded)
                        else session = DesktopVaultState(loaded.key).apply { load(loaded.entries) }
                    }
                } else if (vault != null) {
                    VaultContent(
                        controller = controller,
                        vault = vault,
                        window = window, location = location,
                        onChangePassword = { active, lock -> if (storageAvailable() && enrollment == null) rekey.open(vault, active, lock); Unit },
                        onEnrollHardware = { active, lock, hardwareWorker ->
                            if (storageAvailable() && enrollment == null && rekey.operation == null && active()) {
                                enrollmentActive = active
                                enrollment = DesktopHardwareEnrollment(vault, hardwareWorker, { task -> EventQueue.invokeLater(task) }, lock,
                                    enroll = { pin, key, token ->
                                        val manager = HardwareKeyManager(PcscHardwareDiscovery(), DesktopHardwareUnlockStore(java.io.File(location.dataDirectory)))
                                        try { manager.enroll(pin, key, token) } finally { manager.close() }
                                    }, changed = { rekeyRevision++ })
                            }
                        },
                        onLock = {
                            vault.lock()
                            session = null
                            rekey.sessionLocked()
                            if (enrollment?.status == DesktopHardwareEnrollment.Status.INPUT) {
                                enrollment?.close(); enrollment = null; enrollmentActive = null
                            }
                        },
                        onOpenAbout = { showAbout = true }
                    )
                }
                enrollment?.let { owner ->
                    HardwareEnrollmentDialog(inputKey = owner, busy = owner.busy,
                        result = when (owner.status) {
                            DesktopHardwareEnrollment.Status.ENROLLED -> VaultSentences.hardware.enrollDone
                            DesktopHardwareEnrollment.Status.FAILED -> VaultSentences.hardware.enrollUncertain
                            else -> null
                        }, onSubmit = { pin ->
                            if (enrollment === owner && !closing && storageAvailable()) owner.submit(pin) { enrollmentActive?.invoke() == true }
                            else pin.fill(' ')
                        }, onDismiss = {
                            if (enrollment === owner && !owner.busy) { owner.close(); enrollment = null; enrollmentActive = null }
                        })
                }
                if (writePendingNotice) EntryConfirmationDialog(
                    title = "Vault write pending",
                    message = "Wait for the current vault write and its result to finish, then try again. Closing or unlocking now could conflict with that write. If a write cannot finish, do not force quit unless you accept possible recovery work; keep your backup.",
                    confirmLabel = "OK", dismissLabel = "Dismiss", onConfirm = { writePendingNotice = false },
                    onDismiss = { writePendingNotice = false })
                rekey.operation?.let { owner ->
                    PasswordChangeDialog(inputKey = owner, maxFieldChars = com.fairuniversal.offlineotp.Utilities.InputPolicy.MAX_TEXT_CHARS, busy = owner.status == DesktopPasswordChange.Status.WORKING,
                        invalid = owner.status == DesktopPasswordChange.Status.INVALID_INPUT,
                        result = when (owner.status) {
                            DesktopPasswordChange.Status.CHANGED -> "Password changed. Unlock with your new password."
                            DesktopPasswordChange.Status.FAILED -> "Password change did not report success. The vault remains locked. Try your current password, then the new password if necessary. Preserve the vault files if neither works; do not create a replacement vault."
                            else -> null
                        }, onSubmit = { current, next, confirmation ->
                            if (storageAvailable()) rekey.submit(owner, current, next, confirmation)
                        },
                        onDismiss = { rekey.dismiss(owner) })
                }
            }
        }
    }
}

/** Each locked screen gets a fresh operation; disposed-screen callbacks are terminal. */
@Composable
private fun DesktopUnlockContent(controller: VaultController, location: DesktopStorageLocation, window: java.awt.Window, storageAvailable: () -> Boolean, onLoaded: (VaultController.Session.Loaded) -> Unit) {
    val hardwareEnrolled = remember(controller, location.dataDirectory) {
        try {
            DesktopHardwareUnlockStore(java.io.File(location.dataDirectory)).readEnvelope()?.let {
                it.fill(0)
                true
            } ?: false
        } catch (_: Exception) { false }
    }
    var hardwareDialog by remember { mutableStateOf(false) }
    var failure by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var restoreOpen by remember { mutableStateOf(false) }
    var restoreBusy by remember { mutableStateOf(false) }
    var restoreError by remember { mutableStateOf<String?>(null) }
    var restoreFile by remember { mutableStateOf<java.io.File?>(null) }
    val restoreActive = remember { java.util.concurrent.atomic.AtomicBoolean(true) }
    val worker = remember(controller) {
        Executors.newSingleThreadExecutor { task -> Thread(task, "OfflineOTP unlock").apply { isDaemon = true } }
    }
    val operation = remember(controller) {
        DesktopUnlockOperation(worker, { task -> EventQueue.invokeLater(task) },
            unlock = { password ->
                if (controller.isInitialized()) controller.openVault(password) else controller.createVault(password)
            },
            onBusy = { busy = it },
            onResult = { result -> when (result) {
                is VaultController.Session.Loaded -> onLoaded(result)
                is VaultController.Session.Error -> failure = failureText(result.failure)
            } })
    }
    val hardwareUnlock = remember(controller) { DesktopHardwareUnlock(worker, { task -> EventQueue.invokeLater(task) },
        recover = { pin, token ->
            val manager = HardwareKeyManager(PcscHardwareDiscovery(), DesktopHardwareUnlockStore(java.io.File(location.dataDirectory)))
            try { manager.unlockWithKey(pin, token) } finally { manager.close() }
        }, open = controller::unlockWithKey, onBusy = { busy = it }, onResult = { result ->
            when (result) {
                is VaultController.Session.Loaded -> onLoaded(result)
                is VaultController.Session.Error -> failure = "Hardware unlock failed. Check the enrolled key, FIDO PIN, connection and touch. A missing, invalid or outdated enrollment also requires password unlock."
            }
        }) }
    DisposableEffect(operation) {
        onDispose { restoreActive.set(false); hardwareUnlock.close(); operation.close(); worker.shutdown() }
    }
    // First run is the shared wizard — the same steps, gate and wording Android and the iPhone
    // mount. Until now this build drew its own one-screen "create a vault" form, which is how the
    // Android flow and the desktop flow came to disagree about what first run even is.
    // No host-supplied validator: the shared default enforces the full credential baseline
    // (minimum 8, UTF-16 well-formed, confirmation match) on every build, not just Android.
    val setup = remember(controller) { SetupWizardState() }
    LaunchedEffect(busy, restoreBusy, hardwareDialog, failure, restoreError) {
        setup.render(busy = busy || restoreBusy || hardwareDialog, completed = false)
        setup.renderRestore(restoring = busy || restoreBusy || hardwareDialog,
            notice = if (busy || restoreBusy || hardwareDialog) "" else (failure ?: restoreError ?: ""))
    }
    if (!controller.isInitialized()) SharedSetupWizardScreen(
        state = setup,
        onCreate = { password, _ ->
            if (!busy && !hardwareDialog && storageAvailable()) {
                failure = null
                operation.submit(password)
            }
        },
        onRestore = {
            if (!busy && !restoreBusy && storageAvailable()) {
                restoreError = null; restoreFile = null; restoreOpen = true
            }
        },
        onFinish = {})
    else UnlockScreen(
        strings = DesktopStrings.vault,
        error = if (hardwareDialog) null else failure,
        busy = busy || hardwareDialog,
        onHardwareUnlock = if (hardwareEnrolled) ({ if (!busy && storageAvailable()) { failure = null; hardwareDialog = true } }) else null,
        onSubmit = { password -> if (!busy && !hardwareDialog && storageAvailable()) { failure = null; operation.submit(password) }; Unit }
    )
    if (restoreOpen) NewVaultRestoreDialog(
        backupName = restoreFile?.name,
        busy = restoreBusy,
        error = restoreError,
        onChooseBackup = {
            try { restoreFile = DesktopSavePicker.openEncryptedBackup(window) }
            catch (_: Exception) { restoreError = "The backup file could not be selected." }
        },
        onRestore = { _, _, _ -> },
        // The wizard still holds the password the user just typed; do not make them type it twice.
        knownNewPassword = setup.passwordSnapshot(),
        onRestoreSelected = { backupPassword, newPassword, confirmation, format ->
            val source = restoreFile
            if (source == null || !storageAvailable() || controller.isInitialized()) {
                restoreError = "Select a backup in an empty vault folder and try again."
            } else if (newPassword != confirmation) {
                restoreError = VaultSentences.controller.newVaultPasswordsDiffer
            } else {
                restoreBusy = true; restoreError = null
                try {
                    worker.execute {
                        var imported: ArrayList<com.fairuniversal.offlineotp.Database.Entry>? = null
                        val workflow = com.fairuniversal.offlineotp.domain.RestoreWorkflow()
                        val ticket = workflow.start(0, true)
                        val result = try {
                            val bytes = source.inputStream().use {
                                BoundedInputReader.read(it, BoundedInputReader.MAX_DOCUMENT_BYTES)
                            }
                            val document = try { EncryptedBackupCodec.openSelected(backupPassword, bytes, format) }
                                finally { bytes.fill(0) }
                            imported = VaultJson.stringToEntries(document)
                            check(workflow.decoded(ticket, 0, restoreActive.get(), imported!!.size, imported!!.toHashSet().size == imported!!.size))
                            // The setup Restore button is explicit consent for this source/new destination.
                            check(workflow.confirm(ticket, 0, restoreActive.get(), true))
                            check(restoreActive.get()) { "Restore request expired" }
                            check(workflow.beginInstall(ticket, 0, restoreActive.get() && !controller.isInitialized(), imported!!.size))
                            controller.createVault(newPassword, imported!!).also { workflow.installed(ticket, it is VaultController.Session.Loaded) }
                        } catch (_: Exception) { null }
                        finally { workflow.cancel(); imported?.forEach { it.destroy() }; imported?.clear() }
                        EventQueue.invokeLater {
                            if (!restoreActive.get()) {
                                if (result is VaultController.Session.Loaded) DesktopUnlockOperation.discard(result)
                            } else {
                                restoreBusy = false
                                when (result) {
                                    is VaultController.Session.Loaded -> {
                                        restoreOpen = false; restoreFile = null
                                        onLoaded(result)
                                    }
                                    else -> restoreError = "The backup password was incorrect, the backup was unreadable, or the new vault could not be created. Nothing was restored."
                                }
                            }
                        }
                    }
                } catch (_: Exception) {
                    restoreBusy = false; restoreError = "The restore could not be started."
                }
            }
        },
        onDismiss = { if (!restoreBusy) { restoreOpen = false; restoreFile = null; restoreError = null } }
    )
    if (hardwareDialog) HardwareUnlockDialog(busy = busy, error = failure,
        onSubmit = { pin -> if (!busy && storageAvailable()) { failure = null; hardwareUnlock.submit(pin) } else pin.fill(' ') },
        onDismiss = { if (!busy) { hardwareDialog = false; failure = null } },
        onCancel = {
            // Abandoning a wait the key may never answer is what the phone's busy dialog and the iOS
            // transport dialog both allow; anything the worker still recovers is discarded there.
            if (hardwareUnlock.cancel()) { hardwareDialog = false; failure = null }
        },
        strings = hardwareUnlockStrings)
}

@Composable
private fun VaultContent(controller: VaultController, vault: DesktopVaultState, window: java.awt.Window, location: DesktopStorageLocation, onEnrollHardware: (() -> Boolean, () -> Unit, java.util.concurrent.Executor) -> Unit, onChangePassword: (() -> Boolean, () -> Unit) -> Unit, onLock: () -> Unit, onOpenAbout: () -> Unit = {}) {
    val strings = DesktopStrings.vault
    fun reconciledSelectedTags(rule: Constants.TagFunctionality = controller.savedTagFunctionality()): List<String> {
        val available = vault.entries().flatMapTo(LinkedHashSet()) { it.getTags() }
        val stored = controller.savedSelectedTags().filter { it in available }
        return if (rule == Constants.TagFunctionality.SINGLE && stored.size > 1) stored.take(1) else stored
    }
    val initialFilter = remember(vault) {
        val rule = controller.savedTagFunctionality()
        VaultFilter(
            searchIncludes = controller.savedSearchIncludes(),
            selectedTags = reconciledSelectedTags(rule),
            untaggedSelected = controller.savedUntaggedSelected(),
            sortMode = controller.savedSortMode(),
            category = EntryListPresentation.Category.OTP,
            tagFunctionality = rule,
            // The desktop client has always let a search and a tag selection narrow the list
            // together; the projection carries that policy as a value.
            combination = VaultFilterCombination.SEARCH_AND_TAGS
        )
    }
    var revision by remember(vault) { mutableStateOf(0) }
    val exportWorker = remember(vault) {
        Executors.newSingleThreadExecutor { task -> Thread(task, "OfflineOTP backup").apply { isDaemon = true } }
    }
    val exporter = remember(vault) { DesktopEncryptedExport(vault, exportWorker,
        { task -> EventQueue.invokeLater(task) }, { revision++ }, rawSnapshot = { key ->
            controller.vaultSnapshot(key) ?: error("The vault is legacy, busy or unavailable")
        }, migrateSnapshot = { password, key, permitted ->
            controller.migrateAndSnapshot(password, key, permitted) ?: error("Migration unavailable")
        }) }
    var linScpSelectedIds by remember(vault) { mutableStateOf<Set<Long>>(emptySet()) }
    val linScpExporter = remember(vault) { DesktopEncryptedExport(vault, exportWorker,
        { task -> EventQueue.invokeLater(task) }, { revision++ }, seal = DesktopLinScpExport::seal,
        snapshot = { DesktopLinScpExport.snapshot(vault, linScpSelectedIds) }, plainSeal = DesktopLinScpExport::plain) }
    val hardwareRemoval = remember(vault) { DesktopHardwareRemoval(vault, exportWorker,
        { task -> EventQueue.invokeLater(task) },
        { DesktopHardwareUnlockStore(java.io.File(location.dataDirectory)).removeEnvelope() }, { revision++ }) }
    val hardwareCopy = remember(vault) { DesktopHardwareCopy(vault, exportWorker,
        { task -> EventQueue.invokeLater(task) }, { revision++ }, copy = { pin, entry, token ->
            val manager = HardwareKeyManager(PcscHardwareDiscovery(), DesktopHardwareUnlockStore(java.io.File(location.dataDirectory)))
            // This host hides the require-touch checkbox, so it copies with the shared default rather
            // than a literal of its own.
            try { manager.copyEntryToKey(pin?.takeIf { it.isNotEmpty() }, entry,
                requireTouch = DEFAULT_HARDWARE_COPY_REQUIRE_TOUCH, token = token) } finally { manager.close() }
        }) }
    val hardwareOath = remember(vault) { DesktopHardwareOath(vault, exportWorker,
        { task -> EventQueue.invokeLater(task) }, { revision++ },
        list = { pin, token ->
            val manager = HardwareKeyManager(PcscHardwareDiscovery(), DesktopHardwareUnlockStore(java.io.File(location.dataDirectory)))
            try { manager.listOathAccounts(pin?.takeIf { it.isNotEmpty() }, token) } finally { manager.close() }
        }, calculate = { pin, deviceId, account, token ->
            val manager = HardwareKeyManager(PcscHardwareDiscovery(), DesktopHardwareUnlockStore(java.io.File(location.dataDirectory)))
            try { manager.calculateOath(pin?.takeIf { it.isNotEmpty() }, deviceId, account, token) } finally { manager.close() }
        }, delete = { pin, deviceId, account, token ->
            val manager = HardwareKeyManager(PcscHardwareDiscovery(), DesktopHardwareUnlockStore(java.io.File(location.dataDirectory)))
            try { manager.deleteOathAccount(pin?.takeIf { it.isNotEmpty() }, deviceId, account, token) } finally { manager.close() }
        }, rename = { pin, deviceId, account, issuer, name, token ->
            val manager = HardwareKeyManager(PcscHardwareDiscovery(), DesktopHardwareUnlockStore(java.io.File(location.dataDirectory)))
            try { manager.renameOathAccount(pin?.takeIf { it.isNotEmpty() }, deviceId, account, issuer, name, token) } finally { manager.close() }
        }) }
    val archiveExporter = remember(vault) { DesktopArchiveExport(vault, exportWorker,
        { task -> EventQueue.invokeLater(task) }, { revision++ }) }
    val passwordExporter = remember(vault) { DesktopPasswordExport(vault, exportWorker,
        { task -> EventQueue.invokeLater(task) }, { revision++ }) }
    val emailExporter = remember(vault) { DesktopEmailExport(vault, exportWorker,
        { task -> EventQueue.invokeLater(task) }, { revision++ }) }
    val thunderbirdExporter = remember(vault) { DesktopThunderbirdExport(vault, exportWorker,
        { task -> EventQueue.invokeLater(task) }, { revision++ }) }
    val preferencesExporter = remember(vault) { DesktopPreferencesExport(vault, exportWorker,
        { task -> EventQueue.invokeLater(task) }, controller::exportPreferences, { revision++ }) }
    val preferencesImporter = remember(vault) { DesktopPreferencesImport(vault, exportWorker,
        { task -> EventQueue.invokeLater(task) }, { revision++ }, controller::importPreferences) }
    val restorer = remember(vault) { DesktopEncryptedRestore(vault, exportWorker,
        { task -> EventQueue.invokeLater(task) }, { revision++ }, BackupCoordinator(controller, vault)::restoreEntries) }
    val passwordImporter = remember(vault) { DesktopPasswordImport(vault, exportWorker,
        { task -> EventQueue.invokeLater(task) }, { revision++ }, EntryEditor(controller, vault)::importEntries) }
    val emailImporter = remember(vault) { DesktopEmailImport(vault, exportWorker,
        { task -> EventQueue.invokeLater(task) }, { revision++ }, EntryEditor(controller, vault)::importEntries) }
    val thunderbirdImporter = remember(vault) { DesktopThunderbirdImport(vault, exportWorker,
        { task -> EventQueue.invokeLater(task) }, { revision++ }, EntryEditor(controller, vault)::importEntries) }
    val linScpImporter = remember(vault) { DesktopLinScpImport(vault, exportWorker,
        { task -> EventQueue.invokeLater(task) }, { revision++ }, EntryEditor(controller, vault)::importEntries) }
    val uriImporter = remember(vault) { DesktopUriImport(vault, BackupCoordinator(controller, vault)) }
    val imageReader = remember(vault) { DesktopQrImageRead(exportWorker,
        { task -> EventQueue.invokeLater(task) }, { revision++ }) }
    val scheduler = remember(vault) { AwtScheduler() }
    val automaticBackup = remember(vault) { com.fairuniversal.offlineotp.desktop.control.DesktopAutomaticBackup(
        vault, scheduler, exportWorker, { task -> EventQueue.invokeLater(task) }, { revision++ },
        rawSnapshot = { key -> controller.vaultSnapshot(key) ?: error("Portable vault unavailable") }) }
    val backupSaveRevision = remember(vault) { longArrayOf(controller.persistedRevision) }
    DisposableEffect(revision to controller.persistedRevision) {
        val saved = controller.persistedRevision
        if (backupSaveRevision[0] != saved) {
            backupSaveRevision[0] = saved
            automaticBackup.vaultChanged()
        }
        onDispose { }
    }
    val automaticBackupStore = remember(vault) { com.fairuniversal.offlineotp.desktop.storage.DesktopAutomaticBackupStore(java.io.File(location.dataDirectory)) }
    var rememberedAutomaticBackup by remember(vault) { mutableStateOf(automaticBackupStore.exists) }
    var automaticVaultCopyMode by remember(vault) { mutableStateOf(!automaticBackupStore.exists) }
    var automaticBackupFolder by remember(vault) { mutableStateOf(location.dataDirectory) }
    var automaticBackupMinutes by remember(vault) { mutableStateOf(com.fairuniversal.offlineotp.ui.portable.PortableAutomaticBackupPolicy.DEFAULT_MINUTES) }
    var automaticBackupRetention by remember(vault) { mutableStateOf(com.fairuniversal.offlineotp.ui.portable.PortableAutomaticBackupPolicy.DEFAULT_RETENTION) }
    var showAutomaticBackup by remember(vault) { mutableStateOf(false) }
    val clipboard = remember(vault) { ExpiringClipboard(scheduler, AwtClipboard) }
    val copier = remember(vault) { DesktopEntryCopy(vault, EntryEditor(controller, vault), clipboard) }
    val mover = remember(vault) { DesktopEntryMove(vault, EntryEditor(controller, vault)::move) }
    var showStorageLocation by remember(vault) { mutableStateOf(false) }
    var cameraInput by remember(vault) { mutableStateOf(false) }
    var showCameraCapture by remember(vault) { mutableStateOf(false) }
    var showSearchFields by remember(vault) { mutableStateOf(false) }
    var showPreferencesExport by remember(vault) { mutableStateOf(false) }
    var showUsedTokensNotice by remember(vault) { mutableStateOf(false) }
    var usedTokensHideForever by remember(vault) { mutableStateOf(false) }
    var moveFailed by remember(vault) { mutableStateOf(false) }
    var copyNotice by remember(vault) { mutableStateOf<String?>(null) }
    // A transient notice is transient on the desktop too: the same lifetime as the phone and the
    // iPhone, from the shared contract. A failure that offers its own dismissal keeps it.
    LaunchedEffect(copyNotice) {
        if (copyNotice != null) {
            delay(com.fairuniversal.offlineotp.ui.vault.SharedFeedback.DURATION_MS)
            copyNotice = null
        }
    }
    var secondaryPage by remember(vault) { mutableStateOf<VaultSecondaryPage?>(null) }
    var appearanceOpen by remember(vault) { mutableStateOf(false) }
    val creation = remember(vault) { DesktopEntryCreation(vault) }
    val emailDetails = remember(vault) { DesktopEmailDetails(vault) }
    val editing = remember(vault) { DesktopEntryEditing(vault, EntryEditor(controller, vault)::replace) }
    val entryActions = remember(vault) { DesktopEntryActions(vault, { proposed -> controller.save(vault.key, proposed) }, { revision++ }) }
    val layoutSettings = remember(vault) {
        DesktopLayoutSettings(
            vault,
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
    val autoLock = remember(vault) {
        DesktopAutoLockSettings(
            vault,
            controller::savedInactivityLockSeconds,
            controller::trySaveInactivityLockSeconds,
            controller::savedRelockOnBackground,
            controller::trySaveRelockOnBackground,
            writeSelection = controller::trySaveAutoLockSettings
        )
    }
    val transactionHolder = remember(vault) { arrayOfNulls<DesktopEntryTransaction>(1) }
    val lifetimeHolder = remember(vault) { arrayOfNulls<DesktopSessionLifetime>(1) }
    val presenterHolder = remember(vault) { arrayOfNulls<VaultPresenter>(1) }
    var transactionMode by remember(vault) { mutableStateOf(false) }
    var transactionResult by remember(vault) { mutableStateOf<DesktopEntryTransaction.Result?>(null) }
    val dialogs = remember(vault) { VaultDialogs { revision++ } }
    val presenter = remember(vault) {
        VaultPresenter(
            projection = vault.projection,
            initialFilter = initialFilter,
            appearance = VaultAppearance(cardLayout = controller.savedCardLayout()),
            addEntry = { entryActions.pending?.let { entryActions.dismiss(it) }; autoLock.pending?.let { autoLock.dismiss(it) }; copier.pending?.let { copier.dismiss(it) }; copyNotice = null; emailDetails.pending?.let { emailDetails.dismiss(it) }; editing.pending?.let { editing.dismiss(it) }; dialogs.pending?.let { dialogs.dismiss(it) }; creation.open(presenterHolder[0]?.filter?.category); revision++ },
            editEntry = { card ->
                entryActions.pending?.let { entryActions.dismiss(it) }
                autoLock.pending?.let { autoLock.dismiss(it) }
                copier.pending?.let { copier.dismiss(it) }; copyNotice = null
                creation.pending?.let { creation.dismiss(it) }
                dialogs.pending?.let { dialogs.dismiss(it) }
                emailDetails.pending?.let { emailDetails.dismiss(it) }
                editing.open(card.id)
                revision++
            },
            editCounter = { card ->
                autoLock.pending?.let { autoLock.dismiss(it) }
                copier.pending?.let { copier.dismiss(it) }; copyNotice = null
                creation.pending?.let { creation.dismiss(it) }
                editing.pending?.let { editing.dismiss(it) }
                dialogs.pending?.let { dialogs.dismiss(it) }
                emailDetails.pending?.let { emailDetails.dismiss(it) }
                entryActions.openCounter(card.id, card.revealed) { lifetimeHolder[0]?.checkActive() == true }
                revision++
            },
            advanceCounter = { card -> entryActions.pending?.let { entryActions.dismiss(it) }; autoLock.pending?.let { autoLock.dismiss(it) }; copier.pending?.let { copier.dismiss(it) }; copyNotice = null; emailDetails.pending?.let { emailDetails.dismiss(it) }; editing.pending?.let { editing.dismiss(it) }; creation.pending?.let { creation.dismiss(it) }; dialogs.open(VaultDialogKind.COUNTER, card.id) },
            enterPin = { card -> entryActions.pending?.let { entryActions.dismiss(it) }; autoLock.pending?.let { autoLock.dismiss(it) }; copier.pending?.let { copier.dismiss(it) }; copyNotice = null; emailDetails.pending?.let { emailDetails.dismiss(it) }; editing.pending?.let { editing.dismiss(it) }; creation.pending?.let { creation.dismiss(it) }; dialogs.open(VaultDialogKind.PIN, card.id) },
            deleteEntry = { card -> entryActions.pending?.let { entryActions.dismiss(it) }; autoLock.pending?.let { autoLock.dismiss(it) }; copier.pending?.let { copier.dismiss(it) }; copyNotice = null; emailDetails.pending?.let { emailDetails.dismiss(it) }; editing.pending?.let { editing.dismiss(it) }; creation.pending?.let { creation.dismiss(it) }; dialogs.open(VaultDialogKind.DELETE, card.id) },
            sortSelected = { mode ->
                controller.saveSortMode(mode)
                if ((mode == com.fairuniversal.offlineotp.Utilities.Constants.SortMode.LAST_USED ||
                        mode == com.fairuniversal.offlineotp.Utilities.Constants.SortMode.MOST_USED) &&
                    !controller.savedUsedTokensShown()
                ) {
                    usedTokensHideForever = false
                    showUsedTokensNotice = true
                }
            },
            tagRuleSelected = { mode -> controller.saveTagFunctionality(mode) },
            tagSelectionChanged = { tags, untagged ->
                controller.trySaveSelectedTags(tags)
                controller.trySaveUntaggedSelected(untagged)
            },
            lockVault = {
                automaticBackup.close(); showAutomaticBackup = false
                showStorageLocation = false
                showSearchFields = false
                showPreferencesExport = false; showUsedTokensNotice = false
                usedTokensHideForever = false
                transactionHolder[0]?.close()
                entryActions.close()
                emailDetails.close()
                linScpImporter.close()
                emailImporter.close()
                thunderbirdImporter.close()
                passwordImporter.close()
                imageReader.close()
                uriImporter.close()
                restorer.close()
                preferencesImporter.close()
                hardwareRemoval.close(); hardwareCopy.close(); hardwareOath.close(); archiveExporter.close(); passwordExporter.close(); emailExporter.close(); thunderbirdExporter.close(); preferencesExporter.close()
                linScpExporter.close()
                exporter.close()
                layoutSettings.close()
                autoLock.close()
                copier.close()
                copyNotice = null
                editing.close()
                creation.close()
                dialogs.close()
                onLock()
            },
            onChange = { revision++ },
            initialRevealedIds = vault.entries().filter { it.areDetailsVisible() }.map { it.getListId() }.toSet(),
            revealChanged = { id, visible ->
                if (vault.isLocked || lifetimeHolder[0]?.checkActive() == false) false
                else {
                    val target = vault.entryById(id)
                    val saved = target != null && EntryEditor(controller, vault).setDetailsVisible(target, visible)
                    if (!saved && !vault.isLocked) copyNotice = "The visibility change could not be saved."
                    saved
                }
            }
        ).also {
            it.setDisplaySettings(
                controller.savedCardLayout(),
                controller.savedHideIssuer(),
                controller.savedShowPreviousToken(),
                controller.savedTokenGroupSize(),
                controller.savedShowIndividualTimeouts(),
                controller.savedLabelDisplay(),
                controller.savedShowThumbnails(),
                controller.savedLabelSizeSp(),
                controller.savedHighlightToken(),
                controller.savedTapSingle(),
                controller.savedTapDouble(),
                controller.savedHideGlobalTimeout(),
                controller.savedTapToRevealTimeoutSeconds(),
                controller.savedThumbnailSizeDp(),
                controller.savedFocusSearchOnStart()
            )
            presenterHolder[0] = it
        }
    }
    val lifetime = remember(presenter) {
        DesktopSessionLifetime(scheduler, controller.savedInactivityLockSeconds(), startImmediately = false) {
            presenter.lock() // Invalidates callbacks and dialogs before destroying the owned vault.
        }.also { lifetimeHolder[0] = it }
    }
    val transaction = remember(vault, lifetime) {
        DesktopEntryTransaction(vault, controller.detachedSave(exportWorker) { task -> EventQueue.invokeLater(task) }, presenter::lock)
            .also { transactionHolder[0] = it }
    }
    // Quiesce every other session owner before submitting a background entry transaction. A fresh
    // unlock is required afterwards; none of these terminal owners is reused for editing.
    fun quiesceForTransaction() {
        automaticBackup.disable()
        showCameraCapture = false
        showSearchFields = false
        showPreferencesExport = false; showUsedTokensNotice = false
        usedTokensHideForever = false
        layoutSettings.close(); autoLock.close(); copier.close(); mover.close(); entryActions.close()
        creation.close(); editing.close(); emailDetails.close(); dialogs.close()
        linScpImporter.close(); emailImporter.close(); thunderbirdImporter.close(); passwordImporter.close()
        imageReader.close(); uriImporter.close(); restorer.close(); preferencesImporter.close()
        hardwareRemoval.close(); hardwareCopy.close(); hardwareOath.close()
        archiveExporter.close(); passwordExporter.close(); emailExporter.close(); thunderbirdExporter.close(); preferencesExporter.close()
        linScpExporter.close(); exporter.close()
    }
    fun beginCreation(draft: com.fairuniversal.offlineotp.Database.Entry) {
        transactionMode = true
        quiesceForTransaction()
        val accepted = transaction.submitNew(draft, lifetime::checkActive) { result ->
            transactionResult = result; revision++
        }
        if (!accepted && !vault.isLocked) transactionResult = DesktopEntryTransaction.Result.SAVE_FAILED
        revision++
    }
    DisposableEffect(presenter) {
        if (automaticBackupStore.exists && !vault.isLocked) {
            try {
                automaticBackupStore.load(vault.key)?.use { config ->
                    automaticBackupFolder = config.folder; automaticBackupMinutes = config.minutes; automaticBackupRetention = config.keep
                    automaticVaultCopyMode = config.vaultCopy
                    val resumed = if (config.vaultCopy) automaticBackup.configureSnapshots(java.io.File(config.folder), config.minutes, config.keep)
                        else automaticBackup.configure(java.io.File(config.folder), config.password.copyOf(), config.password.copyOf(), config.minutes, config.keep)
                    if (!resumed) automaticBackup.reportRestoreFailure()
                }
            } catch (_: Exception) { automaticBackup.reportRestoreFailure() }
        }
        lifetime.start()
        val listener = AWTEventListener { event ->
            var source = event.source as? Component
            while (source != null && source !== window) {
                source = if (source is java.awt.Window) source.owner else source.parent
            }
            if (source === window) lifetime.activity()
        }
        val toolkit = Toolkit.getDefaultToolkit()
        toolkit.addAWTEventListener(listener,
            AWTEvent.KEY_EVENT_MASK or AWTEvent.MOUSE_EVENT_MASK or
                AWTEvent.MOUSE_MOTION_EVENT_MASK or AWTEvent.MOUSE_WHEEL_EVENT_MASK)
        val windowListener = object : java.awt.event.WindowAdapter() {
            override fun windowIconified(e: java.awt.event.WindowEvent?) {
                if (controller.savedRelockOnBackground() && !vault.isLocked) {
                    presenter.lock()
                }
            }
        }
        window.addWindowListener(windowListener)
        onDispose {
            window.removeWindowListener(windowListener)
            automaticBackup.close()
            transaction.close()
            entryActions.close(); layoutSettings.close(); emailDetails.close(); linScpImporter.close(); emailImporter.close(); thunderbirdImporter.close(); passwordImporter.close(); imageReader.close(); uriImporter.close(); restorer.close(); preferencesImporter.close(); hardwareRemoval.close(); hardwareCopy.close(); hardwareOath.close(); archiveExporter.close(); passwordExporter.close(); emailExporter.close(); thunderbirdExporter.close(); preferencesExporter.close(); linScpExporter.close(); exporter.close()
            toolkit.removeAWTEventListener(listener)
            try { lifetime.close() } finally { scheduler.close(); exportWorker.shutdown() }
        }
    }
    val clock = remember(vault) { VaultClock(System::currentTimeMillis) }
    val now = rememberNowMillis(clock)
    if (transactionMode) {
        EntryConfirmationDialog(title = "Saving vault change",
            message = when (transactionResult) {
                DesktopEntryTransaction.Result.DELETED -> "The account was deleted and the vault saved. Unlock again to continue."
                DesktopEntryTransaction.Result.COUNTER_ADVANCED -> "The counter was advanced and the vault saved. Unlock again to continue."
                DesktopEntryTransaction.Result.REPLACED -> "The changes were saved. Unlock again to continue."
                DesktopEntryTransaction.Result.ADDED -> "The account was added and the vault saved. Unlock again to continue."
                DesktopEntryTransaction.Result.PIN_SAVED -> "The PIN was saved. Unlock again to continue."
                DesktopEntryTransaction.Result.SAVE_FAILED -> "The change did not report success. Unlock again and inspect the vault before retrying; preserve your backup."
                null -> "Saving the confirmed change in the background. Other edits are paused. Locking now may cancel queued work, but cannot undo a write already started. Unlock again and inspect the vault afterwards."
            }, confirmLabel = "Lock vault", dismissLabel = "Lock vault",
            onConfirm = { presenter.lock() }, onDismiss = { presenter.lock() })
        return
    }
    val artwork = remember(vault) {
        VaultArtwork { name -> IssuerIcons.artwork(name)?.toComposeImageBitmap() }
    }
    // The frame is the shared presenter's: cards, move affordances, copy and password-edit rules
    // all come from the shared projection, so the host only adds artwork.
    val state = remember(now, revision, presenter) { presenter.frame(now) }
    // Bind exact row instances even when a newly generated frame is structurally equal to the last.
    val copyFrame = copier.bind(state.cards)
    val moveFrame = mover.bind(state.cards)
    fun reportCopyOutcome(result: DesktopEntryCopy.Result) {
        if (!lifetime.checkActive() || vault.isLocked) return
        copyNotice = when (result) {
            // The phone toasts "Copied to clipboard" on a successful copy; the desktop notice is transient
            // on the same shared lifetime, so the words are the same sentence from the shared catalogue.
            DesktopEntryCopy.Result.COPIED -> DesktopStrings.controller.copiedToClipboard
            DesktopEntryCopy.Result.UNAVAILABLE -> "No copyable value is available for this entry."
            DesktopEntryCopy.Result.SAVE_FAILED -> VaultSentences.controller.copyNotSaved
            DesktopEntryCopy.Result.CLIPBOARD_FAILED -> "The system clipboard is unavailable."
        }
        revision++
        if (result == DesktopEntryCopy.Result.COPIED && controller.savedMinimizeOnCopy() && window is java.awt.Frame) {
            window.extendedState = window.extendedState or java.awt.Frame.ICONIFIED
        }
    }
    fun performCopy(request: DesktopEntryCopy.Request, field: EntryEditor.CopyField) {
        reportCopyOutcome(copier.copy(request, field, presenter.isRevealed(request.entryId), lifetime::checkActive))
    }

    val effectiveStrings = remember(revision, strings) {
        strings.copy(
            backupTimestamp = if (controller.savedBackupAppendDateTime()) {
                "Timestamp backup filenames: On"
            } else {
                "Timestamp backup filenames: Off"
            }
        )
    }

    val vaultActions = presenter.actions(copyEntry = { card ->
        autoLock.pending?.let { autoLock.dismiss(it) }
        creation.pending?.let { creation.dismiss(it) }
        emailDetails.pending?.let { emailDetails.dismiss(it) }; editing.pending?.let { editing.dismiss(it) }
        entryActions.pending?.let { entryActions.dismiss(it) }
        dialogs.pending?.let { dialogs.dismiss(it) }
        copyNotice = null
        val request = copier.open(copyFrame, card, presenter.isRevealed(card.id))
        if (request == null) copyNotice = "No copyable value is available for this entry."
        else if (request.fields.size == 1 && card.kind != VaultEntryKind.SSH_KEYS && card.kind != VaultEntryKind.EMAILS) performCopy(request, request.fields.single())
        revision++
    }, copyAccount = { card ->
        autoLock.pending?.let { autoLock.dismiss(it) }
        creation.pending?.let { creation.dismiss(it) }
        emailDetails.pending?.let { emailDetails.dismiss(it) }; editing.pending?.let { editing.dismiss(it) }
        entryActions.pending?.let { entryActions.dismiss(it) }
        dialogs.pending?.let { dialogs.dismiss(it) }
        copyNotice = null
        val request = copier.openAccount(copyFrame, card)
        if (request == null) copyNotice = "No copyable account is available for this entry."
        else performCopy(request, EntryEditor.CopyField.ACCOUNT)
        revision++
    }, copyPassword = { card ->
        autoLock.pending?.let { autoLock.dismiss(it) }
        creation.pending?.let { creation.dismiss(it) }
        emailDetails.pending?.let { emailDetails.dismiss(it) }; editing.pending?.let { editing.dismiss(it) }
        entryActions.pending?.let { entryActions.dismiss(it) }
        dialogs.pending?.let { dialogs.dismiss(it) }
        copyNotice = null
        val request = copier.openPassword(copyFrame, card)
        if (request == null) copyNotice = "No copyable password is available for this entry."
        else if (request.fields.size == 1) performCopy(request, request.fields.single())
        revision++
    }, viewEmailDetails = { card ->
        autoLock.pending?.let { autoLock.dismiss(it) }
        creation.pending?.let { creation.dismiss(it) }
        editing.pending?.let { editing.dismiss(it) }
        entryActions.pending?.let { entryActions.dismiss(it) }
        copier.pending?.let { copier.dismiss(it) }
        dialogs.pending?.let { dialogs.dismiss(it) }
        copyNotice = null
        if (lifetime.checkActive()) emailDetails.open(card.id, presenter.isRevealed(card.id))
        revision++
    }, moveEntry = { card, delta ->
        autoLock.pending?.let { autoLock.dismiss(it) }
        val moved = mover.move(moveFrame, card, delta, lifetime::checkActive)
        if (lifetime.checkActive() && !vault.isLocked) {
            moveFailed = !moved
            revision++
        }
        revision++
    }, configureAutoLock = {
        creation.pending?.let { creation.dismiss(it) }
        emailDetails.pending?.let { emailDetails.dismiss(it) }; editing.pending?.let { editing.dismiss(it) }
        entryActions.pending?.let { entryActions.dismiss(it) }
        copier.pending?.let { copier.dismiss(it) }
        dialogs.pending?.let { dialogs.dismiss(it) }
        copyNotice = null; moveFailed = false
        if (lifetime.checkActive()) autoLock.open()
        revision++
    }, exportEncrypted = {
        if (!vault.isLocked && exporter.pending == null && linScpExporter.pending == null && restorer.pending == null && uriImporter.pending == null && passwordImporter.pending == null && emailImporter.pending == null && thunderbirdImporter.pending == null && linScpImporter.pending == null && lifetime.checkActive()) {
            creation.pending?.let { creation.dismiss(it) }
            emailDetails.pending?.let { emailDetails.dismiss(it) }; editing.pending?.let { editing.dismiss(it) }
            entryActions.pending?.let { entryActions.dismiss(it) }
            copier.pending?.let { copier.dismiss(it) }
            dialogs.pending?.let { dialogs.dismiss(it) }
            autoLock.pending?.let { autoLock.dismiss(it) }
            copyNotice = null; moveFailed = false
            try {
                val target = DesktopSavePicker.encryptedBackup(window, controller.savedBackupAppendDateTime())
                // Native modal pickers run a nested event loop: auto-lock may fire while open.
                if (target != null && lifetime.checkActive() && !vault.isLocked) exporter.open(target)
            } catch (_: Exception) { copyNotice = "The backup destination could not be selected." }
            revision++
        }
    }, exportLinScp = {
        if (!vault.isLocked && exporter.pending == null && linScpExporter.pending == null && restorer.pending == null && uriImporter.pending == null && passwordImporter.pending == null && emailImporter.pending == null && thunderbirdImporter.pending == null && linScpImporter.pending == null && lifetime.checkActive()) {
            creation.pending?.let { creation.dismiss(it) }
            emailDetails.pending?.let { emailDetails.dismiss(it) }; editing.pending?.let { editing.dismiss(it) }
            entryActions.pending?.let { entryActions.dismiss(it) }
            copier.pending?.let { copier.dismiss(it) }
            dialogs.pending?.let { dialogs.dismiss(it) }
            autoLock.pending?.let { autoLock.dismiss(it) }
            copyNotice = null; moveFailed = false
            if (vault.entries().none { it.isSshKey() || it.isPassword() }) {
                copyNotice = "No SSH keys or password entries are available to export as a LinSCP vault."
            } else {
                try {
                    val target = DesktopSavePicker.linScpExport(window)
                    // Native modal pickers run a nested event loop: auto-lock may fire while open.
                    if (target != null && lifetime.checkActive() && !vault.isLocked) { linScpSelectedIds = emptySet(); linScpExporter.open(target) }
                } catch (_: Exception) { copyNotice = "The backup destination could not be selected." }
            }
            revision++
        }
    }, restoreEncrypted = {
        if (restorer.pending == null && exporter.pending == null && linScpExporter.pending == null && uriImporter.pending == null && passwordImporter.pending == null && emailImporter.pending == null && thunderbirdImporter.pending == null && linScpImporter.pending == null && lifetime.checkActive()) {
            creation.pending?.let { creation.dismiss(it) }
            emailDetails.pending?.let { emailDetails.dismiss(it) }; editing.pending?.let { editing.dismiss(it) }
            entryActions.pending?.let { entryActions.dismiss(it) }
            copier.pending?.let { copier.dismiss(it) }
            dialogs.pending?.let { dialogs.dismiss(it) }
            autoLock.pending?.let { autoLock.dismiss(it) }
            copyNotice = null; moveFailed = false
            try {
                val source = DesktopSavePicker.openEncryptedBackup(window)
                if (source != null && lifetime.checkActive() && !vault.isLocked) restorer.open(source)
            } catch (_: Exception) { copyNotice = "The backup source could not be selected." }
            revision++
        }
    }, importUri = {
        if (restorer.pending == null && exporter.pending == null && linScpExporter.pending == null && passwordImporter.pending == null && emailImporter.pending == null && thunderbirdImporter.pending == null && linScpImporter.pending == null && lifetime.checkActive()) {
            creation.pending?.let { creation.dismiss(it) }
            emailDetails.pending?.let { emailDetails.dismiss(it) }; editing.pending?.let { editing.dismiss(it) }
            entryActions.pending?.let { entryActions.dismiss(it) }
            copier.pending?.let { copier.dismiss(it) }
            dialogs.pending?.let { dialogs.dismiss(it) }
            autoLock.pending?.let { autoLock.dismiss(it) }
            copyNotice = null; moveFailed = false
            uriImporter.open(); revision++
        }
    }, importPasswords = {
        if (passwordImporter.pending == null && uriImporter.pending == null && restorer.pending == null && exporter.pending == null && linScpExporter.pending == null && emailImporter.pending == null && thunderbirdImporter.pending == null && linScpImporter.pending == null && lifetime.checkActive()) {
            creation.pending?.let { creation.dismiss(it) }
            emailDetails.pending?.let { emailDetails.dismiss(it) }; editing.pending?.let { editing.dismiss(it) }
            entryActions.pending?.let { entryActions.dismiss(it) }
            copier.pending?.let { copier.dismiss(it) }
            dialogs.pending?.let { dialogs.dismiss(it) }
            autoLock.pending?.let { autoLock.dismiss(it) }
            copyNotice = null; moveFailed = false
            try {
                val file = DesktopSavePicker.openPasswordFile(window)
                if (file != null && lifetime.checkActive() && !vault.isLocked) passwordImporter.open(file)
            } catch (_: Exception) { copyNotice = "The password file could not be selected." }
            revision++
        }
    }, importEmail = {
        if (passwordImporter.pending == null && uriImporter.pending == null && restorer.pending == null && exporter.pending == null && linScpExporter.pending == null && emailImporter.pending == null && thunderbirdImporter.pending == null && linScpImporter.pending == null && lifetime.checkActive()) {
            creation.pending?.let { creation.dismiss(it) }
            emailDetails.pending?.let { emailDetails.dismiss(it) }; editing.pending?.let { editing.dismiss(it) }
            entryActions.pending?.let { entryActions.dismiss(it) }
            copier.pending?.let { copier.dismiss(it) }
            dialogs.pending?.let { dialogs.dismiss(it) }
            autoLock.pending?.let { autoLock.dismiss(it) }
            copyNotice = null; moveFailed = false
            try {
                val file = DesktopSavePicker.openEmailBackup(window)
                if (file != null && lifetime.checkActive() && !vault.isLocked) emailImporter.open(file)
            } catch (_: Exception) { copyNotice = "The FairEmail backup could not be selected." }
            revision++
        }
    }, importThunderbird = {
        if (passwordImporter.pending == null && uriImporter.pending == null && restorer.pending == null && exporter.pending == null && linScpExporter.pending == null && emailImporter.pending == null && thunderbirdImporter.pending == null && linScpImporter.pending == null && lifetime.checkActive()) {
            creation.pending?.let { creation.dismiss(it) }
            emailDetails.pending?.let { emailDetails.dismiss(it) }; editing.pending?.let { editing.dismiss(it) }
            entryActions.pending?.let { entryActions.dismiss(it) }
            copier.pending?.let { copier.dismiss(it) }
            dialogs.pending?.let { dialogs.dismiss(it) }
            autoLock.pending?.let { autoLock.dismiss(it) }
            copyNotice = null; moveFailed = false
            try {
                val file = DesktopSavePicker.openThunderbirdCsv(window)
                if (file != null && lifetime.checkActive() && !vault.isLocked) {
                    thunderbirdImporter.openAndRead(file, lifetime::checkActive)
                }
            } catch (_: Exception) { copyNotice = "The Thunderbird CSV file could not be selected." }
            revision++
        }
    }, importLinScp = {
        if (passwordImporter.pending == null && uriImporter.pending == null && restorer.pending == null && exporter.pending == null && linScpExporter.pending == null && emailImporter.pending == null && thunderbirdImporter.pending == null && linScpImporter.pending == null && lifetime.checkActive()) {
            creation.pending?.let { creation.dismiss(it) }
            emailDetails.pending?.let { emailDetails.dismiss(it) }; editing.pending?.let { editing.dismiss(it) }
            entryActions.pending?.let { entryActions.dismiss(it) }
            copier.pending?.let { copier.dismiss(it) }
            dialogs.pending?.let { dialogs.dismiss(it) }
            autoLock.pending?.let { autoLock.dismiss(it) }
            copyNotice = null; moveFailed = false
            try {
                val file = DesktopSavePicker.openLinScpBackup(window)
                if (file != null && lifetime.checkActive() && !vault.isLocked) linScpImporter.open(file)
            } catch (_: Exception) { copyNotice = "The LinSCP file could not be selected." }
            revision++
        }

    }, configureAppearance = {
        if (lifetime.checkActive() && !vault.isLocked) {
            creation.pending?.let { creation.dismiss(it) }
            editing.pending?.let { editing.dismiss(it) }
            emailDetails.pending?.let { emailDetails.dismiss(it) }
            entryActions.pending?.let { entryActions.dismiss(it) }
            layoutSettings.pending?.let { layoutSettings.dismiss(it) }
            copier.pending?.let { copier.dismiss(it) }
            dialogs.pending?.let { dialogs.dismiss(it) }
            autoLock.pending?.let { autoLock.dismiss(it) }
            copyNotice = null; moveFailed = false
            appearanceOpen = true; revision++
        }
    }, configureLayout = {
        if (lifetime.checkActive()) {
            creation.pending?.let { creation.dismiss(it) }
            editing.pending?.let { editing.dismiss(it) }
            emailDetails.pending?.let { emailDetails.dismiss(it) }
            copier.pending?.let { copier.dismiss(it) }
            dialogs.pending?.let { dialogs.dismiss(it) }
            autoLock.pending?.let { autoLock.dismiss(it) }
            showSearchFields = false
            copyNotice = null; moveFailed = false
            layoutSettings.open(); revision++
        }
    }, toggleHideIssuer = {
        if (lifetime.checkActive()) {
            // The same preference the card-layout dialog writes, on its own row as the iPhone has it.
            presenter.setHideIssuer(presenter.appearance.showIssuer)
            revision++
        }
    }, configureSearchFields = {
        if (lifetime.checkActive()) {
            creation.pending?.let { creation.dismiss(it) }
            editing.pending?.let { editing.dismiss(it) }
            emailDetails.pending?.let { emailDetails.dismiss(it) }
            entryActions.pending?.let { entryActions.dismiss(it) }
            layoutSettings.pending?.let { layoutSettings.dismiss(it) }
            copier.pending?.let { copier.dismiss(it) }
            dialogs.pending?.let { dialogs.dismiss(it) }
            autoLock.pending?.let { autoLock.dismiss(it) }
            copyNotice = null; moveFailed = false
            showSearchFields = true; revision++
        }
    }, enrollHardwareUnlock = {
        if (lifetime.checkActive() && hardwareRemoval.pending == null && hardwareCopy.pending == null && hardwareOath.pending == null)
            onEnrollHardware(lifetime::checkActive, presenter::lock, exportWorker)
    }, removeHardwareUnlock = {
        if (lifetime.checkActive()) hardwareRemoval.open()
    }, hardwareCopy = {
        if (lifetime.checkActive() && hardwareOath.pending == null) {
            // An empty picker is not a state the phone ever shows, so this one is not either.
            if (hardwareCopy.open() == DesktopHardwareCopy.OpenResult.NOTHING_TO_COPY)
                copyNotice = VaultSentences.hardware.seedNoCandidates
        }
    }, hardwareOath = {
        if (lifetime.checkActive() && hardwareCopy.pending == null) hardwareOath.open()
    }, storageLocation = {
        if (lifetime.checkActive()) {
            creation.pending?.let { creation.dismiss(it) }
            editing.pending?.let { editing.dismiss(it) }
            emailDetails.pending?.let { emailDetails.dismiss(it) }
            showStorageLocation = true
        }
    }, changePassword = {
        if (lifetime.checkActive()) onChangePassword(lifetime::checkActive, presenter::lock)
    }, exportArchives = {
        if (lifetime.checkActive() && archiveExporter.pending == null) {
            creation.pending?.let { creation.dismiss(it) }
            editing.pending?.let { editing.dismiss(it) }
            emailDetails.pending?.let { emailDetails.dismiss(it) }
            if (!archiveExporter.open(lifetime::checkActive) && lifetime.checkActive()) copyNotice = "Could not prepare password archives for export."
        }
    }, exportPasswords = {
        if (lifetime.checkActive() && passwordExporter.pending == null) {
            creation.pending?.let { creation.dismiss(it) }
            editing.pending?.let { editing.dismiss(it) }
            emailDetails.pending?.let { emailDetails.dismiss(it) }
            if (!passwordExporter.open(lifetime::checkActive) && lifetime.checkActive()) copyNotice = "Could not prepare browser passwords for export."
        }
    }, exportEmail = {
        if (lifetime.checkActive() && emailExporter.pending == null) {
            creation.pending?.let { creation.dismiss(it) }
            editing.pending?.let { editing.dismiss(it) }
            emailDetails.pending?.let { emailDetails.dismiss(it) }
            entryActions.pending?.let { entryActions.dismiss(it) }
            if (!emailExporter.openSelective(lifetime::checkActive) && lifetime.checkActive()) {
                copyNotice = "No FairEmail accounts are available to export."
            }
        }
    }, exportThunderbird = {
        if (lifetime.checkActive() && thunderbirdExporter.pending == null) {
            creation.pending?.let { creation.dismiss(it) }
            editing.pending?.let { editing.dismiss(it) }
            emailDetails.pending?.let { emailDetails.dismiss(it) }
            entryActions.pending?.let { entryActions.dismiss(it) }
            if (!thunderbirdExporter.open(lifetime::checkActive) && lifetime.checkActive()) {
                copyNotice = "No email or password entries are available to export as Thunderbird CSV."
            }
        }
    }, exportPreferences = {
        if (lifetime.checkActive() && preferencesExporter.status != DesktopPreferencesExport.Status.WRITING) {
            showPreferencesExport = true
        }
    }, importPreferences = {
        if (lifetime.checkActive() && preferencesImporter.pending == null) {
            layoutSettings.pending?.let { layoutSettings.dismiss(it) }
            autoLock.pending?.let { autoLock.dismiss(it) }
            try {
                val source = DesktopSavePicker.openPreferences(window)
                if (source != null && lifetime.checkActive() && !vault.isLocked) preferencesImporter.open(source, lifetime::checkActive)
            } catch (_: Exception) { copyNotice = "The preferences file could not be selected." }
        }
    }, toggleBackupTimestamp = {
        if (lifetime.checkActive() && !vault.isLocked) {
            val next = !controller.savedBackupAppendDateTime()
            if (!controller.trySaveBackupAppendDateTime(next)) {
                copyNotice = "Could not save backup filename setting."
            }
            revision++
        }
    }, automaticBackup = { if (lifetime.checkActive() && !vault.isLocked) showAutomaticBackup = true }, openSettings = {
        if (lifetime.checkActive() && !vault.isLocked) secondaryPage = VaultSecondaryPage.SETTINGS
    }, openBackups = {
        if (lifetime.checkActive() && !vault.isLocked) secondaryPage = VaultSecondaryPage.BACKUPS
    }, openAbout = {
        if (lifetime.checkActive() && !vault.isLocked) {
            onOpenAbout()
        }
    })
    val page = secondaryPage
    if (page != null) {
        VaultSecondaryScreen(body = page.body, actions = vaultActions, strings = effectiveStrings,
            onBack = { secondaryPage = null })
    } else {
        VaultScreen(
            state = state,
            strings = effectiveStrings,
            actions = vaultActions,
            appearance = presenter.appearance,
            artwork = artwork,
            toast = if (automaticBackup.failed) automaticBackup.message else copyNotice.orEmpty(),
            onDismissToast = { if (automaticBackup.failed) automaticBackup.dismissNotice() else copyNotice = null }
        )
    }
    if (showAutomaticBackup) com.fairuniversal.offlineotp.ui.vault.AutomaticBackupDialog(
        inputKey = automaticBackup, initialFolder = automaticBackupFolder,
        vaultCopyEnabled = automaticBackup.vaultCopy, initialVaultCopy = automaticVaultCopyMode,
        onEnableSnapshots = { folder, minutes, keep ->
            lifetime.checkActive() && !vault.isLocked && automaticBackup.configureSnapshots(java.io.File(folder), minutes, keep) {
                com.fairuniversal.offlineotp.desktop.storage.DesktopAutomaticBackupStore.Configuration(folder, charArrayOf(), minutes, keep,
                    vaultCopy = true).use { config ->
                    automaticBackupStore.save(vault.key, config); rememberedAutomaticBackup = true; automaticVaultCopyMode = true
                    automaticBackupFolder = folder; automaticBackupMinutes = minutes; automaticBackupRetention = keep
                }
            }
        },
        initialMinutes = automaticBackupMinutes, initialRetention = automaticBackupRetention,
        enabled = automaticBackup.enabled, busy = automaticBackup.busy,
        status = automaticBackup.message,
        onEnable = { folder, password, confirmation, minutes, keep ->
            lifetime.checkActive() && !vault.isLocked && automaticBackup.configure(
                java.io.File(folder), password.toCharArray(), confirmation.toCharArray(), minutes, keep) {
                    com.fairuniversal.offlineotp.desktop.storage.DesktopAutomaticBackupStore.Configuration(folder, password.toCharArray(), minutes, keep).use { config ->
                        automaticBackupStore.save(vault.key, config); rememberedAutomaticBackup = true; automaticVaultCopyMode = false
                        automaticBackupFolder = folder; automaticBackupMinutes = minutes; automaticBackupRetention = keep
                    }
                }
        }, onDisable = {
            automaticBackup.disable()
            try {
                automaticBackupStore.forget(); rememberedAutomaticBackup = false; automaticVaultCopyMode = true
                automaticBackupFolder = location.dataDirectory
                automaticBackupMinutes = com.fairuniversal.offlineotp.ui.portable.PortableAutomaticBackupPolicy.DEFAULT_MINUTES
                automaticBackupRetention = com.fairuniversal.offlineotp.ui.portable.PortableAutomaticBackupPolicy.DEFAULT_RETENTION
            }
            catch (_: Exception) { automaticBackup.reportRestoreFailure() }
        }, onRunNow = { if (lifetime.checkActive()) automaticBackup.runNow() },
        onDismiss = { showAutomaticBackup = false }, remembered = rememberedAutomaticBackup)
    hardwareRemoval.pending?.let { request ->
        EntryConfirmationDialog(title = "Remove local hardware unlock",
            message = when (request.status) {
                DesktopHardwareRemoval.Status.CONFIRM -> VaultSentences.hardware.removeConfirm
                DesktopHardwareRemoval.Status.REMOVING -> "Removing the local record… Closing cannot undo a deletion already started."
                DesktopHardwareRemoval.Status.REMOVED -> VaultSentences.hardware.removeDone
                DesktopHardwareRemoval.Status.FAILED -> VaultSentences.hardware.removeRecordFailed
            }, confirmLabel = if (request.status == DesktopHardwareRemoval.Status.CONFIRM) VaultSentences.hardware.removeAction else "Close",
            dismissLabel = "Cancel", onConfirm = {
                if (request.status == DesktopHardwareRemoval.Status.CONFIRM) hardwareRemoval.confirm(request, lifetime::checkActive)
                else hardwareRemoval.dismiss(request)
            }, onDismiss = { hardwareRemoval.dismiss(request) })
    }
    hardwareCopy.pending?.let { request ->
        HardwareCopyDialog(inputKey = request, labels = request.labels, selected = request.selected,
            selecting = request.status == DesktopHardwareCopy.Status.SELECT, confirming = request.status == DesktopHardwareCopy.Status.CONFIRM,
            message = when (request.status) {
                DesktopHardwareCopy.Status.WRITING -> "Writing to security key… Touch it if prompted."
                DesktopHardwareCopy.Status.COPIED -> VaultSentences.hardware.seedDone
                DesktopHardwareCopy.Status.NO_KEY -> VaultSentences.hardware.noKeyFound
                DesktopHardwareCopy.Status.FAILED -> VaultSentences.hardware.seedUncertain
                else -> null
            }, onSelect = { index -> hardwareCopy.select(request, index, lifetime::checkActive) },
            onSubmit = { pin -> hardwareCopy.submit(request, pin, lifetime::checkActive) },
            strings = hardwareCopyStrings,
            onDismiss = {
                // A canceled copy may already have written the credential to the key.
                hardwareCopy.dismiss(request)?.let { warning -> copyNotice = warning; revision++ }
            })
    }
    hardwareOath.pending?.let { request ->
        val rows = hardwareOath.rows(request, now)
        HardwareOathDialog(inputKey = request, labels = rows.map { it.label }, codes = rows.map { it.code }, counters = rows.map { it.counter },
            busy = request.busy, message = request.message,
            onSubmit = { pin, index -> hardwareOath.submit(request, pin, index, lifetime::checkActive) },
            onRename = { pin, index, issuer, name -> hardwareOath.rename(request, pin, index, issuer, name, lifetime::checkActive) },
            onDelete = { pin, index -> hardwareOath.submit(request, pin, index, deleteConfirmed = true, active = lifetime::checkActive) },
            onDismiss = {
                // Canceling a command that may already have reached the key must leave a trace,
                // exactly as the Android busy dialog's interruption message does.
                hardwareOath.dismiss(request)?.let { warning -> copyNotice = warning; revision++ }
            },
            onCopyCode = { index ->
                if (lifetime.checkActive() && !vault.isLocked && hardwareOath.pending === request) {
                    val liveCode = hardwareOath.rows(request, System.currentTimeMillis()).getOrNull(index)?.code
                    if (liveCode != null) {
                        copyNotice = if (clipboard.copy(liveCode)) {
                            VaultSentences.hardware.codeCopied
                        } else {
                            "The system clipboard is unavailable."
                        }
                    } else {
                        copyNotice = "That security-key code expired. Calculate a fresh code."
                    }
                    revision++
                }
            })
    }
    if (showStorageLocation) StorageLocationDialog(directory = location.dataDirectory,
        filenames = listOf(location.vaultFilename, location.backupFilename, location.settingsFilename, location.hardwareFilename),
        onDismiss = { showStorageLocation = false },
        strings = storageLocationStrings)
    val detailsRequest = emailDetails.pending
    if (detailsRequest != null) {
        val rows = emailDetails.rows(detailsRequest, presenter.isRevealed(detailsRequest.entryId))
        if (emailDetails.pending === detailsRequest) EmailDetailsDialog(rows = rows,
            secretsVisible = detailsRequest.secretsVisible,
            strings = emailDetailsStrings,
            onEditSettings = {
                if (lifetime.checkActive() && emailDetails.rows(detailsRequest, presenter.isRevealed(detailsRequest.entryId)) != null) {
                    editing.open(detailsRequest.entryId, emailSettings = true)
                    emailDetails.dismiss(detailsRequest)
                }
                revision++
            },
            onEditPasswords = {
                if (lifetime.checkActive() && emailDetails.rows(detailsRequest, presenter.isRevealed(detailsRequest.entryId)) != null) {
                    editing.openEmailPasswords(detailsRequest.entryId)
                    emailDetails.dismiss(detailsRequest)
                }
                revision++
            },
            onToggleSecrets = {
                if (lifetime.checkActive()) emailDetails.toggleSecrets(detailsRequest, presenter.isRevealed(detailsRequest.entryId))
                revision++
            }, onDismiss = { emailDetails.dismiss(detailsRequest); revision++ })
    }
    val linScpRequest = linScpImporter.pending
    if (linScpRequest != null) {
        var keyFile by remember(linScpRequest) { mutableStateOf<java.io.File?>(null) }
        LinScpImportDialog(inputKey = linScpRequest, busy = linScpRequest.busy,
            count = linScpRequest.count, failed = linScpRequest.failed, keySelected = keyFile != null,
            onChooseKey = {
                if (lifetime.checkActive() && linScpImporter.pending === linScpRequest) {
                    try {
                        val selected = DesktopSavePicker.openLinScpKey(window)
                        if (lifetime.checkActive() && linScpImporter.pending === linScpRequest && selected != null) keyFile = selected
                    } catch (_: Exception) { copyNotice = "The session key file could not be selected." }
                }
            }, onClearKey = { keyFile = null },
            onRead = { password -> linScpImporter.submit(linScpRequest, DesktopLinScpImport.Input(password, keyFile), lifetime::checkActive) },
            choices = linScpRequest.choiceLabels,
            onConfirm = { selected ->
                if (linScpImporter.confirmSelected(linScpRequest, selected, lifetime::checkActive)) revision++
            }, onDismiss = { keyFile = null; linScpImporter.dismiss(linScpRequest) })
    }
    linScpImporter.importedCount?.let { count -> EntryConfirmationDialog(title = "LinSCP import",
        message = "Imported $count entries. Identical entries were skipped. Original files are unchanged.",
        confirmLabel = "OK", dismissLabel = "Close", onConfirm = { linScpImporter.dismissNotice() }, onDismiss = { linScpImporter.dismissNotice() }) }
    val emailRequest = emailImporter.pending
    if (emailRequest != null) EmailImportDialog(inputKey = emailRequest, busy = emailRequest.busy,
        count = emailRequest.count, failed = emailRequest.failed,
        onRead = { password -> emailImporter.submit(emailRequest, password, lifetime::checkActive) },
        onConfirm = {
            if (emailImporter.confirm(emailRequest, lifetime::checkActive)) revision++
        }, onDismiss = { emailImporter.dismiss(emailRequest) })
    emailImporter.importedCount?.let { count -> EntryConfirmationDialog(title = "FairEmail import",
        message = "Imported $count accounts. Identical accounts were skipped. The original file is unchanged.",
        confirmLabel = "OK", dismissLabel = "Close", onConfirm = { emailImporter.dismissNotice() }, onDismiss = { emailImporter.dismissNotice() }) }
    val thunderbirdRequest = thunderbirdImporter.pending
    if (thunderbirdRequest != null) EntryConfirmationDialog(
        title = "Import Thunderbird CSV",
        message = when {
            thunderbirdRequest.busy -> "Reading Thunderbird CSV…"
            thunderbirdRequest.failed -> "Could not read Thunderbird CSV. Check that the file is a valid Thunderbird or Firefox login export."
            thunderbirdRequest.count != null -> "Import ${thunderbirdRequest.count} email accounts from this Thunderbird CSV? Existing identical entries will be skipped."
            else -> "Preparing Thunderbird CSV import…"
        },
        confirmLabel = if (thunderbirdRequest.count != null && !thunderbirdRequest.busy && !thunderbirdRequest.failed) "Import" else "Close",
        dismissLabel = "Cancel",
        onConfirm = {
            if (thunderbirdRequest.count != null && !thunderbirdRequest.busy && !thunderbirdRequest.failed) {
                if (thunderbirdImporter.confirm(thunderbirdRequest, lifetime::checkActive)) revision++
            } else {
                thunderbirdImporter.dismiss(thunderbirdRequest)
            }
        },
        onDismiss = { thunderbirdImporter.dismiss(thunderbirdRequest) }
    )
    thunderbirdImporter.importedCount?.let { count -> EntryConfirmationDialog(title = "Thunderbird import",
        message = "Imported $count email accounts. Identical entries were skipped. Protect or remove the original plaintext CSV separately.",
        confirmLabel = "OK", dismissLabel = "Close", onConfirm = { thunderbirdImporter.dismissNotice() }, onDismiss = { thunderbirdImporter.dismissNotice() }) }
    thunderbirdExporter.pending?.let { request ->
        if (request.status == DesktopThunderbirdExport.Status.SELECT) {
            MultiChoiceSelectionDialog(
                inputKey = request,
                title = VaultSentences.operations.exportThunderbirdCsv,
                message = "Select the email or password credentials to export as a Thunderbird-compatible CSV.",
                items = request.candidates.map { it.label },
                confirmLabel = "Choose file…",
                dismissLabel = "Cancel",
                initialSelected = request.candidates.indices.toSet(),
                onConfirm = { selected ->
                    if (lifetime.checkActive() && thunderbirdExporter.pending === request) {
                        try {
                            val target = DesktopSavePicker.thunderbirdExport(window)
                            if (target != null && lifetime.checkActive() && !vault.isLocked) {
                                thunderbirdExporter.choose(request, selected, target, lifetime::checkActive)
                            }
                        } catch (_: Exception) {
                            copyNotice = "The Thunderbird export destination could not be selected."
                        }
                    }
                },
                onDismiss = { thunderbirdExporter.dismiss(request) }
            )
        } else {
            EntryConfirmationDialog(
                title = "Export Thunderbird CSV (plaintext)",
                message = when (request.status) {
                    DesktopThunderbirdExport.Status.CONFIRM -> "Export ${request.count} selected credential(s)? This unencrypted CSV contains plaintext passwords. Anyone with the file can read them. Store it securely and remove it when no longer needed. Existing files will not be overwritten."
                    DesktopThunderbirdExport.Status.WRITING -> "Writing plaintext Thunderbird CSV. Closing cannot stop an already-started write."
                    DesktopThunderbirdExport.Status.SAVED -> "Exported ${request.count} credential(s) to Thunderbird CSV. Protect this plaintext file."
                    DesktopThunderbirdExport.Status.EXISTS -> "The destination already exists and was not overwritten. Choose a new filename."
                    else -> "Could not export Thunderbird CSV. A partial plaintext file may remain; inspect and remove it securely."
                },
                confirmLabel = if (request.status == DesktopThunderbirdExport.Status.CONFIRM) "Export plaintext secrets" else "Close",
                dismissLabel = "Cancel",
                onConfirm = {
                    if (request.status == DesktopThunderbirdExport.Status.CONFIRM) thunderbirdExporter.confirm(request, lifetime::checkActive)
                    else thunderbirdExporter.dismiss(request)
                },
                onDismiss = { thunderbirdExporter.dismiss(request) }
            )
        }
    }
    val passwordRequest = passwordImporter.pending
    if (passwordRequest != null) PasswordImportDialog(inputKey = passwordRequest, busy = passwordRequest.busy,
        count = passwordRequest.count, failed = passwordRequest.failed,
        onRead = { mode -> passwordImporter.submit(passwordRequest, mode, lifetime::checkActive) },
        onConfirm = {
            if (passwordImporter.confirm(passwordRequest, lifetime::checkActive)) revision++
        }, onDismiss = { passwordImporter.dismiss(passwordRequest) })
    passwordImporter.importedCount?.let { count -> EntryConfirmationDialog(title = "Password import",
        message = "Imported $count items. Identical entries were skipped. Protect or remove the original plaintext file separately.",
        confirmLabel = "OK", dismissLabel = "Close", onConfirm = { passwordImporter.dismissNotice() }, onDismiss = { passwordImporter.dismissNotice() }) }
    if (showCameraCapture && uriImporter.pending != null) com.fairuniversal.offlineotp.ui.vault.CameraCaptureDialog(
        inputKey = uriImporter.pending!!,
        defaultDevice = com.fairuniversal.offlineotp.desktop.qr.DesktopQrCamera.defaultDevice(),
        onCapture = { device ->
            showCameraCapture = false
            cameraInput = true
            val request = uriImporter.pending
            if (request != null && lifetime.checkActive()) imageReader.submitCapture(
                active = { lifetime.checkActive() && !vault.isLocked && uriImporter.pending === request },
                capture = { permitted -> com.fairuniversal.offlineotp.desktop.qr.DesktopQrCamera.capture(device, permitted) })
        }, onDismiss = { showCameraCapture = false })
    val importRequest = uriImporter.pending
    if (importRequest != null && !showCameraCapture) UriImportDialog(inputKey = importRequest, message = importRequest.message,
        collecting = importRequest.collecting,
        onSubmit = { uri, allow ->
            if (uriImporter.submit(importRequest, uri, allow, lifetime::checkActive)) revision++
        }, onDismiss = { imageReader.clear(); uriImporter.dismiss(importRequest); revision++ },
        imageBusy = imageReader.busy, imageReady = imageReader.ready, imageFailed = imageReader.failed, cameraInput = cameraInput,
        onChooseImage = {
            if (lifetime.checkActive() && uriImporter.pending === importRequest) {
                cameraInput = false
                imageReader.clear()
                try {
                    val file = DesktopSavePicker.openQrImage(window)
                    if (file != null) imageReader.submit(file) {
                        lifetime.checkActive() && !vault.isLocked && uriImporter.pending === importRequest
                    }
                } catch (_: Exception) { copyNotice = "The QR image could not be selected." }
            }
        },
        onScanCamera = { if (lifetime.checkActive() && uriImporter.pending === importRequest) showCameraCapture = true },
        onDiscardImage = { imageReader.clear() },
        onImportImage = { allow ->
            if (lifetime.checkActive() && uriImporter.pending === importRequest) {
                imageReader.take()?.let { uri ->
                    if (uriImporter.submit(importRequest, uri, allow, lifetime::checkActive)) revision++
                }
                revision++
            }
        })
    val restoreRequest = restorer.pending
    if (restoreRequest != null) EncryptedRestoreDialog(inputKey = restoreRequest,
        busy = restoreRequest.busy, count = restoreRequest.count, failed = restoreRequest.failed,
        onDecode = { password -> restorer.submit(restoreRequest, password, lifetime::checkActive) },
        onDecodeSelected = { password, format -> restorer.submitSelected(restoreRequest, password, format, lifetime::checkActive) },
        onConfirm = { replace ->
            if (restorer.confirm(restoreRequest, replace, lifetime::checkActive)) {
                presenter.syncRevealedIds(vault.entries().filter { it.areDetailsVisible() }.map { it.getListId() }.toSet())
                revision++
            }
        }, onDismiss = { restorer.dismiss(restoreRequest) }, strings = backupStrings)
    restorer.restoredCount?.let { count -> EntryConfirmationDialog(title = "Restore complete",
        message = "$count entries restored or added. Existing accounts are kept unchanged when merging.",
        confirmLabel = "OK", dismissLabel = "Close", onConfirm = { restorer.dismissNotice() }, onDismiss = { restorer.dismissNotice() }) }
    val preferencesRequest = preferencesImporter.pending
    if (preferencesRequest != null) PreferencesImportDialog(busy = preferencesRequest.busy,
        count = preferencesRequest.plan?.applied,
        skipped = preferencesRequest.plan?.let { it.unknownCount + it.refusedCount } ?: 0,
        failed = preferencesRequest.failed,
        onConfirm = {
            preferencesImporter.confirm(preferencesRequest, lifetime::checkActive) { plan ->
                if (plan.contains(PreferencesExport.UI_INACTIVITY_LOCK_SECONDS)) lifetime.changeTimeout(controller.savedInactivityLockSeconds())
                if (plan.contains(PreferencesExport.UI_CARD_LAYOUT) ||
                    plan.contains(PreferencesExport.UI_HIDE_ISSUER) ||
                    plan.contains(PreferencesExport.UI_SHOW_PREV_TOKEN) ||
                    plan.contains(PreferencesExport.UI_SPLIT_GROUP_SIZE) ||
                    plan.contains(PreferencesExport.UI_SHOW_INDIVIDUAL_TIMEOUTS) ||
                    plan.contains(PreferencesExport.UI_HIDE_GLOBAL_TIMEOUT) ||
                    plan.contains(PreferencesExport.UI_LABEL_DISPLAY) ||
                    plan.contains(PreferencesExport.UI_SHOW_THUMBNAILS) ||
                    plan.contains(PreferencesExport.UI_LABEL_SIZE_SP) ||
                    plan.contains(PreferencesExport.UI_HIGHLIGHT_TOKEN) ||
                    plan.contains(PreferencesExport.UI_TAP_SINGLE) ||
                    plan.contains(PreferencesExport.UI_TAP_DOUBLE) ||
                    plan.contains(PreferencesExport.UI_TAP_TO_REVEAL_TIMEOUT) ||
                    plan.contains(PreferencesExport.UI_THUMBNAIL_SIZE_DP) ||
                    plan.contains(PreferencesExport.UI_FOCUS_SEARCH_ON_START)
                ) {
                    presenter.setDisplaySettings(
                        controller.savedCardLayout(),
                        controller.savedHideIssuer(),
                        controller.savedShowPreviousToken(),
                        controller.savedTokenGroupSize(),
                        controller.savedShowIndividualTimeouts(),
                        controller.savedLabelDisplay(),
                        controller.savedShowThumbnails(),
                        controller.savedLabelSizeSp(),
                        controller.savedHighlightToken(),
                        controller.savedTapSingle(),
                        controller.savedTapDouble(),
                        controller.savedHideGlobalTimeout(),
                        controller.savedTapToRevealTimeoutSeconds(),
                        controller.savedThumbnailSizeDp(),
                        controller.savedFocusSearchOnStart()
                    )
                }
                if (plan.contains(PreferencesExport.UI_THEME) || plan.contains(PreferencesExport.UI_THEME_BLACK_AUTO)) {
                    com.fairuniversal.offlineotp.ui.theme.ForestThemeState.select(
                        com.fairuniversal.offlineotp.ui.theme.forestAppearanceFrom(controller.savedTheme())
                    )
                    com.fairuniversal.offlineotp.ui.theme.ForestThemeState.selectBlackInAuto(controller.savedThemeBlackAuto())
                }
                if (plan.contains(PreferencesExport.UI_TAG_FUNCTIONALITY)) presenter.applyFilter(presenter.filter.copy(tagFunctionality = controller.savedTagFunctionality()))
                if (plan.contains(PreferencesExport.UI_SELECTED_TAGS) || plan.contains(PreferencesExport.UI_UNTAGGED_SELECTED) || plan.contains(PreferencesExport.UI_TAG_FUNCTIONALITY)) {
                    val rule = presenter.filter.tagFunctionality
                    presenter.applyFilter(
                        presenter.filter.copy(
                            selectedTags = reconciledSelectedTags(rule),
                            untaggedSelected = controller.savedUntaggedSelected()
                        )
                    )
                }
                if (plan.contains(PreferencesExport.UI_SORT_MODE)) presenter.applyFilter(presenter.filter.copy(sortMode = controller.savedSortMode()))
                if (plan.contains(PreferencesExport.UI_SEARCH_INCLUDES)) presenter.applyFilter(presenter.filter.copy(searchIncludes = controller.savedSearchIncludes()))
            }
        }, onDismiss = { preferencesImporter.dismiss(preferencesRequest) })
    preferencesImporter.appliedCount?.let { count -> EntryConfirmationDialog(title = "Preferences imported",
        message = "Applied $count settings. Vault entries and authentication material were not changed.",
        confirmLabel = "OK", dismissLabel = "Close", onConfirm = { preferencesImporter.dismissNotice() }, onDismiss = { preferencesImporter.dismissNotice() }) }
    archiveExporter.pending?.let { request ->
        if (request.status == DesktopArchiveExport.Status.SELECT) ArchiveExportDialog(
            labels = request.labels,
            onSelect = { index ->
                if (lifetime.checkActive() && archiveExporter.pending === request) {
                    try {
                        val target = DesktopSavePicker.archiveExport(window)
                        if (target != null) archiveExporter.choose(request, index, target, lifetime::checkActive)
                    } catch (_: Exception) { copyNotice = "The password export destination could not be selected." }
                }
            }, onDismiss = { archiveExporter.dismiss(request) })
        else EntryConfirmationDialog(title = "Export password archive (plaintext)",
            message = when (request.status) {
                DesktopArchiveExport.Status.CONFIRM -> "Export archive ${request.selected + 1}? This file restores the exact stored bytes and may contain passwords, notes, OTP seeds and other secrets. No encryption is added. Anyone with the file can read them. Store it securely and remove it when no longer needed. Existing files will not be overwritten."
                DesktopArchiveExport.Status.WRITING -> "Writing the archive. Closing cannot stop an already-started write."
                DesktopArchiveExport.Status.SAVED -> "Selected archive exported. Protect this plaintext file. Reopen Export for another archive."
                DesktopArchiveExport.Status.EXISTS -> "Destination already exists and was not overwritten. Reopen Export and choose a new filename."
                else -> "Export failed. A partial plaintext file may remain; inspect and remove it securely."
            }, confirmLabel = if (request.status == DesktopArchiveExport.Status.CONFIRM) "Export plaintext secrets" else "Close",
            dismissLabel = "Cancel", onConfirm = {
                if (request.status == DesktopArchiveExport.Status.CONFIRM) archiveExporter.confirm(request, lifetime::checkActive)
                else archiveExporter.dismiss(request)
            }, onDismiss = { archiveExporter.dismiss(request) })
    }
    passwordExporter.pending?.let { request ->
        if (request.status == DesktopPasswordExport.Status.SELECT) PasswordExportDialog(
            groups = passwordExportStrings.run {
                request.groups.mapIndexed { index, group -> groupLabel(index + 1, PasswordCsvExport.browserName(group.dialect), group.count) }
            },
            foreign = request.foreignPasswords, archives = request.archives,
            strings = passwordExportStrings,
            onSelect = { index ->
                if (lifetime.checkActive() && passwordExporter.pending === request) {
                    try {
                        val target = DesktopSavePicker.passwordExport(window)
                        if (target != null) passwordExporter.choose(request, index, target, lifetime::checkActive)
                    } catch (_: Exception) { copyNotice = "The password export destination could not be selected." }
                }
            }, onDismiss = { passwordExporter.dismiss(request) })
        else EntryConfirmationDialog(title = VaultSentences.export.passwordsTitle,
            message = when (request.status) {
                DesktopPasswordExport.Status.CONFIRM -> "Export group ${request.selected + 1} (${request.groups[request.selected].count} records) from the snapshot? This unencrypted CSV contains passwords and may contain notes, OTP seeds and provider-specific secrets. Anyone with the file can read them. Store it securely and remove it when no longer needed. Existing files will not be overwritten."
                DesktopPasswordExport.Status.WRITING -> "Writing plaintext CSV. Closing cannot stop an already-started write."
                DesktopPasswordExport.Status.SAVED -> "Selected group exported. Protect this plaintext file. Reopen Export for another group."
                DesktopPasswordExport.Status.EXISTS -> "Destination already exists and was not overwritten. Reopen Export and choose a new filename."
                else -> "Export failed. A partial plaintext file may remain; inspect and remove it securely."
            }, confirmLabel = if (request.status == DesktopPasswordExport.Status.CONFIRM) "Export plaintext secrets" else "Close",
            dismissLabel = "Cancel", onConfirm = {
                if (request.status == DesktopPasswordExport.Status.CONFIRM) passwordExporter.confirm(request, lifetime::checkActive)
                else passwordExporter.dismiss(request)
            }, onDismiss = { passwordExporter.dismiss(request) })
    }
    emailExporter.pending?.let { request ->
        if (request.status == DesktopEmailExport.Status.SELECT) {
            MultiChoiceSelectionDialog(
                inputKey = request,
                title = "Export FairEmail accounts",
                message = "Select the email accounts to export, including hidden or filtered-out accounts.",
                items = request.candidates.map { it.label },
                confirmLabel = "Choose file…",
                dismissLabel = "Cancel",
                initialSelected = request.candidates.indices.toSet(),
                onConfirm = { selected ->
                    if (lifetime.checkActive() && emailExporter.pending === request) {
                        try {
                            val target = DesktopSavePicker.emailExport(window)
                            if (target != null && lifetime.checkActive() && !vault.isLocked) {
                                emailExporter.choose(request, selected, target, lifetime::checkActive)
                            }
                        } catch (_: Exception) {
                            copyNotice = "The email export destination could not be selected."
                        }
                    }
                },
                onDismiss = { emailExporter.dismiss(request) }
            )
        } else {
            EntryConfirmationDialog(title = "Export FairEmail accounts (plaintext)",
                message = when (request.status) {
                    DesktopEmailExport.Status.CONFIRM -> "Export ${if (request.selectedIds != null) "${request.count} selected" else "ALL"} email accounts, including hidden or filtered-out accounts? This unencrypted JSON file contains incoming and outgoing passwords or tokens and every stored identity. Anyone with the file can read them. Store it securely and remove it when no longer needed. Existing files will not be overwritten."
                    DesktopEmailExport.Status.WRITING -> "Writing plaintext accounts. Closing this dialog cannot stop a write that has already started."
                    DesktopEmailExport.Status.SAVED -> "Exported ${request.count} email accounts. The file contains plaintext secrets; protect it."
                    DesktopEmailExport.Status.EXISTS -> "The destination already exists and was not overwritten. Choose a new filename."
                    DesktopEmailExport.Status.FAILED, DesktopEmailExport.Status.SELECT -> "Could not export email accounts (none available, invalid account or write failure). A partial plaintext file may remain; inspect and remove it securely."
                }, confirmLabel = if (request.status == DesktopEmailExport.Status.CONFIRM) "Export plaintext secrets" else "Close",
                dismissLabel = "Cancel", onConfirm = {
                    if (request.status == DesktopEmailExport.Status.CONFIRM) emailExporter.confirm(request, lifetime::checkActive)
                    else emailExporter.dismiss(request)
                }, onDismiss = { emailExporter.dismiss(request) })
        }
    }
    if (showPreferencesExport && lifetime.checkActive() && !vault.isLocked) {
        com.fairuniversal.offlineotp.ui.vault.PreferencesExportDialog(
            inputKey = vault,
            onDismiss = { showPreferencesExport = false },
            onConfirm = {
                showPreferencesExport = false
                if (lifetime.checkActive() && !vault.isLocked) {
                    try {
                        val target = DesktopSavePicker.preferencesExport(window)
                        if (target != null && lifetime.checkActive() && !vault.isLocked)
                            preferencesExporter.submit(target, lifetime::checkActive)
                    } catch (_: Exception) { copyNotice = "The preferences destination could not be selected." }
                }
            }
        )
    }
    preferencesExporter.status?.let { status -> EntryConfirmationDialog(title = "Export preferences",
        message = when (status) {
            DesktopPreferencesExport.Status.WRITING -> "Writing portable settings only—no vault entries, passwords or authentication material. Cancel stops queued work; a write already started may finish."
            DesktopPreferencesExport.Status.SAVED -> "Exported ${preferencesExporter.count} portable settings. No vault entries, passwords or authentication material were included."
            DesktopPreferencesExport.Status.EXISTS -> "That filename already exists. Choose a new filename; nothing was overwritten."
            DesktopPreferencesExport.Status.FAILED -> "Could not export preferences. A partial settings file may remain; choose a new filename before retrying."
        }, confirmLabel = if (status == DesktopPreferencesExport.Status.WRITING) "Cancel" else "OK",
        dismissLabel = "Close", onConfirm = { preferencesExporter.dismiss() }, onDismiss = { preferencesExporter.dismiss() }) }
    val linScpExportRequest = linScpExporter.pending
    if (linScpExportRequest != null) {
        val candidates = remember(linScpExportRequest) { vault.entries().filter { it.isSshKey() || it.isPassword() }.map { it.getListId() to "[${if (it.isSshKey()) "Key" else "Session"}] ${it.getLabel()}" } }
        com.fairuniversal.offlineotp.ui.vault.LinScpExportDialog(
            inputKey = linScpExportRequest, choices = candidates.map { it.second }, busy = linScpExportRequest.busy,
            error = linScpExportRequest.failure?.let { "Export failed ($it). No entries were removed. Check the selection, password and destination; a partial file may remain." },
            onSubmit = { selected, plainText, password, confirmation ->
                if (lifetime.checkActive()) {
                    linScpSelectedIds = selected.map { candidates[it].first }.toSet()
                    linScpExporter.submit(linScpExportRequest, password, confirmation, plainText)
                }
            }, onDismiss = { linScpSelectedIds = emptySet(); linScpExporter.dismiss(linScpExportRequest) })
    }
    if (linScpExporter.saved) EntryConfirmationDialog(title = "LinSCP export", message = "LinSCP Key/Sessions saved in the selected format.",
        confirmLabel = "OK", dismissLabel = "Close", onConfirm = { linScpExporter.dismissNotice() }, onDismiss = { linScpExporter.dismissNotice() })
    val exportRequest = exporter.pending
    if (exportRequest != null) EncryptedExportDialog(inputKey = exportRequest, busy = exportRequest.busy,
        onSnapshot = { if (lifetime.checkActive()) exporter.submitSnapshot(exportRequest) },
        onMigrateAndSnapshot = { password -> if (lifetime.checkActive()) exporter.submitMigration(exportRequest, password) },
        error = when (exportRequest.failure) {
            DesktopEncryptedExport.Failure.PASSWORD -> "Enter matching, nonempty passwords."
            DesktopEncryptedExport.Failure.EXISTS -> "That filename already exists. Cancel and choose a new filename."
            DesktopEncryptedExport.Failure.EXPORT -> "Backup export failed. Full file copies require the new self-contained vault format; legacy vaults must be migrated first. A partial file may remain; choose a new filename before retrying."
            null -> null
        },
        onSubmit = { password, confirmation ->
            if (lifetime.checkActive()) exporter.submit(exportRequest, password, confirmation)
        },
        onDismiss = { exporter.dismiss(exportRequest) }, strings = backupStrings)
    if (exporter.saved) EntryConfirmationDialog(title = "Encrypted backup", message = "Encrypted backup saved.",
        confirmLabel = "OK", dismissLabel = "Close", onConfirm = { exporter.dismissNotice() }, onDismiss = { exporter.dismissNotice() })
    if (showSearchFields) {
        val allIncludes = Constants.SearchIncludes.values().toList()
        val initialSelected = allIncludes.indices.filter { allIncludes[it] in presenter.filter.searchIncludes }.toSet()
        MultiChoiceSelectionDialog(
            inputKey = presenter.filter.searchIncludes,
            title = "Search fields",
            message = VaultSentences.preferences.searchIntro,
            items = allIncludes.map { include ->
                when (include) {
                    Constants.SearchIncludes.LABEL -> "Account"
                    Constants.SearchIncludes.ISSUER -> "Issuer"
                    Constants.SearchIncludes.TAGS -> "Tags"
                }
            },
            confirmLabel = "Save",
            dismissLabel = "Cancel",
            initialSelected = initialSelected,
            onConfirm = { selected ->
                val chosen = selected.sorted().mapNotNull { allIncludes.getOrNull(it) }
                if (lifetime.checkActive() && chosen.isNotEmpty()) {
                    if (controller.trySaveSearchIncludes(chosen)) {
                        presenter.applyFilter(presenter.filter.copy(searchIncludes = chosen))
                        showSearchFields = false
                    } else {
                        copyNotice = "Could not save search fields."
                    }
                    revision++
                }
            },
            onDismiss = { showSearchFields = false; revision++ }
        )
    }
    if (appearanceOpen) AppearanceDialog(
        inputKey = "appearance",
        current = controller.savedTheme(),
        blackInAuto = controller.savedThemeBlackAuto(),
        onSave = { theme, blackAuto ->
            if (controller.trySaveAppearance(theme, blackAuto)) {
                com.fairuniversal.offlineotp.ui.theme.ForestThemeState.select(
                    com.fairuniversal.offlineotp.ui.theme.forestAppearanceFrom(theme)
                )
                com.fairuniversal.offlineotp.ui.theme.ForestThemeState.selectBlackInAuto(blackAuto)
            }
            appearanceOpen = false; revision++
        },
        onDismiss = { appearanceOpen = false; revision++ },
        strings = DesktopStrings.appearance)
    val layoutRequest = layoutSettings.pending
    if (layoutRequest != null) CardLayoutDialog(inputKey = layoutRequest, current = layoutRequest.current,
        failed = layoutRequest.failed,
        onSave = { layout ->
            layoutSettings.submit(layoutRequest, layout, lifetime::checkActive, presenter::setCardLayout)
            revision++
        },
        onDismiss = { layoutSettings.dismiss(layoutRequest); revision++ },
        hideIssuer = layoutRequest.hideIssuer,
        onSaveAppearance = { layout, hideIssuer ->
            layoutSettings.submit(layoutRequest, layout, hideIssuer, lifetime::checkActive, presenter::setAppearance)
            revision++
        },
        showPreviousToken = layoutRequest.showPreviousToken,
        tokenGroupSize = layoutRequest.tokenGroupSize,
        onSaveDisplay = { layout, hideIssuer, showPreviousToken, tokenGroupSize ->
            layoutSettings.submit(
                layoutRequest,
                layout,
                hideIssuer,
                showPreviousToken,
                tokenGroupSize,
                lifetime::checkActive,
                presenter::setDisplaySettings
            )
            revision++
        },
        showIndividualCountdowns = layoutRequest.showIndividualTimeouts,
        onSaveCardDisplay = { layout, hideIssuer, showPreviousToken, tokenGroupSize, showIndividual ->
            layoutSettings.submit(
                layoutRequest,
                layout,
                hideIssuer,
                showPreviousToken,
                tokenGroupSize,
                showIndividual,
                lifetime::checkActive,
                presenter::setDisplaySettings
            )
            revision++
        },
        labelDisplay = layoutRequest.labelDisplay,
        showThumbnails = layoutRequest.showThumbnails,
        onSaveFullDisplay = { layout, hideIssuer, showPreviousToken, tokenGroupSize, showIndividual, labelDisplay, showThumbnails ->
            layoutSettings.submit(
                layoutRequest,
                layout,
                hideIssuer,
                showPreviousToken,
                tokenGroupSize,
                showIndividual,
                labelDisplay,
                showThumbnails,
                lifetime::checkActive,
                presenter::setDisplaySettings
            )
            revision++
        },
        labelSizeSp = layoutRequest.labelSizeSp,
        highlightExpiringTokens = layoutRequest.highlightToken,
        tapSingle = layoutRequest.tapSingle,
        tapDouble = layoutRequest.tapDouble,
        onSaveCompleteDisplay = { layout, hideIssuer, showPreviousToken, tokenGroupSize, showIndividual, labelDisplay, showThumbnails, labelSizeSp, highlightToken, tapSingle, tapDouble ->
            layoutSettings.submit(
                layoutRequest,
                layout,
                hideIssuer,
                showPreviousToken,
                tokenGroupSize,
                showIndividual,
                labelDisplay,
                showThumbnails,
                labelSizeSp,
                highlightToken,
                tapSingle,
                tapDouble,
                lifetime::checkActive,
                presenter::setDisplaySettings
            )
            revision++
        },
        hideGlobalTimeout = layoutRequest.hideGlobalTimeout,
        tapToRevealTimeoutSeconds = layoutRequest.tapToRevealTimeoutSeconds,
        thumbnailSizeDp = layoutRequest.thumbnailSizeDp,
        focusSearchOnStart = layoutRequest.focusSearchOnStart,
        minimizeOnCopy = layoutRequest.minimizeOnCopy,
        onSaveSelection = { selection ->
            layoutSettings.submit(
                layoutRequest,
                selection,
                lifetime::checkActive,
                presenter::setDisplaySelection
            )
            revision++
        })
    if (showUsedTokensNotice) {
        HideableDialog(
            inputKey = "usedTokensNotice",
            title = VaultSentences.preferences.tokenUsageTitle,
            message = VaultSentences.preferences.tokenUsageMessage,
            dontShowAgainLabel = VaultSentences.preferences.dontShowAgain,
            confirmLabel = "OK",
            initialHidden = usedTokensHideForever,
            onHiddenChanged = { hidden -> usedTokensHideForever = hidden },
            onDismiss = {
                if (usedTokensHideForever && lifetime.checkActive()) {
                    controller.trySaveUsedTokensShown(true)
                }
                usedTokensHideForever = false
                showPreferencesExport = false; showUsedTokensNotice = false
                revision++
            }
        )
    }
    val timeoutRequest = autoLock.pending
    if (timeoutRequest != null) AutoLockDialog(inputKey = timeoutRequest,
        currentSeconds = timeoutRequest.currentSeconds, options = DesktopAutoLockSettings.OPTIONS,
        failed = timeoutRequest.failed,
        onSave = { seconds -> autoLock.submit(timeoutRequest, seconds, lifetime); revision++ },
        onDismiss = { autoLock.dismiss(timeoutRequest); revision++ },
        relockOnBackground = timeoutRequest.relockOnBackground,
        relockOnBackgroundLabel = "Lock immediately when window is minimized",
        strings = autoLockStrings,
        onSaveWithBackground = { seconds, relockBackground ->
            autoLock.submit(timeoutRequest, seconds, relockBackground, lifetime)
            revision++
        })
    if (moveFailed) EntryConfirmationDialog(title = "Move entry",
        message = "Could not move the entry. Its position or filter changed, or the vault could not be saved.",
        confirmLabel = "OK", dismissLabel = "Close", onConfirm = { moveFailed = false }, onDismiss = { moveFailed = false })
    val copyRequest = copier.pending
    if (copyRequest != null) EntryCopyDialog(
        fields = if (copyRequest.passwordChoiceLabels.isNotEmpty()) copyRequest.passwordChoiceLabels
        else copyRequest.fields.map { field -> when (field) {
            EntryEditor.CopyField.TOKEN_OR_NOTE -> "Code or note"
            EntryEditor.CopyField.ACCOUNT -> "Account"
            EntryEditor.CopyField.ENTRY_PASSWORD -> "Password"
            EntryEditor.CopyField.PASSWORD -> "Password"
            EntryEditor.CopyField.PASSWORD_USERNAME -> "Username"
            EntryEditor.CopyField.SSH_PUBLIC_KEY -> "Public key"
            EntryEditor.CopyField.SSH_PRIVATE_KEY -> "Private key"
            EntryEditor.CopyField.SSH_PASSWORD -> "Connection password"
            EntryEditor.CopyField.EMAIL_INCOMING_PASSWORD -> "Incoming password"
            EntryEditor.CopyField.EMAIL_OUTGOING_PASSWORD -> "Outgoing password"
        } },
        onSelect = { index ->
            if (copyRequest.passwordChoiceLabels.isNotEmpty()) {
                reportCopyOutcome(copier.copyPasswordChoice(copyRequest, index, lifetime::checkActive))
            } else {
                copyRequest.fields.getOrNull(index)?.let { performCopy(copyRequest, it) }
            }
        },
        onDismiss = { copier.dismiss(copyRequest); revision++ })
    val addRequest = creation.pending
    if (addRequest != null) {
        val addMode = when (addRequest.initialCategory) {
            com.fairuniversal.offlineotp.View.EntryListPresentation.Category.PASSWORDS -> EntryCreationMode.PASSWORD
            com.fairuniversal.offlineotp.View.EntryListPresentation.Category.EMAILS -> EntryCreationMode.EMAIL
            else -> EntryCreationMode.MANUAL
        }
        val addInitialType = when (addRequest.initialCategory) {
            com.fairuniversal.offlineotp.View.EntryListPresentation.Category.NOTES -> com.fairuniversal.offlineotp.Database.Entry.OTPType.NOTE
            com.fairuniversal.offlineotp.View.EntryListPresentation.Category.SSH_KEYS -> com.fairuniversal.offlineotp.Database.Entry.OTPType.SSH_KEY
            else -> com.fairuniversal.offlineotp.Database.Entry.OTPType.TOTP
        }
        ManualEntryDialog(
            inputKey = addRequest, artwork = artwork,
            initial = ManualEntryInput(type = addInitialType),
            initialCreationMode = addMode,
            submitNotice = "Saving pauses other edits and runs in the background. Unlock again afterwards to continue.",
            onModeChanged = { creation.clearFailure(addRequest); revision++ },
            onPasswordSubmit = { input ->
                creation.preparePassword(addRequest, input, lifetime::checkActive, ::beginCreation)
                revision++
            },
            onEmailSubmit = { input ->
                creation.prepareEmail(addRequest, input, lifetime::checkActive, ::beginCreation)
                revision++
            },
            error = when (addRequest.failure) {
                DesktopEntryCreation.Failure.INVALID_INPUT -> "Invalid entry. Check the fields and re-enter secret fields."
                DesktopEntryCreation.Failure.SAVE_FAILED -> "Could not add the entry (duplicate or save failure). Re-enter secret fields to retry."
                null -> null
            },
            onDismiss = { creation.dismiss(addRequest); revision++ },
            onSwitchToUriImport = {
                creation.dismiss(addRequest)
                if (lifetime.checkActive() && !vault.isLocked) {
                    uriImporter.open()
                }
                revision++
            },
            onSubmit = { input ->
                creation.prepare(addRequest, input, lifetime::checkActive, ::beginCreation)
                revision++
            }
        )
    }
    val editRequest = editing.pending
    if (editRequest != null && editRequest.isEmail && editRequest.emailSettings) {
        val initial = remember(editRequest) { editing.initialEmailSettings(editRequest) }
        if (initial != null) EmailSettingsDialog(
            inputKey = editRequest, initial = initial,
            failed = editRequest.failure != null,
            errorText = if (editRequest.failure != null) "Could not save email entry. Check the fields and storage; original retained." else null,
            onDismiss = { editing.dismiss(editRequest); revision++ },
            onSubmit = { input ->
                if (editing.submitEmailSettings(editRequest, input, presenter.isRevealed(editRequest.entryId), lifetime::checkActive)) {
                    revision++
                }
                revision++
            })
    }
    if (editRequest != null && editRequest.isEmail && editRequest.emailPasswords) {
        val initial = remember(editRequest) { editing.initialEmailPasswords(editRequest) }
        if (initial != null) EmailPasswordDialog(
            inputKey = editRequest, initial = initial,
            failed = editRequest.failure != null,
            errorText = if (editRequest.failure != null) "Could not save email entry. Check the fields and storage; original retained." else null,
            onDismiss = { editing.dismiss(editRequest); revision++ },
            onSubmit = { input ->
                if (editing.submitEmailPasswords(editRequest, input, presenter.isRevealed(editRequest.entryId), lifetime::checkActive)) {
                    revision++
                }
                revision++
            })
    }
    if (editRequest != null && editRequest.isEmail && !editRequest.emailSettings && !editRequest.emailPasswords) {
        val initial = remember(editRequest) { editing.initialEmailEdit(editRequest) }
        if (initial != null) com.fairuniversal.offlineotp.ui.vault.EmailEditDialog(
            inputKey = editRequest, initial = initial,
            error = if (editRequest.failure != null) "Could not save email entry. Check the fields and storage; original retained." else null,
            artwork = artwork,
            onDismiss = { editing.dismiss(editRequest); revision++ },
            onManageTags = {
                val entryId = editRequest.entryId
                editing.dismiss(editRequest)
                if (lifetime.checkActive()) entryActions.openTags(entryId, lifetime::checkActive)
                revision++
            },
            onViewDetails = {
                val entryId = editRequest.entryId
                editing.dismiss(editRequest)
                if (lifetime.checkActive()) emailDetails.open(entryId, presenter.isRevealed(entryId))
                revision++
            },
            onDelete = {
                val entryId = editRequest.entryId
                editing.dismiss(editRequest)
                if (lifetime.checkActive()) dialogs.open(VaultDialogKind.DELETE, entryId)
                revision++
            },
            onSubmit = { input ->
                if (editing.submitEmailEdit(editRequest, input, presenter.isRevealed(editRequest.entryId), lifetime::checkActive)) {
                    revision++
                }
                revision++
            })
    }
    if (editRequest != null && editRequest.isPassword) {
        val initial = remember(editRequest) { editing.initialPasswordInput(editRequest) }
        if (initial != null) PasswordEntryDialog(inputKey = editRequest, initial = initial,
            failed = editRequest.failure != null,
            artwork = artwork,
            onDismiss = { editing.dismiss(editRequest); revision++ },
            onManageTags = {
                val entryId = editRequest.entryId
                editing.dismiss(editRequest)
                if (lifetime.checkActive()) entryActions.openTags(entryId, lifetime::checkActive)
                revision++
            },
            onViewDetails = if (!initial.archiveMode) ({
                val entryId = editRequest.entryId
                editing.dismiss(editRequest)
                if (lifetime.checkActive()) {
                    entryActions.openPasswordDetails(entryId, presenter.isRevealed(entryId), lifetime::checkActive)
                }
                revision++
            }) else null,
            onExportArchive = if (initial.archiveMode) ({
                val entryId = editRequest.entryId
                editing.dismiss(editRequest)
                if (lifetime.checkActive() && archiveExporter.pending == null) {
                    try {
                        val target = DesktopSavePicker.archiveExport(window)
                        if (target != null && lifetime.checkActive() && !vault.isLocked) {
                            archiveExporter.openForEntry(entryId, target, lifetime::checkActive)
                        }
                    } catch (_: Exception) { copyNotice = "The password export destination could not be selected." }
                }
                revision++
            }) else null,
            onDelete = {
                val entryId = editRequest.entryId
                editing.dismiss(editRequest)
                if (lifetime.checkActive()) dialogs.open(VaultDialogKind.DELETE, entryId)
                revision++
            },
            onSubmit = { input ->
                if (lifetime.checkActive() && editing.submitPassword(editRequest, input, presenter.isRevealed(editRequest.entryId), lifetime::checkActive)) {
                    revision++
                }
                revision++
            })
    }
    if (editRequest != null && !editRequest.isPassword && !editRequest.isEmail) {
        val initial = remember(editRequest) { editing.initialInput(editRequest) }
        val showQr = editing.canShowQr(editRequest)
        if (initial != null) ManualEntryDialog(
            inputKey = editRequest, initial = initial, editing = true, artwork = artwork,
            error = when (editRequest.failure) {
                DesktopEntryEditing.Failure.INVALID_INPUT -> "Invalid entry. Check the fields and re-enter any secret changes."
                DesktopEntryEditing.Failure.SAVE_FAILED -> "Could not save changes. The original entry was retained; re-enter any secret changes to retry."
                null -> null
            },
            onDismiss = { entryActions.pending?.let { entryActions.dismiss(it) }; editing.dismiss(editRequest); revision++ },
            onShowQrCode = if (showQr) ({
                if (lifetime.checkActive()) {
                    entryActions.openQr(editRequest.entryId, presenter.isRevealed(editRequest.entryId), lifetime::checkActive)
                    revision++
                }
            }) else null,
            onManageTags = {
                val entryId = editRequest.entryId
                entryActions.pending?.let { entryActions.dismiss(it) }
                editing.dismiss(editRequest)
                if (lifetime.checkActive()) entryActions.openTags(entryId, lifetime::checkActive)
                revision++
            },
            onViewDetails = if (initial.type != com.fairuniversal.offlineotp.Database.Entry.OTPType.NOTE) ({
                if (lifetime.checkActive()) {
                    entryActions.openEntryDetails(editRequest.entryId, presenter.isRevealed(editRequest.entryId), lifetime::checkActive)
                    revision++
                }
            }) else null,
            onDelete = {
                val entryId = editRequest.entryId
                entryActions.pending?.let { entryActions.dismiss(it) }
                editing.dismiss(editRequest)
                if (lifetime.checkActive()) dialogs.open(VaultDialogKind.DELETE, entryId)
                revision++
            },
            onSubmit = { input ->
                if (editing.submit(editRequest, input, presenter.isRevealed(editRequest.entryId), lifetime::checkActive)) {
                    entryActions.pending?.let { entryActions.dismiss(it) }
                    revision++
                }
                revision++
            }
        )
    }
    entryActions.pending?.let { actionRequest ->
        when (actionRequest.surface) {
            DesktopEntryActions.Surface.QR -> {
                val matrix = actionRequest.qrMatrix
                if (matrix != null && presenter.isRevealed(actionRequest.entryId)) {
                    QrCodeDialog(
                        title = actionRequest.title,
                        matrixSize = matrix.size,
                        matrixBits = matrix.bits,
                        confirmLabel = "Close",
                        onDismiss = { entryActions.dismiss(actionRequest) }
                    )
                } else {
                    entryActions.dismiss(actionRequest)
                }
            }
            DesktopEntryActions.Surface.TAGS -> TagsDialog(
                inputKey = actionRequest,
                initialStates = actionRequest.tagStates,
                tagCounts = actionRequest.tagCounts,
                maxTagChars = InputPolicy.MAX_TAG_CHARS,
                title = actionRequest.title,
                onTagCreated = {},
                onSelectionConfirmed = { selectedStates ->
                    if (entryActions.submitTags(actionRequest, selectedStates, lifetime::checkActive)) {
                        revision++
                    } else if (lifetime.checkActive()) {
                        copyNotice = "Could not save tags."
                    }
                    revision++
                },
                onDismiss = { entryActions.dismiss(actionRequest) }
            )
            DesktopEntryActions.Surface.THUMBNAIL -> ThumbnailPickerDialog(
                title = actionRequest.title,
                selected = actionRequest.selectedThumbnail,
                artwork = artwork,
                unchangedLabel = "Reset to ${ThumbnailCatalog.DEFAULT_NAME}",
                onSelect = { chosen ->
                    if (entryActions.submitThumbnail(actionRequest, chosen, lifetime::checkActive)) {
                        revision++
                    } else if (lifetime.checkActive()) {
                        copyNotice = "Could not save artwork."
                    }
                    revision++
                },
                onDismiss = { entryActions.dismiss(actionRequest) }
            )
            DesktopEntryActions.Surface.COUNTER -> EntryCounterDialog(
                inputKey = actionRequest,
                initialCounter = actionRequest.initialCounter,
                title = actionRequest.title,
                inputLabel = "Counter",
                confirmLabel = "Save",
                dismissLabel = "Cancel",
                isValid = DesktopEntryActions::isValidCounter,
                onSubmit = { value ->
                    if (entryActions.submitCounter(actionRequest, value, presenter.isRevealed(actionRequest.entryId), lifetime::checkActive)) {
                        revision++
                    } else if (lifetime.checkActive()) {
                        copyNotice = "Could not update HOTP counter."
                    }
                    revision++
                },
                onDismiss = { entryActions.dismiss(actionRequest) }
            )
            DesktopEntryActions.Surface.PASSWORD_DETAILS,
            DesktopEntryActions.Surface.ENTRY_DETAILS -> {
                val details = actionRequest.detailsText
                if (details != null && presenter.isRevealed(actionRequest.entryId)) {
                    EntryDetailsDialog(
                        title = actionRequest.title,
                        body = details,
                        confirmLabel = "Close",
                        onDismiss = { entryActions.dismiss(actionRequest) }
                    )
                } else {
                    entryActions.dismiss(actionRequest)
                }
            }
        }
    }
    val request = dialogs.pending
    if (request != null) {
        VaultEntryDialog(
            request = request,
            strings = com.fairuniversal.offlineotp.ui.vault.VaultDialogStrings(
                pinTitle = "Enter PIN (unlock again after saving)",
                counterMessage = "Advance the counter only when the service asks for the next code. Unnecessary advances can put the account out of sync. Confirming dismisses other forms and saves in the background; unlock again afterwards to continue.",
                // The entry the request names, not "this account": the confirm handler deletes by the
                // same id, so the prompt and the write agree on what disappears.
                deleteMessage = deleteConfirmationMessage(vault.entryById(request.entryId)?.privacyTitle().orEmpty())),
            onDismiss = { dialogs.dismiss(request) },
            onConfirm = {
                if (request.kind == VaultDialogKind.DELETE || request.kind == VaultDialogKind.COUNTER) {
                    if (dialogs.isCurrent(request) && lifetime.checkActive() && !transactionMode) {
                        val target = vault.entryById(request.entryId)
                        if (target != null) {
                            transactionMode = true
                            quiesceForTransaction()
                            val kind = if (request.kind == VaultDialogKind.DELETE) DesktopEntryTransaction.Kind.DELETE else DesktopEntryTransaction.Kind.ADVANCE_COUNTER
                            val accepted = transaction.submit(target, kind, lifetime::checkActive) { result ->
                                transactionResult = result; revision++
                            }
                            if (!accepted && !vault.isLocked) transactionResult = DesktopEntryTransaction.Result.SAVE_FAILED
                            revision++
                        }
                    }
                } // PIN is submitted only through onPinSubmit.
            },
            onPinSubmit = { pin ->
                if (dialogs.isCurrent(request) && request.kind == VaultDialogKind.PIN && lifetime.checkActive() && !transactionMode) {
                    val target = vault.entryById(request.entryId)
                    if (target != null) {
                        transactionMode = true
                        quiesceForTransaction()
                        val accepted = transaction.submitPin(target, pin.toCharArray(), lifetime::checkActive) { result ->
                            transactionResult = result; revision++
                        }
                        if (!accepted && !vault.isLocked) transactionResult = DesktopEntryTransaction.Result.SAVE_FAILED
                        revision++
                    }
                }
            }

        )
    }
}

/** Shows a fatal-startup message without a log sink: a plain AWT dialog, or silence when headless. */
private fun showStartupFailure(message: String) {
    if (java.awt.GraphicsEnvironment.isHeadless()) return
    runCatching {
        val dialog = java.awt.Dialog(null as java.awt.Frame?, "OfflineOTP", java.awt.Dialog.ModalityType.APPLICATION_MODAL)
        val label = java.awt.Label(message)
        val ok = java.awt.Button("OK")
        ok.addActionListener { dialog.dispose() }
        dialog.layout = java.awt.FlowLayout(java.awt.FlowLayout.CENTER, 16, 16)
        dialog.add(label)
        dialog.add(ok)
        dialog.pack()
        dialog.setLocationRelativeTo(null)
        dialog.isVisible = true
    }
}

/** Wording for the controller's failure enum; the controller itself carries no UI strings. */
private fun failureText(failure: VaultController.Failure): String = when (failure) {
    VaultController.Failure.MISSING -> "No vault found in this folder."
    VaultController.Failure.AUTHENTICATION_FAILED -> VaultSentences.controller.authenticationFailed
    VaultController.Failure.CORRUPT -> "The vault file is damaged."
    VaultController.Failure.IO_FAILURE -> "The vault file could not be read or written."
    VaultController.Failure.ALREADY_EXISTS -> VaultSentences.controller.vaultAlreadyExists
    VaultController.Failure.INVALID_INPUT -> "The password was rejected."
}
