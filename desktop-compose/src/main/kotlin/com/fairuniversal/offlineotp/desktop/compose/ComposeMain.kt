package com.fairuniversal.offlineotp.desktop.compose

import com.fairuniversal.offlineotp.ui.portable.FilePickerFlow
import com.fairuniversal.offlineotp.ui.portable.FilePickerAuthority
import com.fairuniversal.offlineotp.ui.portable.FilePickerPurpose

import com.fairuniversal.offlineotp.ui.unlock.StartupPresentation
import com.fairuniversal.offlineotp.ui.unlock.StartupPresentationContent
import com.fairuniversal.offlineotp.ui.unlock.StartupSurface
import com.fairuniversal.offlineotp.ui.unlock.unlockPresentation

import com.fairuniversal.offlineotp.ui.vault.CameraCaptureRequest
import com.fairuniversal.offlineotp.ui.vault.UriImportFlowContent

import com.fairuniversal.offlineotp.ui.vault.PlaintextExportPresentation
import com.fairuniversal.offlineotp.ui.vault.PlaintextExportPresentationContent
import com.fairuniversal.offlineotp.ui.vault.CredentialExportSelection

import com.fairuniversal.offlineotp.ui.vault.EntryEditPresentation
import com.fairuniversal.offlineotp.ui.vault.EntryEditPresentationContent
import com.fairuniversal.offlineotp.ui.vault.emailSettingsPresentation
import com.fairuniversal.offlineotp.ui.vault.emailPasswordPresentation
import com.fairuniversal.offlineotp.ui.vault.emailEditPresentation
import com.fairuniversal.offlineotp.ui.vault.passwordEntryPresentation
import com.fairuniversal.offlineotp.ui.vault.manualEditPresentation

import com.fairuniversal.offlineotp.ui.portable.HardwareLaunchRoute
import com.fairuniversal.offlineotp.ui.portable.HardwareLaunchPort
import com.fairuniversal.offlineotp.ui.portable.HardwareLaunchNavigation
import com.fairuniversal.offlineotp.ui.portable.VaultTransferRoute
import com.fairuniversal.offlineotp.ui.portable.VaultTransferNavigation
import com.fairuniversal.offlineotp.ui.portable.VaultTransferNavigationPort
import com.fairuniversal.offlineotp.ui.portable.VaultModalKind
import com.fairuniversal.offlineotp.ui.portable.VaultModalNavigation
import com.fairuniversal.offlineotp.ui.portable.VaultModalPort
import com.fairuniversal.offlineotp.ui.portable.EntryEditorAction
import com.fairuniversal.offlineotp.ui.portable.EntryEditKind
import com.fairuniversal.offlineotp.ui.portable.EntryEditorRouting

import com.fairuniversal.offlineotp.ui.vault.EntryActionPresentation
import com.fairuniversal.offlineotp.ui.vault.EntryActionPresentationContent



import com.fairuniversal.offlineotp.ui.vault.ActionChooserSurface
import com.fairuniversal.offlineotp.ui.vault.ActionChooserSurfaceContent

import com.fairuniversal.offlineotp.ui.portable.VaultFailureStrings

import com.fairuniversal.offlineotp.ui.vault.PasswordChangeSurface
import com.fairuniversal.offlineotp.ui.vault.PasswordChangeSurfaceContent

import com.fairuniversal.offlineotp.ui.vault.VaultOperationNotice
import com.fairuniversal.offlineotp.ui.vault.VaultOperationNoticeContent
import com.fairuniversal.offlineotp.ui.vault.VaultAcknowledgementKind

import com.fairuniversal.offlineotp.ui.vault.BackupPasswordForm
import com.fairuniversal.offlineotp.ui.vault.ConfirmationSurface
import com.fairuniversal.offlineotp.ui.vault.ConfirmationSurfaceContent

import com.fairuniversal.offlineotp.ui.vault.ImportSurface
import com.fairuniversal.offlineotp.ui.vault.ImportSurfaceContent

import com.fairuniversal.offlineotp.ui.vault.SettingsSurface
import com.fairuniversal.offlineotp.ui.vault.SettingsSurfaceContent


import com.fairuniversal.offlineotp.desktop.control.DesktopPasswordChangeFlow
import com.fairuniversal.offlineotp.desktop.storage.DesktopStorageLocation
import com.fairuniversal.offlineotp.desktop.control.DesktopHardwareUnlock
import com.fairuniversal.offlineotp.desktop.control.DesktopHardwareEnrollment
import com.fairuniversal.offlineotp.desktop.control.PlatformUnlockKind
import com.fairuniversal.offlineotp.desktop.control.PlatformUnlocks
import com.fairuniversal.offlineotp.desktop.storage.DesktopPlatformUnlockStore
import com.fairuniversal.offlineotp.ui.vault.HardwareOperationStrings
import com.fairuniversal.offlineotp.ui.vault.HardwareSurface
import com.fairuniversal.offlineotp.desktop.control.DesktopEntryTransaction
import com.fairuniversal.offlineotp.desktop.control.DesktopHardwareRemoval
import com.fairuniversal.offlineotp.desktop.control.DesktopHardwareCopy
import com.fairuniversal.offlineotp.ui.vault.DEFAULT_HARDWARE_COPY_REQUIRE_TOUCH
import com.fairuniversal.offlineotp.ui.vault.HardwareSurfaceContent
import com.fairuniversal.offlineotp.desktop.control.DesktopHardwareOath
import com.fairuniversal.offlineotp.desktop.control.HardwareKeyManager
import com.fairuniversal.offlineotp.desktop.hardware.PcscHardwareDiscovery
import com.fairuniversal.offlineotp.desktop.storage.DesktopHardwareUnlockStore
import com.fairuniversal.offlineotp.ui.vault.PlaintextExportKind
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import com.fairuniversal.offlineotp.desktop.control.DesktopQrImageRead
import com.fairuniversal.offlineotp.desktop.qr.ScreenRegionCaptureResult
import com.fairuniversal.offlineotp.desktop.qr.ScreenRegionCaptureSession
import com.fairuniversal.offlineotp.desktop.qr.ScreenRegionQrCapture
import com.fairuniversal.offlineotp.desktop.control.DesktopEmailDetails
import com.fairuniversal.offlineotp.ui.vault.EmailDetailsDialog
import com.fairuniversal.offlineotp.desktop.control.DesktopPreferencesImport
import com.fairuniversal.offlineotp.Utilities.Constants
import com.fairuniversal.offlineotp.Utilities.PreferencesExport
import com.fairuniversal.offlineotp.desktop.control.DesktopArchiveExport
import com.fairuniversal.offlineotp.desktop.control.DesktopPasswordExport
import com.fairuniversal.offlineotp.desktop.control.DesktopEmailExport
import com.fairuniversal.offlineotp.desktop.control.DesktopPreferencesExport
import com.fairuniversal.offlineotp.desktop.control.DesktopSshBossImport
import com.fairuniversal.offlineotp.ui.vault.ImportResultKind
import com.fairuniversal.offlineotp.ui.vault.deleteConfirmationMessage
import com.fairuniversal.offlineotp.desktop.control.DesktopEmailImport
import com.fairuniversal.offlineotp.desktop.control.DesktopThunderbirdImport
import com.fairuniversal.offlineotp.desktop.control.DesktopThunderbirdExport
import com.fairuniversal.offlineotp.desktop.control.DesktopEntryActions
import com.fairuniversal.offlineotp.ui.vault.ImportResultNotice
import com.fairuniversal.offlineotp.ui.vault.HardwareEnrollmentPhase
import com.fairuniversal.offlineotp.Utilities.PasswordCsvExport
import com.fairuniversal.offlineotp.desktop.control.DesktopPasswordImport
import com.fairuniversal.offlineotp.ui.vault.PasswordImportDialog
import com.fairuniversal.offlineotp.desktop.control.DesktopUriImport
import com.fairuniversal.offlineotp.ui.vault.ImportResultNoticeContent
import com.fairuniversal.offlineotp.desktop.control.BackupCoordinator
import com.fairuniversal.offlineotp.desktop.control.DesktopEncryptedRestore
import com.fairuniversal.offlineotp.ui.vault.TransferSurfaceContent
import com.fairuniversal.offlineotp.desktop.control.DesktopSshBossExport
import com.fairuniversal.offlineotp.desktop.control.DesktopEncryptedExport
import com.fairuniversal.offlineotp.ui.vault.TransferSurface
import com.fairuniversal.offlineotp.desktop.control.DesktopLayoutSettings
import com.fairuniversal.offlineotp.ui.vault.VaultAppearance
import com.fairuniversal.offlineotp.desktop.control.DesktopAutoLockSettings
import com.fairuniversal.offlineotp.desktop.control.DesktopSessionLifetime
import com.fairuniversal.offlineotp.Utilities.BoundedInputReader
import com.fairuniversal.offlineotp.Utilities.EncryptedBackupCodec
import com.fairuniversal.offlineotp.Database.VaultJson
import com.fairuniversal.offlineotp.desktop.control.DesktopEntryCreation
import com.fairuniversal.offlineotp.desktop.control.DesktopEntryEditing
import com.fairuniversal.offlineotp.desktop.control.EntryEditor
import com.fairuniversal.offlineotp.desktop.control.DesktopUnlockOperation
import com.fairuniversal.offlineotp.desktop.control.DesktopEntryMove
import com.fairuniversal.offlineotp.desktop.control.DesktopEntryCopy
import com.fairuniversal.offlineotp.Utilities.ExpiringClipboard
import com.fairuniversal.offlineotp.ui.vault.ManualEntryDialog
import com.fairuniversal.offlineotp.ui.vault.ManualEntryInput
import com.fairuniversal.offlineotp.ui.vault.SharedAddOtpMenu
import com.fairuniversal.offlineotp.ui.portable.AddEntryMenu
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
import com.fairuniversal.offlineotp.ui.vault.SettingsFlowDialog
import com.fairuniversal.offlineotp.ui.unlock.SetupWizardState
import com.fairuniversal.offlineotp.ui.vault.VaultDialogs
import com.fairuniversal.offlineotp.ui.vault.VaultDialogKind
import com.fairuniversal.offlineotp.ui.vault.VaultEntryDialog
import com.fairuniversal.offlineotp.ui.vault.VaultClock
import com.fairuniversal.offlineotp.ui.vault.VaultPresenter
import com.fairuniversal.offlineotp.ui.vault.VaultFilter
import com.fairuniversal.offlineotp.ui.vault.VaultView
import com.fairuniversal.offlineotp.ui.vault.VaultSecondaryPage
import com.fairuniversal.offlineotp.ui.vault.VaultPageNavigation
import com.fairuniversal.offlineotp.ui.vault.VaultWorkspaceContent
import com.fairuniversal.offlineotp.ui.vault.rememberNowMillis

import java.util.concurrent.Executors
import java.awt.Toolkit
import java.awt.AWTEvent
import java.awt.Component
import java.awt.event.AWTEventListener
import com.fairuniversal.offlineotp.ui.portable.VaultSentences

/**
 * Compose Desktop entry point: the shared `:ui` screen over the existing portable vault.
 *
 * The desktop host. It renders the frame the shared
 * [VaultPresenter] builds and adds only artwork and platform wiring; every card decision (code,
 * copy, password edit, move affordances) is a value on that frame. Widgets come from `:ui`, and
 * unlocking/saving go through the same [VaultController] and [DesktopVaultState] shared engine,
 * preserving the existing vault format.
 *
 * Camera capture uses an optional local FFmpeg adapter. Shared email identity editing and entry
 * actions are wired.
 * Unsupported actions remain capability-gated rather than exposed as no-op controls.
 */
fun main() {
    val directory = DesktopStorage.defaultDirectory()
    val controller = try {
        VaultController(DesktopStorage.open(directory))
    } catch (error: Exception) {
        // The failure screen is common Compose too; only window hosting and exit stay here.
        // No vault/controller is required to render it. Headless failures still exit nonzero.
        showStartupFailure("OfflineOTP could not open its vault directory: ${error.message ?: error.javaClass.simpleName}")
        System.exit(1)
        return
    }
    application {
        // Resolve the shared theme's appearance before the window mounts so the very first frame is
        // painted from the stored setting. The desktop stores `ui_theme` (`system`, `light`, `dark`,
        // `black`); the value resolves through the shared `forestAppearanceFrom` — the same mapping
        // the iPhone applies — so `system` follows the OS via `isSystemInDarkTheme` like every build.
        // Compose has no light/dark signal on Linux and answers "not dark" there; say so, or
        // following the OS would mean a light app on every Debian desktop.
        com.fairuniversal.offlineotp.ui.theme.ForestThemeState.applyOsSupport(
            !System.getProperty("os.name").orEmpty().startsWith("Linux", ignoreCase = true))
        com.fairuniversal.offlineotp.ui.theme.ForestThemeState.applyStored(controller.savedTheme(), controller.savedThemeBlackAuto())
        // The stored per-app language, resolved before the first frame like the theme above.
        DesktopStrings.applyLanguageChoice(controller.savedLanguage())
        ComposeVaultApp(controller, DesktopStorageLocation(directory))
    }
}

/**
 * The desktop's wording: the shared Compose roster in the OS language, falling back to the English
 * defaults exactly as a locale without a resource falls back on the phone. [DesktopStrings] is the one
 * place the wording resolves, so the wording has one home and the OS locale is read once.
 */
private val passwordExportStrings get() = DesktopStrings.passwordExport
private val backupStrings get() = DesktopStrings.backup

/** The rest of the shared dialogue wording; getters so a language choice rewords open dialogs. */
private val emailDetailsStrings get() = DesktopStrings.emailDetails
private val autoLockStrings get() = DesktopStrings.autoLock
private val hardwareCopyStrings get() = DesktopStrings.hardwareCopy
private val storageLocationStrings get() = DesktopStrings.storageLocation
private val hardwareUnlockStrings get() = DesktopStrings.hardwareUnlock

@Composable
private fun ApplicationScope.ComposeVaultApp(controller: VaultController, location: DesktopStorageLocation) {
    val completionDelivery = rememberCompletionDelivery(controller)
    var session by remember { mutableStateOf<DesktopVaultState?>(null) }
    var closing by remember { mutableStateOf(false) }
    var writePendingNotice by remember { mutableStateOf(false) }
    var writeRecoveryNotice by remember { mutableStateOf(false) }
    val writeRecovery = remember(controller) { com.fairuniversal.offlineotp.ui.portable.WriteRecoveryFlow() }
    fun storageAvailable(): Boolean {
        val decision = writeRecovery.check(object : com.fairuniversal.offlineotp.ui.portable.WriteRecoveryPort {
            override fun busy() = controller.persistenceBusy
            override fun recoveryRequired() = controller.persistenceRecoveryRequired
            override fun lockSession() { session?.lock(); session = null }
            override fun sessionLocked() = session == null || session?.isLocked == true
            override fun recoverAfterLock() = controller.recoverPersistenceAfterLock(sessionLocked())
        })
        return when (decision) {
            com.fairuniversal.offlineotp.ui.portable.WriteRecoveryDecision.READY -> true
            com.fairuniversal.offlineotp.ui.portable.WriteRecoveryDecision.RELOAD_REQUIRED -> { writeRecoveryNotice = true; false }
            com.fairuniversal.offlineotp.ui.portable.WriteRecoveryDecision.WAIT -> { writePendingNotice = true; false }
        }
    }
    var enrollment by remember { mutableStateOf<DesktopHardwareEnrollment?>(null) }
    LaunchedEffect(controller) {
        while (true) {
            delay(250)
            if (controller.persistenceRecoveryRequired) storageAvailable()
        }
    }

    var enrollmentActive by remember { mutableStateOf<(() -> Boolean)?>(null) }
    var platformEnrollment by remember { mutableStateOf<DesktopHardwareEnrollment?>(null) }
    var platformEnrollmentActive by remember { mutableStateOf<(() -> Boolean)?>(null) }
    // The platform quick-unlock provider for this OS (Windows Hello, fprintd fingerprint), or
    // null where the OS offers none; created once, probed only when a surface asks.
    val platformStore = remember(location) {
        DesktopPlatformUnlockStore(java.io.File(location.dataDirectory))
    }
    val platformProvider = remember(platformStore) { PlatformUnlocks.forDesktop(store = platformStore) }
    var rekeyRevision by remember { mutableStateOf(0) }
    val rekeyWorker = remember(controller) { Executors.newSingleThreadExecutor { task -> Thread(task, "OfflineOTP rekey") } }
    val rekey = remember(controller) { DesktopPasswordChangeFlow(rekeyWorker,
        { task -> completionDelivery.dispatch(task) }, controller::changePassword, { rekeyRevision++ }) }
    // The lock page's quick-unlock opt-in, and the worker that runs the enrollment it asks for.
    //
    // Both phones ask beside the password field and enroll only after that password has opened the
    // vault; this build could only enroll from a settings page behind the vault, so someone standing
    // at the door saw no biometric unlock option and no way to create one. The request travels from
    // the unlock page to the enrollment surface here, one composition after the vault opens — the
    // same "after the password, never on a checkbox tap" rule the phones follow.
    var quickUnlockEnrollmentRequested by remember { mutableStateOf(false) }
    val quickUnlockEnrollmentWorker = remember(controller) {
        Executors.newSingleThreadExecutor { task -> Thread(task, "OfflineOTP quick unlock").apply { isDaemon = true } }
    }
    DisposableEffect(rekey) {
        onDispose {
            enrollment?.close(); platformEnrollment?.close(); rekey.close(); rekeyWorker.shutdown()
            quickUnlockEnrollmentWorker.shutdown()
        }
    }

    /**
     * The window's lock: the session and every holder of its key let go of it.
     *
     * Hoisted out of the vault branch so the enrollment the lock page asked for can lock the same
     * way the settings row does — one lock, whichever surface started the enrollment.
     */
    fun lockSession() {
        val vault = session ?: return
        vault.lock()
        session = null
        rekey.sessionLocked()
        if (enrollment?.status == HardwareEnrollmentPhase.INPUT) {
            enrollment?.close(); enrollment = null; enrollmentActive = null
        }
        if (platformEnrollment?.status == HardwareEnrollmentPhase.INPUT) {
            platformEnrollment?.close(); platformEnrollment = null; platformEnrollmentActive = null
        }
    }

    /**
     * Opens the platform quick-unlock enrollment for [vault]; [active] is the caller's authority
     * (the vault's own lifetime from the settings page, this window's from the lock page).
     */
    fun openPlatformEnrollment(vault: DesktopVaultState, active: () -> Boolean, lock: () -> Unit,
                               worker: java.util.concurrent.Executor) {
        if (storageAvailable() && enrollment == null && platformEnrollment == null &&
            rekey.operation == null && active()) {
            platformEnrollmentActive = active
            platformEnrollment = DesktopHardwareEnrollment(vault, worker,
                { task -> completionDelivery.dispatch(task) }, lock,
                enroll = { _, key, token ->
                    platformProvider?.enroll(key, token) ?: HardwareKeyManager.Result.Failed
                }, changed = { rekeyRevision++ })
        }
    }
    LaunchedEffect(session, quickUnlockEnrollmentRequested) {
        val vault = session
        if (quickUnlockEnrollmentRequested && vault != null) {
            quickUnlockEnrollmentRequested = false
            openPlatformEnrollment(vault, { !closing && !vault.isLocked && storageAvailable() },
                { lockSession() }, quickUnlockEnrollmentWorker)
        }
    }


    Window(
        onCloseRequest = {
            if (storageAvailable() && rekey.canCloseWindow && enrollment?.busy != true && platformEnrollment?.busy != true) {
                closing = true
                enrollment?.close()
                platformEnrollment?.close()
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
            // About is a page over the vault now (see VaultContent), not a dialog over the window:
            // the same surface the phone draws, version-tap easter egg included.
            run {
                @Suppress("UNUSED_VARIABLE") val observedRekeyRevision = rekeyRevision
                val vault = session
                if (vault == null && rekey.canUnlock && enrollment == null && platformEnrollment == null) {
                    DesktopUnlockContent(controller, location, window, ::storageAvailable) { loaded, enrollQuickUnlock ->
                        if (closing || !storageAvailable()) DesktopUnlockOperation.discard(loaded)
                        else {
                            session = DesktopVaultState(loaded.key).apply { load(loaded.entries) }
                            // The ticked opt-in enrolls now that the password has opened the vault.
                            if (enrollQuickUnlock) quickUnlockEnrollmentRequested = true
                        }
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
                                enrollment = DesktopHardwareEnrollment(vault, hardwareWorker, { task -> completionDelivery.dispatch(task) }, lock,
                                    enroll = { pin, key, token ->
                                        val manager = HardwareKeyManager(PcscHardwareDiscovery(), DesktopHardwareUnlockStore(java.io.File(location.dataDirectory)))
                                        try { manager.enroll(pin, key, token) } finally { manager.close() }
                                    }, changed = { rekeyRevision++ })
                            }
                        },
                        onEnrollPlatform = { active, lock, hardwareWorker ->
                            // The settings row keeps its own worker; only the lock page's request
                            // uses the one created above.
                            openPlatformEnrollment(vault, active, lock, hardwareWorker)
                        },
                        onLock = { lockSession() }
                    )
                }
                enrollment?.let { owner ->
                    HardwareSurfaceContent(HardwareSurface.EnrollmentWorkflow(inputKey = owner,
                        phase = owner.status, onSubmit = { pin ->
                            if (enrollment === owner && !closing && storageAvailable()) owner.submit(pin) { enrollmentActive?.invoke() == true }
                            else pin.fill(' ')
                        }, onDismiss = {
                            if (enrollment === owner && !owner.busy) { owner.close(); enrollment = null; enrollmentActive = null }
                        }))
                }
                platformEnrollment?.let { owner ->
                    val title = platformTitleFor(platformProvider?.kind, platformStore.read()?.kindTag, DesktopStrings.locale)
                    HardwareSurfaceContent(HardwareSurface.EnrollmentWorkflow(inputKey = owner,
                        phase = owner.status, onSubmit = { pin ->
                            if (platformEnrollment === owner && !closing && storageAvailable()) owner.submit(pin) { platformEnrollmentActive?.invoke() == true }
                            else pin.fill(' ')
                        }, onDismiss = {
                            if (platformEnrollment === owner && !owner.busy) { owner.close(); platformEnrollment = null; platformEnrollmentActive = null }
                        }, hidePinField = true,
                        title = title?.let { VaultSentences.hardware.platformEnrollTitle(it) },
                        primaryWarning = title?.let { VaultSentences.hardware.platformEnrollInfo(it) },
                        busyLabel = title?.let { VaultSentences.hardware.platformEnrollBusy(it) },
                        progress = HardwareOperationStrings(
                            enrolled = title?.let { VaultSentences.hardware.platformEnrollDone(it) } ?: HardwareOperationStrings().enrolled,
                            enrollmentUncertain = title?.let { VaultSentences.hardware.platformEnrollUncertain(it) } ?: HardwareOperationStrings().enrollmentUncertain)))
                }
                if (writeRecoveryNotice) VaultOperationNoticeContent(VaultOperationNotice.Acknowledgement(
                    kind = VaultAcknowledgementKind.WRITE_RECOVERY,
                    onDismiss = { writeRecoveryNotice = false }))
                if (writePendingNotice) VaultOperationNoticeContent(VaultOperationNotice.Acknowledgement(
                    kind = VaultAcknowledgementKind.WRITE_PENDING,
                    onDismiss = { writePendingNotice = false }))
                rekey.operation?.let { owner ->
                    PasswordChangeSurfaceContent(PasswordChangeSurface.Workflow(
                        inputKey = owner, maxFieldChars = com.fairuniversal.offlineotp.ui.portable.PortableRekeyInput.MAX_PASSWORD_CHARS,
                        phase = owner.status.toPasswordChangePhase(), onSubmit = { current, next, confirmation ->
                            if (storageAvailable()) rekey.submit(owner, current, next, confirmation)
                        },
                        onDismiss = { rekey.dismiss(owner) }))
                }
            }
        }
    }
}

/** Each locked screen gets a fresh operation; disposed-screen callbacks are terminal. */
/**
 * The platform method's title as the settings row and the lock screen speak it ("Windows
 * Hello", "fingerprint"), from this OS's provider kind when there is one, else from a stored
 * record's tag — a data directory carried between operating systems still names its record
 * honestly. Null when neither side knows a platform method.
 */
private fun platformTitleFor(providerKind: PlatformUnlockKind?, recordTag: String?, locale: String?): String? {
    val kind = providerKind ?: PlatformUnlockKind.entries.firstOrNull { it.tag == recordTag } ?: return null
    val words = com.fairuniversal.offlineotp.ui.portable.PortablePageChrome.of(locale)
    return if (kind == PlatformUnlockKind.WINDOWS_HELLO) words.windowsHelloTitle else words.fingerprintTitle
}

/**
 * A refused platform prompt as the shared quick-unlock outcome.
 *
 * The provider answers three things: `Ok`, `Failed` and `Canceled`. A record that is no longer filed
 * for this method is the phone's "no key for this vault" — the shortcut is gone, not refused — and a
 * cancelled prompt is the person choosing the password. Everything else is a refusal, which the
 * shared rule treats exactly as it treats a fingerprint that did not match.
 */
private fun platformQuickUnlockFailure(
    refusal: HardwareKeyManager.Result<*>?, recordFiled: Boolean
): com.fairuniversal.offlineotp.ui.portable.QuickUnlockFailure = when {
    !recordFiled -> com.fairuniversal.offlineotp.ui.portable.QuickUnlockFailure.MISSING
    refusal is HardwareKeyManager.Result.Canceled -> com.fairuniversal.offlineotp.ui.portable.QuickUnlockFailure.CANCELLED
    else -> com.fairuniversal.offlineotp.ui.portable.QuickUnlockFailure.FAILED
}

@Composable
private fun DesktopUnlockContent(controller: VaultController, location: DesktopStorageLocation, window: java.awt.Window, storageAvailable: () -> Boolean,
                                 onLoaded: (VaultController.Session.Loaded, Boolean) -> Unit) {
    val completionDelivery = rememberCompletionDelivery(controller)
    val hardwareEnrolled = remember(controller, location.dataDirectory) {
        try {
            DesktopHardwareUnlockStore(java.io.File(location.dataDirectory)).readEnvelope()?.let {
                it.fill(0)
                true
            } ?: false
        } catch (_: Exception) { false }
    }
    // The platform counterpart (Windows Hello, a fingerprint reader): enrolled only when a
    // record for this OS's own method is stored — a record from another OS offers nothing here.
    val platformStore = remember(location) { DesktopPlatformUnlockStore(java.io.File(location.dataDirectory)) }
    val platformProvider = remember(platformStore) { PlatformUnlocks.forDesktop(store = platformStore) }
    val platformRecord = remember(controller, location.dataDirectory) {
        runCatching { platformStore.read() }.getOrNull()
    }
    val platformEnrolled = platformRecord != null && platformProvider?.kind?.tag == platformRecord.kindTag
    val platformTitle = platformTitleFor(platformProvider?.kind, platformRecord?.kindTag, DesktopStrings.locale)
    // Whether this OS can answer at all — the same probe the settings row makes, once per page.
    val platformAvailable = remember(platformProvider) {
        platformProvider?.let { runCatching { it.isAvailable() }.getOrDefault(false) } ?: false
    }
    // What the lock page offers, by the shared quick-unlock rule rather than by this host: the
    // button when a key is filed and the device can answer, the opt-in when it could enroll.
    val quickUnlockPolicy = com.fairuniversal.offlineotp.ui.portable.QuickUnlockPolicy.shared
    // A shortcut the rule withdrew (its key is gone) is not drawn again this page.
    var platformOffered by remember(controller) { mutableStateOf(true) }
    var enrollQuickUnlock by remember(controller) { mutableStateOf(false) }
    var hardwareDialog by remember { mutableStateOf(false) }
    var failure by remember { mutableStateOf<String?>(null) }
    // Set only by a failure the shared retry policy calls terminal (no verifier, unreadable vault).
    // A wrong password never sets it: the form stays usable and the window stays open.
    var terminalFailure by remember { mutableStateOf(false) }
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
        DesktopUnlockOperation(worker, { task -> completionDelivery.dispatch(task) },
            unlock = { password ->
                if (controller.isInitialized()) controller.openVault(password) else controller.createVault(password)
            },
            onBusy = { busy = it },
            onResult = { result -> when (result) {
                is VaultController.Session.Loaded -> onLoaded(result, enrollQuickUnlock)
                is VaultController.Session.Error -> {
                    failure = failureText(result.failure)
                    terminalFailure = !com.fairuniversal.offlineotp.ui.portable.UnlockRetryPolicy.shared
                        .retryable(result.failure.toUnlockFailure())
                }
            } })
    }
    val hardwareUnlock = remember(controller) { DesktopHardwareUnlock(worker, { task -> completionDelivery.dispatch(task) },
        recover = { pin, token ->
            val manager = HardwareKeyManager(PcscHardwareDiscovery(), DesktopHardwareUnlockStore(java.io.File(location.dataDirectory)))
            try { manager.unlockWithKey(pin, token) } finally { manager.close() }
        }, open = controller::unlockWithKey, onBusy = { busy = it }, onResult = { result ->
            when (result) {
                is VaultController.Session.Loaded -> onLoaded(result, enrollQuickUnlock)
                // A hardware key that did not answer is retryable: same rule, same sentence, page stays.
                is VaultController.Session.Error -> {
                    val kind = com.fairuniversal.offlineotp.ui.portable.UnlockFailureKind.HARDWARE_FAILED
                    failure = com.fairuniversal.offlineotp.ui.portable.UnlockRetryPolicy.shared.message(kind)
                    terminalFailure = !com.fairuniversal.offlineotp.ui.portable.UnlockRetryPolicy.shared.retryable(kind)
                }
            }
        }) }
    // The platform attempt needs no dialog of ours: the OS prompt (Hello, the fingerprint
    // reader) is the confirmation, so the button submits an empty PIN the recover ignores and
    // the provider's own prompt decides. Same worker, same busy state, same retryable failure.
    // Why the platform prompt refused, when it did: `Failed` and `Canceled` both arrive as one
    // `Session.Error`, and the two read as different sentences to the person who saw the prompt.
    val platformRefusal = remember(controller, platformProvider) {
        java.util.concurrent.atomic.AtomicReference<HardwareKeyManager.Result<*>?>(null)
    }
    val platformUnlock = remember(controller, platformProvider) {
        platformProvider?.let { provider ->
            DesktopHardwareUnlock(worker, { task -> completionDelivery.dispatch(task) },
                recover = { _, token -> provider.unlock(token).also { platformRefusal.set(it) } },
                open = controller::unlockWithKey, onBusy = { busy = it }, onResult = { result ->
                    when (result) {
                        is VaultController.Session.Loaded -> onLoaded(result, enrollQuickUnlock)
                        is VaultController.Session.Error -> {
                            // A refused Hello prompt, a cancelled fingerprint, a record that went
                            // away: the shared quick-unlock rule says the page stays and what the
                            // person reads, so this host no longer calls all of it a hardware key
                            // failure (which named a FIDO PIN the platform method does not have).
                            val outcome = platformQuickUnlockFailure(platformRefusal.get(),
                                recordFiled = runCatching {
                                    platformStore.read()?.kindTag == platformProvider?.kind?.tag
                                }.getOrDefault(false))
                            failure = quickUnlockPolicy.message(outcome)
                            terminalFailure = !quickUnlockPolicy.retryable(outcome)
                            if (quickUnlockPolicy.offer(outcome) == com.fairuniversal.offlineotp.ui.portable.QuickUnlockOffer.WITHDRAW) {
                                platformOffered = false
                                enrollQuickUnlock = false
                            }
                        }
                    }
                })
        }
    }
    DisposableEffect(operation) {
        onDispose { restoreActive.set(false); platformUnlock?.close(); hardwareUnlock.close(); operation.close(); worker.shutdown() }
    }
    // First run is the shared wizard — the same steps, gate and wording Android and the iPhone
    // mount. Until now this build drew its own one-screen "create a vault" form, which is how the
    // Android flow and the desktop flow came to disagree about what first run even is.
    // No host-supplied validator: the shared default enforces the full credential baseline
    // (minimum 8, UTF-16 well-formed, confirmation match) on every build, not just Android.
    val setup = remember(controller) { SetupWizardState() }
    val restorePicker = remember(controller) { FilePickerFlow(object : FilePickerAuthority {
        override fun generation() = 0L // No vault session exists during first-run restoration.
        override fun authorized() = restoreActive.get() && restoreOpen && !busy && !restoreBusy &&
            !hardwareDialog && !controller.isInitialized() && storageAvailable()
    }) }
    DisposableEffect(restorePicker) { onDispose { restorePicker.close() } }
    LaunchedEffect(busy, restoreBusy, hardwareDialog, failure, restoreError) {
        setup.render(busy = busy || restoreBusy || hardwareDialog, completed = false)
        setup.renderRestore(restoring = busy || restoreBusy || hardwareDialog,
            notice = if (busy || restoreBusy || hardwareDialog) "" else (failure ?: restoreError ?: ""))
    }
    StartupPresentationContent(StartupPresentation(
        creating = !controller.isInitialized(),
        setup = {
            StartupSurface.Setup(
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
                onFinish = {},
                // First run carries the language choice too: the settings page that holds the same
                // row is behind the vault this wizard has not created yet. Saving rewords the open
                // window (DesktopStrings is Compose state), so the wizard switches language in
                // place and the choice is already stored when the vault is created.
                language = com.fairuniversal.offlineotp.ui.unlock.SharedLanguageSelection(
                    selected = controller.savedLanguage(),
                    onChoose = { value ->
                        if (controller.trySaveLanguage(value)) DesktopStrings.applyLanguageChoice(value)
                    }))
        },
        unlock = {
            unlockPresentation(strings = DesktopStrings.vault, locale = DesktopStrings.locale,
                error = if (hardwareDialog) null else failure,
                busy = busy || hardwareDialog,
                hint = location.dataDirectory,
                hostCanSubmit = !terminalFailure,
                onSecurityKeyUnlock = if (hardwareEnrolled) ({ if (!busy && storageAvailable()) { failure = null; hardwareDialog = true } }) else null,
                onBiometric = if (quickUnlockPolicy.offered(platformAvailable, platformEnrolled) &&
                    platformOffered && platformUnlock != null) ({
                        if (!busy && !hardwareDialog && storageAvailable()) { failure = null; platformUnlock.submit(CharArray(0)) }
                    }) else null,
                biometricLabel = if (quickUnlockPolicy.offered(platformAvailable, platformEnrolled) && platformOffered) platformTitle?.let { com.fairuniversal.offlineotp.ui.unlock.UnlockWordingResolver.biometricUnlockLabel(it, DesktopStrings.locale) } else null,
                onSubmit = { password ->
                    if (!busy && !hardwareDialog && !terminalFailure && storageAvailable()) {
                        failure = null
                        operation.submit(password)
                    }
                    Unit
                })
                // The phones' opt-in, beside the field: an intent only — the enrollment runs after
                // the password opens the vault, never on the tap. The projection states the page;
                // this host, which can compose, puts the choice on it.
                .withCredentialOptions(
                    if (quickUnlockPolicy.canEnroll(platformAvailable, platformEnrolled) && platformTitle != null) ({
                        com.fairuniversal.offlineotp.ui.unlock.BiometricEnrollmentOption(
                            label = com.fairuniversal.offlineotp.ui.unlock.UnlockWordingResolver.of(DesktopStrings.locale).biometricEnrollLabel,
                            checked = enrollQuickUnlock,
                            enabled = !busy && !hardwareDialog) { enrollQuickUnlock = it }
                    }) else null)
        }
    ))
    if (restoreOpen) TransferSurfaceContent(TransferSurface.NewVault(
        backupName = restoreFile?.name,
        busy = restoreBusy,
        error = restoreError,
        onChooseBackup = {
            restorePicker.select(FilePickerPurpose.OPEN_ENCRYPTED_BACKUP,
                { DesktopSavePicker.openEncryptedBackup(window) }, { restoreFile = it }, { restoreError = it })
        },
        onRestore = { _, _, _ -> },
        // The wizard still holds the password the user just typed; do not make them type it twice.
        knownNewPassword = setup.passwordSnapshot(),
        onRestoreSelected = { backupPassword, newPassword, confirmation, format ->
            val source = restoreFile
            val admissionError = com.fairuniversal.offlineotp.ui.portable.PortableNewVaultRestoreInput.admissionError(
                com.fairuniversal.offlineotp.ui.portable.PortableNewVaultRestoreContext(
                    0, controller.isInitialized(), false, source != null, restoreActive.get() && storageAvailable()),
                backupPassword, newPassword, confirmation, format, VaultSentences.controller)
            if (admissionError != null || source == null) {
                restoreError = admissionError ?: VaultSentences.controller.newVaultReselect
            } else {
                restoreBusy = true; restoreError = null
                try {
                    worker.execute {
                        var imported: ArrayList<com.fairuniversal.offlineotp.Database.Entry>? = null
                        var result: VaultController.Session? = null
                        com.fairuniversal.offlineotp.ui.portable.FirstRunRestoreExecution().execute(
                            object : com.fairuniversal.offlineotp.ui.portable.FirstRunRestoreExecutionPort {
                                override fun generation() = 0L // This disposed setup screen cannot acquire another session.
                                override fun permitted() = restoreActive.get()
                                override fun destinationEmpty() = !controller.isInitialized()
                                override fun decode(): com.fairuniversal.offlineotp.ui.portable.FirstRunRestoreDecoded {
                                    val bytes = source.inputStream().use {
                                        BoundedInputReader.read(it, BoundedInputReader.MAX_DOCUMENT_BYTES)
                                    }
                                    val document = try { EncryptedBackupCodec.openSelected(backupPassword, bytes, format) }
                                        finally { bytes.fill(0) }
                                    imported = VaultJson.stringToEntries(document)
                                    return com.fairuniversal.offlineotp.ui.portable.FirstRunRestoreDecoded(
                                        imported!!.size, imported!!.toHashSet().size == imported!!.size)
                                }
                                override fun install(): Boolean {
                                    check(restoreActive.get() && !controller.isInitialized())
                                    result = controller.createVault(newPassword, imported!!)
                                    return result is VaultController.Session.Loaded
                                }
                                override fun releaseDecoded() {
                                    imported?.forEach { it.destroy() }; imported?.clear(); imported = null
                                }
                            })
                        val delivered = result
                        val deliverRestore = Runnable {
                            if (!restoreActive.get()) {
                                if (delivered is VaultController.Session.Loaded) DesktopUnlockOperation.discard(delivered)
                            } else {
                                restoreBusy = false
                                when (delivered) {
                                    is VaultController.Session.Loaded -> {
                                        restoreOpen = false; restoreFile = null
                                        // A restored first-run vault carries the opt-in the person
                                        // ticked before it existed, exactly as a created one does.
                                        onLoaded(delivered, enrollQuickUnlock)
                                    }
                                    else -> restoreError = VaultSentences.controller.newVaultRestoreFailed
                                }
                            }
                        }
                        val discardRestore = {
                            if (delivered is VaultController.Session.Loaded) DesktopUnlockOperation.discard(delivered)
                        }
                        try { completionDelivery.dispatch(deliverRestore, discardRestore) }
                        catch (_: Exception) { discardRestore() }
                    }
                } catch (_: Exception) {
                    restoreBusy = false; restoreError = VaultSentences.controller.newVaultRestoreFailed
                }
            }
        },
        onDismiss = { if (!restoreBusy) { restoreOpen = false; restoreFile = null; restoreError = null } }
    ))
    if (hardwareDialog) HardwareSurfaceContent(HardwareSurface.Unlock(busy = busy, error = failure,
        onSubmit = { pin -> if (!busy && storageAvailable()) { failure = null; hardwareUnlock.submit(pin) } else pin.fill(' ') },
        onDismiss = { if (!busy) { hardwareDialog = false; failure = null } },
        onCancel = {
            // Abandoning a wait the key may never answer is what the phone's busy dialog and the iOS
            // transport dialog both allow; anything the worker still recovers is discarded there.
            if (hardwareUnlock.cancel()) { hardwareDialog = false; failure = null }
        },
        strings = hardwareUnlockStrings))
}

@Composable
private fun VaultContent(controller: VaultController, vault: DesktopVaultState, window: java.awt.Window, location: DesktopStorageLocation, onEnrollHardware: (() -> Boolean, () -> Unit, java.util.concurrent.Executor) -> Unit, onEnrollPlatform: (() -> Boolean, () -> Unit, java.util.concurrent.Executor) -> Unit, onChangePassword: (() -> Boolean, () -> Unit) -> Unit, onLock: () -> Unit) {
    val completionDelivery = rememberCompletionDelivery(vault)
    val strings = DesktopStrings.vault
    val initialFilter = remember(vault) {
        VaultFilter(
            searchIncludes = controller.savedSearchIncludes(),
            category = EntryListPresentation.Category.OTP)
    }
    var revision by remember(vault) { mutableStateOf(0) }
    val exportWorker = remember(vault) {
        Executors.newSingleThreadExecutor { task -> Thread(task, "OfflineOTP backup").apply { isDaemon = true } }
    }
    val exporter = remember(vault) { DesktopEncryptedExport(vault, exportWorker,
        { task -> completionDelivery.dispatch(task) }, { revision++ }, rawSnapshot = { key ->
            controller.vaultSnapshot(key) ?: error("The vault is busy or unavailable")
        }) }
    var sshBossSelectedIds by remember(vault) { mutableStateOf<Set<Long>>(emptySet()) }
    val sshBossExporter = remember(vault) { DesktopEncryptedExport(vault, exportWorker,
        { task -> completionDelivery.dispatch(task) }, { revision++ }, seal = DesktopSshBossExport::seal,
        snapshot = { DesktopSshBossExport.snapshot(vault, sshBossSelectedIds) }, plainSeal = DesktopSshBossExport::plain) }
    // The platform quick-unlock record for this data directory and the provider for this OS
    // (Windows Hello / fprintd fingerprint), created once; construction does no I/O, and the
    // availability probe runs inside the remembered facts below, once per vault generation.
    val platformStore = remember(location) { DesktopPlatformUnlockStore(java.io.File(location.dataDirectory)) }
    val platformProvider = remember(platformStore) { PlatformUnlocks.forDesktop(store = platformStore) }
    val hardwareRemoval = remember(vault) { DesktopHardwareRemoval(vault, exportWorker,
        { task -> completionDelivery.dispatch(task) },
        { DesktopHardwareUnlockStore(java.io.File(location.dataDirectory)).removeEnvelope() }, { revision++ }) }
    val platformRemoval = remember(vault) { DesktopHardwareRemoval(vault, exportWorker,
        { task -> completionDelivery.dispatch(task) },
        {
            val record = platformStore.read()
            if (record != null) platformProvider?.discard(record)
            platformStore.remove()
        }, { revision++ }) }
    val hardwareCopy = remember(vault) { DesktopHardwareCopy(vault, exportWorker,
        { task -> completionDelivery.dispatch(task) }, { revision++ }, copy = { pin, entry, token ->
            val manager = HardwareKeyManager(PcscHardwareDiscovery(), DesktopHardwareUnlockStore(java.io.File(location.dataDirectory)))
            // This host hides the require-touch checkbox, so it copies with the shared default rather
            // than a literal of its own.
            try { manager.copyEntryToKey(pin?.takeIf { it.isNotEmpty() }, entry,
                requireTouch = DEFAULT_HARDWARE_COPY_REQUIRE_TOUCH, token = token) } finally { manager.close() }
        }) }
    val hardwareOath = remember(vault) { DesktopHardwareOath(vault, exportWorker,
        { task -> completionDelivery.dispatch(task) }, { revision++ },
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
        { task -> completionDelivery.dispatch(task) }, { revision++ }) }
    val passwordExporter = remember(vault) { DesktopPasswordExport(vault, exportWorker,
        { task -> completionDelivery.dispatch(task) }, { revision++ }) }
    val emailExporter = remember(vault) { DesktopEmailExport(vault, exportWorker,
        { task -> completionDelivery.dispatch(task) }, { revision++ }) }
    val thunderbirdExporter = remember(vault) { DesktopThunderbirdExport(vault, exportWorker,
        { task -> completionDelivery.dispatch(task) }, { revision++ }) }
    val preferencesExporter = remember(vault) { DesktopPreferencesExport(vault, exportWorker,
        { task -> completionDelivery.dispatch(task) }, controller::exportPreferences, { revision++ }) }
    val preferencesImporter = remember(vault) { DesktopPreferencesImport(vault, exportWorker,
        { task -> completionDelivery.dispatch(task) }, { revision++ }, controller::importPreferences) }
    val restorer = remember(vault) { DesktopEncryptedRestore(vault, exportWorker,
        { task -> completionDelivery.dispatch(task) }, { revision++ }, BackupCoordinator(controller, vault)::restoreEntries) }
    val passwordImporter = remember(vault) { DesktopPasswordImport(vault, exportWorker,
        { task -> completionDelivery.dispatch(task) }, { revision++ }, EntryEditor(controller, vault)::importEntries) }
    val emailImporter = remember(vault) { DesktopEmailImport(vault, exportWorker,
        { task -> completionDelivery.dispatch(task) }, { revision++ }, EntryEditor(controller, vault)::importEntries) }
    val thunderbirdImporter = remember(vault) { DesktopThunderbirdImport(vault, exportWorker,
        { task -> completionDelivery.dispatch(task) }, { revision++ }, EntryEditor(controller, vault)::importEntries) }
    val sshBossImporter = remember(vault) { DesktopSshBossImport(vault, exportWorker,
        { task -> completionDelivery.dispatch(task) }, { revision++ }, EntryEditor(controller, vault)::importEntries) }
    val uriImporter = remember(vault) { DesktopUriImport(vault, BackupCoordinator(controller, vault)) }
    val imageReader = remember(vault) { DesktopQrImageRead(exportWorker,
        { task -> completionDelivery.dispatch(task) }, { revision++ }) }
    val windowVisibilityGuard = remember(vault) { WindowVisibilityGuard(window) }
    val screenRegionCapture = remember(vault) {
        ScreenRegionCaptureSession(
            capture = { bounds -> ScreenRegionQrCapture.capture(bounds) },
            selectorFactory = { bounds, snapshot, callback ->
                AwtScreenRegionSelector(bounds, snapshot, callback)
            },
            beforeCapture = windowVisibilityGuard::hide,
            afterCapture = windowVisibilityGuard::restore
        )
    }
    DisposableEffect(screenRegionCapture) {
        onDispose { screenRegionCapture.close(); windowVisibilityGuard.restore() }
    }
    val scheduler = remember(vault) { AwtScheduler() }
    val automaticBackup = remember(vault) { com.fairuniversal.offlineotp.desktop.control.DesktopAutomaticBackup(
        vault, scheduler, exportWorker, { task -> completionDelivery.dispatch(task) }, { revision++ },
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
    var automaticBackupFolder by remember(vault) {
        mutableStateOf(controller.savedBackupFolder().ifBlank { location.dataDirectory })
    }
    var automaticBackupMinutes by remember(vault) { mutableStateOf(com.fairuniversal.offlineotp.ui.portable.PortableAutomaticBackupPolicy.DEFAULT_MINUTES) }
    var automaticBackupRetention by remember(vault) { mutableStateOf(com.fairuniversal.offlineotp.ui.portable.PortableAutomaticBackupPolicy.DEFAULT_RETENTION) }
    var showAutomaticBackup by remember(vault) { mutableStateOf(false) }
    val clipboard = remember(vault) { ExpiringClipboard(scheduler, AwtClipboard) }
    val copier = remember(vault) { DesktopEntryCopy(vault, EntryEditor(controller, vault), clipboard) }
    val mover = remember(vault) { DesktopEntryMove(vault, EntryEditor(controller, vault)::move) }
    var showStorageLocation by remember(vault) { mutableStateOf(false) }
    var cameraInput by remember(vault) { mutableStateOf(false) }
    // Non-null only while the desktop one-shot screen-region selector owns a snapshot.
    var screenCaptureOwner by remember(vault) { mutableStateOf<Any?>(null) }
    // Screen-region failure kind, so the import form words it apart from file-image and camera failures.
    var screenRegionFailure by remember(vault) { mutableStateOf<ImportSurface.RegionFailureKind?>(null) }
    var showSearchFields by remember(vault) { mutableStateOf(false) }
    var showPreferencesExport by remember(vault) { mutableStateOf(false) }
    var preferencesDisclosure by remember(vault) {
        mutableStateOf<com.fairuniversal.offlineotp.ui.portable.PreferencesExportDisclosure?>(null)
    }
    DisposableEffect(preferencesDisclosure) {
        val opened = preferencesDisclosure
        onDispose { opened?.close() }
    }
    var moveFailure by remember(vault) { mutableStateOf<VaultAcknowledgementKind?>(null) }
    var copyNotice by remember(vault) { mutableStateOf<String?>(null) }
    // A transient notice is transient on the desktop too: the same lifetime as the phone and the
    // iPhone, from the shared contract. A failure that offers its own dismissal keeps it.
    LaunchedEffect(copyNotice) {
        if (copyNotice != null) {
            delay(com.fairuniversal.offlineotp.ui.vault.SharedFeedback.DURATION_MS)
            copyNotice = null
        }
    }
    val pageNavigation = remember(vault) { VaultPageNavigation() }
    DisposableEffect(pageNavigation) { onDispose { pageNavigation.close() } }
    // About is a page over the vault, as on the phone; the version-tap celebration and its
    // special-features confirmation keep the phone's counters and words.
    val buildVersion = remember(vault) {
        object {}.javaClass.getResourceAsStream("/offlineotp-build-version.txt")
            ?.bufferedReader(Charsets.UTF_8)?.use { it.readText().trim() } ?: VaultSentences.preferences.buildUnavailable
    }
    // The one settings dialog (the shared flows the phone's settings page opens), or null.
    var settingsDialog by remember(vault) { mutableStateOf<SettingsFlowDialog?>(null) }
    var appearanceFlow by remember(vault) { mutableStateOf<com.fairuniversal.offlineotp.ui.portable.AppearanceFlow?>(null) }
    val creation = remember(vault) { DesktopEntryCreation(vault) }
    val emailDetails = remember(vault) { DesktopEmailDetails(vault) }
    val editing = remember(vault) { DesktopEntryEditing(vault, EntryEditor(controller, vault)::replace) }
    val entryActions = remember(vault) { DesktopEntryActions(vault, { proposed -> controller.save(vault.key, proposed) }, { revision++ }) }
    val layoutSettings = remember(vault) { DesktopLayoutSettings.from(vault, controller) }
    val autoLock = remember(vault) {
        DesktopAutoLockSettings(
            vault,
            controller::savedInactivityLockSeconds,
            controller::trySaveAutoLockSettings,
            controller::savedRelockOnBackground
        )
    }
    val transactionHolder = remember(vault) { arrayOfNulls<DesktopEntryTransaction>(1) }
    val lifetimeHolder = remember(vault) { arrayOfNulls<DesktopSessionLifetime>(1) }
    val presenterHolder = remember(vault) { arrayOfNulls<VaultPresenter>(1) }
    val screenRegionCaptureStarter = remember(vault) { arrayOfNulls<(DesktopUriImport.Request) -> Unit>(1) }

    /** Revoke a pending selector before closing its import or ending the vault session. */
    fun cancelScreenRegionCapture() {
        val hadCapture = screenCaptureOwner != null
        screenCaptureOwner = null
        screenRegionFailure = null
        screenRegionCapture.cancel()
        windowVisibilityGuard.restore()
        if (hadCapture) revision++
    }

    var transactionMode by remember(vault) { mutableStateOf(false) }
    var transactionResult by remember(vault) { mutableStateOf<DesktopEntryTransaction.Result?>(null) }
    val dialogs = remember(vault) { VaultDialogs { revision++ } }
    val modalNavigation = remember(vault) { VaultModalNavigation(object : VaultModalPort {
        override fun generation() = vault.generation
        override fun authorized() = lifetimeHolder[0]?.checkActive() == true && !vault.isLocked
        override fun dismiss(kind: VaultModalKind) {
            when (kind) {
                VaultModalKind.CREATE -> creation.pending?.let { creation.dismiss(it) }
                VaultModalKind.EDIT -> editing.pending?.let { editing.dismiss(it) }
                VaultModalKind.DETAILS -> emailDetails.pending?.let { emailDetails.dismiss(it) }
                VaultModalKind.COPY -> copier.pending?.let { copier.dismiss(it) }
                VaultModalKind.ACTIONS -> entryActions.pending?.let { entryActions.dismiss(it) }
                VaultModalKind.CONFIRM -> dialogs.pending?.let { dialogs.dismiss(it) }
                VaultModalKind.AUTO_LOCK -> autoLock.pending?.let { autoLock.dismiss(it) }
                VaultModalKind.LAYOUT -> layoutSettings.pending?.let { layoutSettings.dismiss(it) }
                VaultModalKind.TRANSFER, VaultModalKind.HARDWARE -> Unit // Native workers are not ephemeral form cleanup.
                VaultModalKind.SEARCH -> showSearchFields = false
                VaultModalKind.APPEARANCE -> { appearanceFlow?.close(); appearanceFlow = null }
                VaultModalKind.STORAGE -> showStorageLocation = false
                // The desktop reaches the language choice through the settings page's rows, not a
                // vault modal, so there is no window of its own to retire here.
                VaultModalKind.LANGUAGE -> Unit
                VaultModalKind.BACKUP -> { automaticBackup.close(); showAutomaticBackup = false }
                VaultModalKind.SETTINGS_FLOW -> {
                    settingsDialog?.close(); settingsDialog = null; revision++
                }
            }
        }
        override fun clearFeedback() { copyNotice = null; moveFailure = null }
    }) }
    DisposableEffect(modalNavigation) { onDispose { modalNavigation.close() } }
    val hardwareNavigationHolder = remember(vault) { arrayOfNulls<HardwareLaunchNavigation>(1) }
    val transferNavigation = remember(vault) { VaultTransferNavigation(object : VaultTransferNavigationPort {
        override fun generation() = vault.generation
        override fun authorized() = lifetimeHolder[0]?.checkActive() == true && !vault.isLocked
        override fun activeRoutes(): Set<VaultTransferRoute> = buildSet {
            if (exporter.pending != null) add(VaultTransferRoute.BACKUP_EXPORT)
            if (sshBossExporter.pending != null) add(VaultTransferRoute.SSHBOSS_EXPORT)
            if (restorer.pending != null) add(VaultTransferRoute.RESTORE)
            if (uriImporter.pending != null) add(VaultTransferRoute.URI_IMPORT)
            if (passwordImporter.pending != null) add(VaultTransferRoute.PASSWORD_IMPORT)
            if (emailImporter.pending != null) add(VaultTransferRoute.EMAIL_IMPORT)
            if (thunderbirdImporter.pending != null) add(VaultTransferRoute.THUNDERBIRD_IMPORT)
            if (sshBossImporter.pending != null) add(VaultTransferRoute.SSHBOSS_IMPORT)
            if (archiveExporter.pending != null) add(VaultTransferRoute.ARCHIVE_EXPORT)
            if (passwordExporter.pending != null) add(VaultTransferRoute.PASSWORD_EXPORT)
            if (emailExporter.pending != null) add(VaultTransferRoute.EMAIL_EXPORT)
            if (thunderbirdExporter.pending != null) add(VaultTransferRoute.THUNDERBIRD_EXPORT)
            if (preferencesExporter.pending != null || showPreferencesExport) add(VaultTransferRoute.PREFERENCES_EXPORT)
            if (preferencesImporter.pending != null) add(VaultTransferRoute.PREFERENCES_IMPORT)
        }
        override fun hardwareActive() = hardwareNavigationHolder[0]?.occupied == true
        override fun retireForms() = modalNavigation.open(VaultModalKind.TRANSFER) {}
    }) }
    DisposableEffect(transferNavigation) { onDispose { transferNavigation.close() } }
    val hardwareNavigation = remember(vault) { HardwareLaunchNavigation(object : HardwareLaunchPort {
        override fun generation() = vault.generation
        override fun authorized() = lifetimeHolder[0]?.checkActive() == true && !vault.isLocked
        override fun activeRoutes(): Set<HardwareLaunchRoute> = buildSet {
            if (hardwareRemoval.pending != null) add(HardwareLaunchRoute.REMOVE)
            if (platformRemoval.pending != null) add(HardwareLaunchRoute.PLATFORM_REMOVE)
            if (hardwareCopy.pending != null) add(HardwareLaunchRoute.COPY)
            if (hardwareOath.pending != null) add(HardwareLaunchRoute.OATH)
        }
        override fun transferActive() = transferNavigation.occupied
        override fun retireForms() = modalNavigation.open(VaultModalKind.HARDWARE) {}
    }) }
    hardwareNavigationHolder[0] = hardwareNavigation
    DisposableEffect(hardwareNavigation) { onDispose { hardwareNavigation.close(); hardwareNavigationHolder[0] = null } }
    // The stored card display, read once per session through the one adapter that maps it to render
    // inputs. The host used to seed `cardLayout` here and then push fourteen more fields through a
    // second list; two lists is how the desktop and the phone came to draw different cards from the
    // same vault.
    val storedDisplay = remember(vault) { layoutSettings.storedSelection() }
    val presenter = remember(vault) {
        VaultPresenter(
            projection = vault.projection,
            initialFilter = initialFilter,
            appearance = VaultAppearance.from(storedDisplay),
            addEntry = {
                // A form, always: an otpauth:// link is imported from the tools menu.
                modalNavigation.open(VaultModalKind.CREATE) { creation.open(presenterHolder[0]?.filter?.category) }
                revision++
            },
            editEntry = { card ->
                modalNavigation.open(VaultModalKind.EDIT) { editing.open(card.id) }
                revision++
            },
            editCounter = { card ->
                modalNavigation.open(VaultModalKind.ACTIONS) {
                    entryActions.openCounter(card.id, card.revealed) { lifetimeHolder[0]?.checkActive() == true }
                }
                revision++
            },
            advanceCounter = { card -> modalNavigation.open(VaultModalKind.CONFIRM) { dialogs.open(VaultDialogKind.COUNTER, card.id) }; Unit },
            enterPin = { card -> modalNavigation.open(VaultModalKind.CONFIRM) { dialogs.open(VaultDialogKind.PIN, card.id) }; Unit },
            deleteEntry = { card -> modalNavigation.open(VaultModalKind.CONFIRM) { dialogs.open(VaultDialogKind.DELETE, card.id) }; Unit },
            lockVault = {
                automaticBackup.close(); showAutomaticBackup = false
                showStorageLocation = false
                showSearchFields = false
                showPreferencesExport = false
                transactionHolder[0]?.close()
                entryActions.close()
                emailDetails.close()
                sshBossImporter.close()
                emailImporter.close()
                thunderbirdImporter.close()
                passwordImporter.close()
                screenCaptureOwner = null
                screenRegionCapture.cancel()
                windowVisibilityGuard.restore()
                imageReader.close()
                uriImporter.close()
                restorer.close()
                preferencesImporter.close()
                hardwareRemoval.close(); hardwareCopy.close(); hardwareOath.close(); platformRemoval.close(); archiveExporter.close(); passwordExporter.close(); emailExporter.close(); thunderbirdExporter.close(); preferencesExporter.close()
                sshBossExporter.close()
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
            setRevealed = { ids, visible ->
                // While a transaction is being written the vault must not change under it; the clock
                // asks again on the next frame.
                if (vault.isLocked || controller.persistenceBusy || lifetimeHolder[0]?.checkActive() == false) false
                else {
                    val saved = EntryEditor(controller, vault).setDetailsVisible(ids, visible)
                    if (!saved && !vault.isLocked) copyNotice = VaultSentences.controller.visibilitySaveFailed
                    saved
                }
            },
            openEntry = {
                editing.pending?.entryId ?: emailDetails.pending?.entryId ?: entryActions.pending?.entryId
                    ?: copier.pending?.entryId ?: dialogs.pending?.entryId
            }
        ).also {
            it.setDisplaySelection(storedDisplay)
            presenterHolder[0] = it
        }
    }
    val lifetime = remember(presenter) {
        DesktopSessionLifetime(scheduler, controller.savedInactivityLockSeconds(), startImmediately = false) {
            presenter.lock() // Invalidates callbacks and dialogs before destroying the owned vault.
        }.also { lifetimeHolder[0] = it }
    }

    /** Resume the stored automatic-backup configuration into the live session (unlock, re-enable,
     * or after a settings flow rewrote the record). False when nothing is configured or resumable. */
    fun resumeAutomaticBackup(): Boolean {
        if (vault.isLocked) return false
        val config = runCatching { automaticBackupStore.load(vault.key) }.getOrNull() ?: return false
        return config.use { loaded ->
            automaticBackupFolder = loaded.folder
            automaticBackupMinutes = loaded.minutes
            automaticBackupRetention = loaded.keep
            automaticVaultCopyMode = loaded.vaultCopy
            when {
                loaded.vaultCopy -> automaticBackup.configureSnapshots(
                    java.io.File(loaded.folder), loaded.minutes, loaded.keep)
                loaded.password.isEmpty() -> false
                else -> automaticBackup.configure(java.io.File(loaded.folder),
                    loaded.password.copyOf(), loaded.password.copyOf(), loaded.minutes, loaded.keep)
            }
        }
    }

    /** Rebuild the live backup session from the stored record after a settings flow changed it. */
    fun refreshAutomaticBackupSession() {
        if (!lifetime.checkActive() || vault.isLocked || !automaticBackup.enabled) return
        automaticBackup.disable()
        resumeAutomaticBackup()
    }

    /** Persist a new separate backup password into the stored configuration. */
    fun saveSeparateBackupPassword(value: String): Boolean {
        if (!lifetime.checkActive() || vault.isLocked) return false
        return try {
            val config = automaticBackupStore.load(vault.key) ?: return false
            config.use { loaded ->
                automaticBackupStore.save(vault.key,
                    com.fairuniversal.offlineotp.desktop.storage.DesktopAutomaticBackupStore.Configuration(
                        loaded.folder, value.toCharArray(), loaded.minutes, loaded.keep, vaultCopy = false))
            }
            true
        } catch (_: Exception) { false }
    }

    /** Point automatic backups at [folder]: the stored configuration when there is one, else the
     * remembered default the configuration dialog starts from. */
    fun applyBackupFolder(folder: String) {
        if (!lifetime.checkActive() || vault.isLocked) return
        var applied = false
        try {
            val config = automaticBackupStore.load(vault.key)
            if (config == null) {
                applied = controller.trySaveBackupFolder(folder)
            } else config.use { loaded ->
                automaticBackupStore.save(vault.key,
                    com.fairuniversal.offlineotp.desktop.storage.DesktopAutomaticBackupStore.Configuration(
                        folder, loaded.password.copyOf(), loaded.minutes, loaded.keep, loaded.vaultCopy))
                applied = true
            }
        } catch (_: Exception) { applied = false }
        if (applied && lifetime.checkActive() && !vault.isLocked) {
            automaticBackupFolder = folder
            if (automaticBackup.enabled) refreshAutomaticBackupSession()
            revision++
        }
    }

    fun pickBackupFolder() {
        if (!lifetime.checkActive() || vault.isLocked) return
        val picked = DesktopSavePicker.chooseFolder(window,
            java.io.File(automaticBackupFolder).takeIf { it.isDirectory }) ?: return
        applyBackupFolder(picked.absolutePath)
    }

    /**
     * Re-read the stored selection after a settings flow, a card-display save or a preference import
     * rewrote it. It goes through the same `storedSelection()` the session started with, so a reload
     * can never apply a different field set than a fresh launch did.
     */
    fun refreshDisplaySettings() {
        presenter.setDisplaySelection(layoutSettings.storedSelection())
    }

    val automaticBackupAccess = DesktopAutomaticBackupAccess(
        ready = { automaticBackupStore.exists },
        mode = { if (automaticBackup.enabled) "all_edits" else "off" },
        applyMode = { word ->
            if (!lifetime.checkActive() || vault.isLocked) false
            else if (word == "off") { automaticBackup.disable(); true }
            else if (automaticBackup.enabled) true
            else if (!automaticBackupStore.exists) false
            else resumeAutomaticBackup()
        },
        keep = {
            val stored = runCatching { automaticBackupStore.load(vault.key) }.getOrNull()?.use { it.keep }
            stored ?: controller.savedBackupRetentionDefault().takeIf { it > 0 } ?: automaticBackupRetention
        },
        applyKeep = { keep ->
            if (!lifetime.checkActive() || vault.isLocked) false
            else {
                val config = runCatching { automaticBackupStore.load(vault.key) }.getOrNull()
                if (config == null) {
                    val saved = controller.trySaveBackupRetentionDefault(keep)
                    if (saved) automaticBackupRetention = keep
                    saved
                } else config.use { loaded ->
                    val saved = runCatching {
                        automaticBackupStore.save(vault.key,
                            com.fairuniversal.offlineotp.desktop.storage.DesktopAutomaticBackupStore.Configuration(
                                loaded.folder, loaded.password.copyOf(), loaded.minutes, keep, loaded.vaultCopy))
                        true
                    }.getOrDefault(false)
                    if (saved) {
                        automaticBackupRetention = keep
                        if (automaticBackup.enabled) refreshAutomaticBackupSession()
                    }
                    saved
                }
            }
        },
        defaultFolder = { automaticBackupFolder.ifBlank { location.dataDirectory } },
        load = { runCatching { automaticBackupStore.load(vault.key) }.getOrNull() },
        save = { config ->
            runCatching {
                automaticBackupStore.save(vault.key, config); true
            }.getOrDefault(false)
        }
    )

    val settingsHostActions = DesktopSettingsHostActions(
        onLanguageChosen = { value -> DesktopStrings.applyLanguageChoice(value) },
        onAppearancePersisted = {
            com.fairuniversal.offlineotp.ui.theme.ForestThemeState.applyStored(controller.savedTheme(), controller.savedThemeBlackAuto())
        },
        onAutomaticBackupSaved = { refreshAutomaticBackupSession() }
    )

    /** Opens the shared settings flow a settings-page row names, mirroring the phone's dispatch:
     * boolean/choice kinds by route, then the page's own editors. */
    fun openSettingsFlow(key: String) {
        if (!lifetime.checkActive() || vault.isLocked) return
        // The holder lets the flow factories below capture identity before the dialog exists;
        // the flows read storage at construction but only ask authorization for a save.
        val opened = arrayOfNulls<SettingsFlowDialog>(1)
        val isCurrent = {
            settingsDialog === opened[0] && lifetime.checkActive() && !vault.isLocked
        }
        val dialog: SettingsFlowDialog? = when (key) {
            "separateBackupPassword" -> {
                // With no configuration there is no record to hold a password yet; the shared
                // automatic-backup form is where one is set up whole.
                if (!automaticBackupStore.exists) { showAutomaticBackup = true; null }
                else SettingsFlowDialog.BackupPassword(BackupPasswordForm(
                    desktopBackupPasswordFlow(vault, isCurrent, ::saveSeparateBackupPassword)))
            }
            "backupPasswordSource" -> SettingsFlowDialog.BackupSource(
                desktopBackupSourceFlow(vault, isCurrent, automaticBackupAccess))
            "backupFolder" -> { pickBackupFolder(); null }
            else -> com.fairuniversal.offlineotp.ui.portable.BooleanSettingsKind.fromRoute(key)?.let { kind ->
                SettingsFlowDialog.BooleanSettings(
                    desktopBooleanSettingsFlow(controller, vault, kind, isCurrent))
            } ?: com.fairuniversal.offlineotp.ui.portable.ChoiceSettingsKind.fromRoute(key)?.let { kind ->
                SettingsFlowDialog.Choice(
                    desktopChoiceSettingsFlow(controller, vault, kind, isCurrent, automaticBackupAccess))
            }
        }
        if (dialog != null) {
            opened[0] = dialog
            settingsDialog = dialog
        }
    }

    val transaction = remember(vault, lifetime) {
        DesktopEntryTransaction(vault, controller.detachedSave(exportWorker) { task -> completionDelivery.dispatch(task) }, presenter::lock)
            .also { transactionHolder[0] = it }
    }
    // Quiesce every other session owner before submitting a background entry transaction. A fresh
    // unlock is required afterwards; none of these terminal owners is reused for editing.
    fun quiesceForTransaction() {
        automaticBackup.disable()
        showSearchFields = false
        showPreferencesExport = false
        layoutSettings.close(); autoLock.close(); copier.close(); mover.close(); entryActions.close()
        creation.close(); editing.close(); emailDetails.close(); dialogs.close()
        sshBossImporter.close(); emailImporter.close(); thunderbirdImporter.close(); passwordImporter.close()
        cancelScreenRegionCapture()
        imageReader.close(); uriImporter.close(); restorer.close(); preferencesImporter.close()
        hardwareRemoval.close(); hardwareCopy.close(); hardwareOath.close(); platformRemoval.close()
        archiveExporter.close(); passwordExporter.close(); emailExporter.close(); thunderbirdExporter.close(); preferencesExporter.close()
        sshBossExporter.close(); exporter.close()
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
        if (automaticBackupStore.exists && !vault.isLocked && !resumeAutomaticBackup()) {
            automaticBackup.reportRestoreFailure()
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
            entryActions.close(); layoutSettings.close(); emailDetails.close(); sshBossImporter.close(); emailImporter.close(); thunderbirdImporter.close(); passwordImporter.close(); screenRegionCaptureStarter[0] = null; cancelScreenRegionCapture(); imageReader.close(); uriImporter.close(); restorer.close(); preferencesImporter.close(); hardwareRemoval.close(); hardwareCopy.close(); hardwareOath.close(); platformRemoval.close(); archiveExporter.close(); passwordExporter.close(); emailExporter.close(); thunderbirdExporter.close(); preferencesExporter.close(); sshBossExporter.close(); exporter.close()
            toolkit.removeAWTEventListener(listener)
            try { lifetime.close() } finally { scheduler.close(); exportWorker.shutdown() }
        }
    }
    val clock = remember(vault) { VaultClock(System::currentTimeMillis) }
    val now = rememberNowMillis(clock)
    if (transactionMode) {
        VaultOperationNoticeContent(VaultOperationNotice.Transaction(
            outcome = transactionResult?.toNoticeOutcome(), onDismiss = { presenter.lock() }))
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
    val pickerFlow = remember(vault, lifetime) { FilePickerFlow(object : FilePickerAuthority {
        override fun generation() = vault.generation
        override fun authorized() = lifetime.checkActive() && !vault.isLocked
    }) }
    DisposableEffect(pickerFlow) { onDispose { pickerFlow.close() } }
    fun <T : Any> selectFile(purpose: FilePickerPurpose, choose: () -> T?, current: () -> Boolean = { true },
                             selected: (T) -> Unit) {
        pickerFlow.select(purpose, choose, selected, { copyNotice = it }, eligible = current)
    }
    /** Start the desktop's primary QR route: one snapshot, one local crop, then explicit review. */
    fun beginScreenRegionCapture(request: DesktopUriImport.Request) {
        if (!lifetime.checkActive() || vault.isLocked || uriImporter.pending !== request ||
            request.confirmation != null || imageReader.busy || screenCaptureOwner != null) return
        cameraInput = false
        imageReader.clear()
        screenRegionFailure = null
        val owner = Any()
        screenCaptureOwner = owner
        val authorized: () -> Boolean = {
            try { lifetime.checkActive() && !vault.isLocked && uriImporter.pending === request }
            catch (_: Exception) { false }
        }
        val bounds = try {
            window.graphicsConfiguration?.bounds
                ?: java.awt.GraphicsEnvironment.getLocalGraphicsEnvironment()
                    .defaultScreenDevice.defaultConfiguration.bounds
        } catch (_: Exception) { null }
        if (bounds == null) {
            if (screenCaptureOwner === owner) screenCaptureOwner = null
            screenRegionFailure = ImportSurface.RegionFailureKind.CAPTURE
            imageReader.submitCapture(active = authorized) { null }
            revision++
            return
        }
        revision++
        val started = screenRegionCapture.start(bounds, authorized) { result ->
            if (screenCaptureOwner !== owner) {
                (result as? ScreenRegionCaptureResult.Captured)?.image?.flush()
                return@start
            }
            screenCaptureOwner = null
            when (result) {
                is ScreenRegionCaptureResult.Captured -> {
                    // Worded only if the decode fails: the crop contained no scannable QR code.
                    screenRegionFailure = ImportSurface.RegionFailureKind.SCAN
                    if (!authorized()) result.image.flush()
                    else imageReader.submitImage(result.image, authorized)
                }
                ScreenRegionCaptureResult.Failed -> if (authorized()) {
                    screenRegionFailure = ImportSurface.RegionFailureKind.CAPTURE
                    imageReader.submitCapture(active = authorized) { null }
                }
                ScreenRegionCaptureResult.Cancelled -> Unit
            }
            revision++
        }
        if (!started && screenCaptureOwner === owner) {
            screenCaptureOwner = null
            revision++
        }
    }

    screenRegionCaptureStarter[0] = { request -> beginScreenRegionCapture(request) }

    fun reportCopyOutcome(result: com.fairuniversal.offlineotp.ui.portable.EntryCopyOutcome) {
        if (!lifetime.checkActive() || vault.isLocked) return
        val completion = com.fairuniversal.offlineotp.ui.portable.EntryCopyPresentation.complete(result,
            controller.savedMinimizeOnCopy(), VaultSentences.operations, DesktopStrings.controller)
        copyNotice = completion.message
        revision++
        if (completion.minimize && window is java.awt.Frame) {
            window.extendedState = window.extendedState or java.awt.Frame.ICONIFIED
        }
    }
    fun performCopy(request: DesktopEntryCopy.Request, field: EntryEditor.CopyField) {
        reportCopyOutcome(copier.copy(request, field, lifetime::checkActive))
    }

    // The vault screen's words as supplied. The tools-menu and backups-page words — the
    // timestamp row included — resolve through PortablePageChrome/VaultSettingsSurfaces now
    // (DV-08/C4), so there is no per-host label override left to state here.
    val effectiveStrings = strings

    // The settings/backups surfaces in this window's locale: the one wording the tools menu,
    // the settings page and the backups page all read (DV-08/C4).
    val settingsSurfaces = remember(DesktopStrings.locale) {
        com.fairuniversal.offlineotp.ui.portable.VaultWordingResolver.of(DesktopStrings.locale)
            .assignSettings(com.fairuniversal.offlineotp.ui.portable.VaultSettingsSurfaces()).also {
                it.qrRegionCapture = true
                it.strings = it.strings.copy(qrCamera = DesktopStrings.t("compose_uri_import_scan_region")
                    ?: "Capture QR screen region…")
            }
    }

    val openUriImport: () -> Unit = {
        transferNavigation.launch(VaultTransferRoute.URI_IMPORT) {
            cancelScreenRegionCapture()
            uriImporter.open(); revision++
        }
    }
    // The backups page's QR rows (chunk C16): the same import dialog, with the source already
    // chosen — the camera form up, or the image picker open — instead of a row that drew
    // enabled and did nothing, because no JVM host wired these tools.
    val scanQrAction: () -> Unit = {
        transferNavigation.launch(VaultTransferRoute.URI_IMPORT) {
            cancelScreenRegionCapture()
            uriImporter.open()
            uriImporter.pending?.let { beginScreenRegionCapture(it) }
            revision++
        }
    }
    val importQrImageAction: () -> Unit = {
        transferNavigation.launch(VaultTransferRoute.URI_IMPORT) {
            cancelScreenRegionCapture()
            uriImporter.open()
            val request = uriImporter.pending
            if (request != null && lifetime.checkActive()) {
                cameraInput = false
                imageReader.clear()
                selectFile(FilePickerPurpose.OPEN_QR_IMAGE, { DesktopSavePicker.openQrImage(window) },
                    { uriImporter.pending === request }) { file ->
                    imageReader.submit(file) { lifetime.checkActive() && !vault.isLocked && uriImporter.pending === request }
                }
            }
            revision++
        }
    }

    val vaultActions = presenter.actions(copyEntry = { card ->
        modalNavigation.open(VaultModalKind.COPY) {
            val request = copier.open(copyFrame, card)
            if (request == null) copyNotice = VaultSentences.operations.noCopyableValue
            else if (request.immediate && request.fields.size == 1) performCopy(request, request.fields.single())
        }
        revision++
    }, copyAccount = { card ->
        modalNavigation.open(VaultModalKind.COPY) {
            val request = copier.openAccount(copyFrame, card)
            if (request == null) copyNotice = VaultSentences.operations.noCopyableAccount
            else performCopy(request, EntryEditor.CopyField.ACCOUNT)
        }
        revision++
    }, copyPassword = { card ->
        modalNavigation.open(VaultModalKind.COPY) {
            val request = copier.openPassword(copyFrame, card)
            if (request == null) copyNotice = VaultSentences.operations.noCopyablePassword
            else if (request.fields.size == 1) performCopy(request, request.fields.single())
        }
        revision++
    }, viewEmailDetails = { card ->
        modalNavigation.open(VaultModalKind.DETAILS) {
            if (lifetime.checkActive()) emailDetails.open(card.id, presenter.isRevealed(card.id))
        }
        revision++
    }, moveEntry = { card, delta ->
        autoLock.pending?.let { autoLock.dismiss(it) }
        var outcome = mover.moveOutcome(moveFrame, card, delta, lifetime::checkActive)
        if (outcome == DesktopEntryMove.Outcome.POSITION_CHANGED && lifetime.checkActive() && !vault.isLocked) {
            // The press carries a row the vault may have already rebuilt (a tick, an edit, a
            // reveal write). Re-plan the same swap against the live rows before calling it stale:
            // the row is identified by its stable id, so this is the swap the user asked for.
            outcome = mover.moveOutcome(mover.bind(state.cards, card), card, delta, lifetime::checkActive)
        }
        if (lifetime.checkActive() && !vault.isLocked) {
            moveFailure = when (outcome) {
                DesktopEntryMove.Outcome.MOVED -> null
                DesktopEntryMove.Outcome.NOT_SAVED -> VaultAcknowledgementKind.MOVE_NOT_SAVED
                else -> VaultAcknowledgementKind.MOVE_FAILED
            }
            revision++
        }
        revision++
    }, configureAutoLock = {
        modalNavigation.open(VaultModalKind.AUTO_LOCK) {
            if (lifetime.checkActive()) autoLock.open()
        }
        revision++
    }, exportEncrypted = {
        transferNavigation.launch(VaultTransferRoute.BACKUP_EXPORT) {
            // "Ask for destination" off writes into the remembered backup folder without asking,
            // the same choice the phone's backup-files settings name.
            val rememberedFolder = automaticBackupFolder.takeIf {
                !controller.savedBackupAsk() && it.isNotBlank()
            }
            if (rememberedFolder != null) {
                exporter.open(DesktopSavePicker.encryptedBackupFile(
                    java.io.File(rememberedFolder), controller.savedBackupAppendDateTime()))
            } else {
                selectFile(FilePickerPurpose.EXPORT_ENCRYPTED_BACKUP,
                    { DesktopSavePicker.encryptedBackup(window, controller.savedBackupAppendDateTime()) }) { exporter.open(it) }
            }
            revision++
        }
    }, exportSshBoss = {
        transferNavigation.launch(VaultTransferRoute.SSHBOSS_EXPORT) {
            val selection = com.fairuniversal.offlineotp.ui.portable.ExportSelectionPresentation.plan(
                "sshBossExport", 0, 0, 0, vault.entries().count { it.isSshKey() || it.isPassword() },
                lifetime.checkActive() && !vault.isLocked, false, "", 0, vault.generation,
                VaultSentences.export)
            if (!selection.accepted) copyNotice = selection.message.ifEmpty { null }
            else selectFile(FilePickerPurpose.EXPORT_SSHBOSS, { DesktopSavePicker.sshBossExport(window) }) {
                sshBossSelectedIds = emptySet(); sshBossExporter.open(it)
            }
            revision++
        }
    }, restoreEncrypted = {
        transferNavigation.launch(VaultTransferRoute.RESTORE) {
            selectFile(FilePickerPurpose.OPEN_ENCRYPTED_BACKUP,
                { DesktopSavePicker.openEncryptedBackup(window) }) { restorer.open(it) }
            revision++
        }
    }, importUri = openUriImport,
    // The backups page's QR rows (chunk C16): the same import dialog, with the source already
    // chosen — the camera form up, or the image picker open — instead of a row that drew
    // enabled and did nothing, because no JVM host wired these tools.
    scanQr = scanQrAction,
    importQrImage = importQrImageAction,
    addOtpTool = { key ->
        when (key) {
            com.fairuniversal.offlineotp.ui.portable.OtpAddOption.SCAN_QR.key -> scanQrAction()
            com.fairuniversal.offlineotp.ui.portable.OtpAddOption.LOAD_QR_FILE.key -> importQrImageAction()
            com.fairuniversal.offlineotp.ui.portable.OtpAddOption.SCREENSHOT_QR.key -> scanQrAction()
            com.fairuniversal.offlineotp.ui.portable.OtpAddOption.IMPORT_LINK.key -> openUriImport()
        }
    }, importPasswords = {
        transferNavigation.launch(VaultTransferRoute.PASSWORD_IMPORT) {
            selectFile(FilePickerPurpose.OPEN_PASSWORDS,
                { DesktopSavePicker.openPasswordFile(window) }) { passwordImporter.open(it) }
            revision++
        }
    }, importEmail = {
        transferNavigation.launch(VaultTransferRoute.EMAIL_IMPORT) {
            selectFile(FilePickerPurpose.OPEN_EMAIL,
                { DesktopSavePicker.openEmailBackup(window) }) { emailImporter.open(it) }
            revision++
        }
    }, importThunderbird = {
        transferNavigation.launch(VaultTransferRoute.THUNDERBIRD_IMPORT) {
            selectFile(FilePickerPurpose.OPEN_THUNDERBIRD,
                { DesktopSavePicker.openThunderbirdCsv(window) }) { thunderbirdImporter.openAndRead(it, lifetime::checkActive) }
            revision++
        }
    }, importSshBoss = {
        transferNavigation.launch(VaultTransferRoute.SSHBOSS_IMPORT) {
            selectFile(FilePickerPurpose.OPEN_SSHBOSS,
                { DesktopSavePicker.openSshBossBackup(window) }) { sshBossImporter.open(it) }
            revision++
        }

    }, configureAppearance = {
        modalNavigation.open(VaultModalKind.APPEARANCE) {
            appearanceFlow?.close()
            val epoch = vault.generation
            lateinit var opened: com.fairuniversal.offlineotp.ui.portable.AppearanceFlow
            opened = com.fairuniversal.offlineotp.ui.portable.AppearanceFlow(
                object : com.fairuniversal.offlineotp.ui.portable.AppearancePort {
                    override fun generation() = vault.generation
                    override fun authorized() = lifetime.checkActive() && !vault.isLocked &&
                        vault.generation == epoch && appearanceFlow === opened
                    override fun persist(values: Map<String, String>): Boolean = authorized() &&
                        controller.trySaveAppearance(values.getValue("theme"), values.getValue("blackInAuto") == "true")
                }, controller.savedTheme(), controller.savedThemeBlackAuto())
            appearanceFlow = opened
            revision++
        }
    }, configureLanguage = {
        openSettingsFlow("language")
    }, configureLayout = {
        modalNavigation.open(VaultModalKind.LAYOUT) {
            layoutSettings.open(); revision++
        }
    }, toggleHideIssuer = {
        if (lifetime.checkActive() && !vault.isLocked) {
            val plan = com.fairuniversal.offlineotp.ui.portable.PreferenceTogglePresentation.plan(
                "hideIssuer", controller.savedHideIssuer())!!
            val saved = controller.trySaveHideIssuer(plan.nextValue)
            if (lifetime.checkActive() && !vault.isLocked) {
                if (saved) presenter.setHideIssuer(plan.nextValue)
                copyNotice = plan.completion(saved, VaultSentences.preferences)
                revision++
            }
        }
    }, configureSearchFields = {
        modalNavigation.open(VaultModalKind.SEARCH) {
            showSearchFields = true; revision++
        }
    }, enrollHardwareUnlock = {
        hardwareNavigation.launch(HardwareLaunchRoute.ENROLL) {
            onEnrollHardware(lifetime::checkActive, presenter::lock, exportWorker)
        }
    }, removeHardwareUnlock = {
        hardwareNavigation.launch(HardwareLaunchRoute.REMOVE) { hardwareRemoval.open() }
    }, quickUnlock = {
        // The settings page quick-unlock row toggles this host's preferred enrollment: the
        // platform method (Windows Hello, a fingerprint reader) when this OS offers one,
        // the security-key envelope otherwise. Facts are re-read at tap time; the
        // confirmations and their guards are the enroll/remove routes' own. A platform
        // record left from an OS that no longer offers its method is still removable here —
        // removal needs no presence proof — so it outranks the security-key toggle.
        val platformRecord = platformStore.read()
        val platformAvailable = platformProvider?.let { runCatching { it.isAvailable() }.getOrDefault(false) } ?: false
        when {
            platformRecord != null -> hardwareNavigation.launch(HardwareLaunchRoute.PLATFORM_REMOVE) { platformRemoval.open() }
            platformAvailable -> hardwareNavigation.launch(HardwareLaunchRoute.PLATFORM_ENROLL) {
                onEnrollPlatform(lifetime::checkActive, presenter::lock, exportWorker)
            }
            else -> {
                val enrolled = runCatching {
                    com.fairuniversal.offlineotp.desktop.storage.DesktopHardwareUnlockStore(
                        java.io.File(location.dataDirectory)).readEnvelope()?.let { it.fill(0); true } ?: false
                }.getOrDefault(false)
                if (enrolled) {
                    hardwareNavigation.launch(HardwareLaunchRoute.REMOVE) { hardwareRemoval.open() }
                } else {
                    hardwareNavigation.launch(HardwareLaunchRoute.ENROLL) {
                        onEnrollHardware(lifetime::checkActive, presenter::lock, exportWorker)
                    }
                }
            }
        }
    }, hardwareCopy = {
        hardwareNavigation.launch(HardwareLaunchRoute.COPY) {
            if (hardwareCopy.open() == DesktopHardwareCopy.OpenResult.NOTHING_TO_COPY)
                copyNotice = VaultSentences.hardware.seedNoCandidates
        }
    }, hardwareOath = {
        hardwareNavigation.launch(HardwareLaunchRoute.OATH) { hardwareOath.open() }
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
        transferNavigation.launch(VaultTransferRoute.ARCHIVE_EXPORT) {
            if (!archiveExporter.open(lifetime::checkActive) && lifetime.checkActive()) copyNotice = VaultSentences.export.archivePreparationFailed
        }
    }, exportPasswords = {
        transferNavigation.launch(VaultTransferRoute.PASSWORD_EXPORT) {
            if (!passwordExporter.open(lifetime::checkActive) && lifetime.checkActive()) copyNotice = VaultSentences.export.passwordPreparationFailed
        }
    }, exportEmail = {
        transferNavigation.launch(VaultTransferRoute.EMAIL_EXPORT) {
            if (!emailExporter.openSelective(lifetime::checkActive) && lifetime.checkActive()) {
                copyNotice = VaultSentences.operations.noEligibleCredentials
            }
        }
    }, exportThunderbird = {
        transferNavigation.launch(VaultTransferRoute.THUNDERBIRD_EXPORT) {
            if (!thunderbirdExporter.open(lifetime::checkActive) && lifetime.checkActive()) {
                copyNotice = VaultSentences.operations.noEligibleCredentials
            }
        }
    }, exportPreferences = {
        transferNavigation.launch(VaultTransferRoute.PREFERENCES_EXPORT) {
            lateinit var opened: com.fairuniversal.offlineotp.ui.portable.PreferencesExportDisclosure
            opened = com.fairuniversal.offlineotp.ui.portable.PreferencesExportDisclosure(
                object : com.fairuniversal.offlineotp.ui.portable.PreferencesExportDisclosurePort {
                    override fun generation() = vault.generation
                    override fun authorized() = preferencesDisclosure === opened && showPreferencesExport &&
                        lifetime.checkActive() && !vault.isLocked
                    override fun canExportSavedPassword() = false
                }, question = "", explanation = "")
            preferencesDisclosure?.close()
            preferencesDisclosure = opened
            showPreferencesExport = true
        }
    }, importPreferences = {
        transferNavigation.launch(VaultTransferRoute.PREFERENCES_IMPORT) {
            selectFile(FilePickerPurpose.OPEN_PREFERENCES,
                { DesktopSavePicker.openPreferences(window) }) { preferencesImporter.open(it, lifetime::checkActive) }
        }
    }, toggleBackupTimestamp = {
        if (lifetime.checkActive() && !vault.isLocked) {
            val plan = com.fairuniversal.offlineotp.ui.portable.PreferenceTogglePresentation.plan(
                "backupTimestamp", controller.savedBackupAppendDateTime())!!
            val saved = controller.trySaveBackupAppendDateTime(plan.nextValue)
            if (lifetime.checkActive() && !vault.isLocked) {
                copyNotice = plan.completion(saved, VaultSentences.preferences)
                revision++
            }
        }
    }, automaticBackup = { if (lifetime.checkActive() && !vault.isLocked) showAutomaticBackup = true }, openSettings = {
        if (lifetime.checkActive() && !vault.isLocked) pageNavigation.open(VaultSecondaryPage.SETTINGS)
    }, openBackups = {
        if (lifetime.checkActive() && !vault.isLocked) pageNavigation.open(VaultSecondaryPage.BACKUPS)
    }, openAbout = {
        if (lifetime.checkActive() && !vault.isLocked) {
            pageNavigation.openAbout()
        }
    })
    // The page argument is a plain presentation projection, not a composable lambda, so Compose
    // state cannot be remembered inside it. Cache the lookup here; the enrollment-file read
    // happens once per vault generation, when the settings snapshot below asks for it.
    val quickUnlockEnrollment = remember(vault.generation) {
        lazy {
            runCatching {
                com.fairuniversal.offlineotp.desktop.storage.DesktopHardwareUnlockStore(
                    java.io.File(location.dataDirectory)).readEnvelope()?.let { it.fill(0); true } ?: false
            }.getOrDefault(false)
        }
    }
    // The platform counterpart, read the same once-per-generation way: whether a platform
    // record is stored, whether this OS's method (Windows Hello, a fingerprint reader) can
    // enroll right now, and the method's title for the settings row. The probe is the only
    // I/O here, and it runs inside this lazy — once, when the snapshot first asks.
    val platformQuickUnlock = remember(vault.generation) {
        lazy {
            val record = platformStore.read()
            val available = platformProvider?.let { runCatching { it.isAvailable() }.getOrDefault(false) } ?: false
            Triple(record != null, available,
                platformTitleFor(platformProvider?.kind, record?.kindTag, DesktopStrings.locale))
        }
    }
    // The one settings snapshot this window assembles (DV-15/C4): the tools menu derives from
    // it through the shared projection, and the settings page below reads its shared facts from
    // it too. The quick-unlock row names this host's preferred method — the platform method
    // (Windows Hello, a fingerprint reader) when this OS offers one or a platform record is
    // stored, the security key otherwise — and its enabled fact follows that method's record;
    // the security-key facts still travel separately as [hardwareUnlockAvailable] for the
    // hardware rows. Either way enrollment is always attemptable (the dialog reports a missing
    // method), so the row is available. The three rows whose protections this window does not
    // enforce are stated here, once, from [desktopUnavailableSettingsRows] (chunk C20); every
    // other row is acted on through the shared flows. The tools-menu wrapper adds the unwired
    // callbacks (and the JVM-unavailable QR and quick-unlock shortcuts) to the menu's copy of
    // this snapshot as well.
    val (platformEnrolled, platformAvailable, platformTitle) = platformQuickUnlock.value
    val settingsSnapshot = com.fairuniversal.offlineotp.ui.portable.VaultSettingsSnapshot(
        biometricAvailable = true,
        biometricEnabled = if (platformEnrolled || platformAvailable) platformEnrolled else quickUnlockEnrollment.value,
        biometricTitle = if (platformAvailable || platformEnrolled) platformTitle ?: "security key" else "security key",
        inactivitySeconds = controller.savedInactivityLockSeconds().toLong(),
        cardLayout = controller.savedCardLayout().name,
        searchFields = controller.savedSearchIncludes().map { it.name },
        hideIssuer = !presenter.appearance.showIssuer,
        entryCount = vault.size(),
        folderPath = location.dataDirectory,
        hardwareUnlockAvailable = quickUnlockEnrollment.value,
        message = "",
        unavailable = desktopUnavailableSettingsRows,
        themeMode = controller.savedTheme(),
        revealTimeoutSeconds = controller.savedTapToRevealTimeoutSeconds()
    )
    VaultWorkspaceContent(
        navigation = pageNavigation,
        about = { back -> SettingsSurface.AboutPage(
            version = buildVersion,
            onOpenLink = { url ->
                // Only a link the catalog itself declares may leave the app. Nothing opens on load.
                com.fairuniversal.offlineotp.ui.vault.AboutLinkTrust.isKnownLink(url) && runCatching {
                    check(java.awt.Desktop.isDesktopSupported())
                    val desktop = java.awt.Desktop.getDesktop()
                    check(desktop.isSupported(java.awt.Desktop.Action.BROWSE))
                    desktop.browse(java.net.URI(url))
                }.isSuccess
            },
            libraries = com.fairuniversal.offlineotp.ui.vault.AboutLibraries.desktop,
            extraLinks = emptyList(),
            onBack = back,
            notice = "",
            onDismissNotice = {},
            strings = com.fairuniversal.offlineotp.ui.vault.AboutWording.of(DesktopStrings.locale),
            navigation = com.fairuniversal.offlineotp.ui.vault.SharedNavigationStrings(
                back = com.fairuniversal.offlineotp.ui.portable.PortablePageChrome.navigationBack(DesktopStrings.locale))
        ) },
        overlays = {
            val activeSettingsDialog = settingsDialog
            if (activeSettingsDialog != null) {
                com.fairuniversal.offlineotp.ui.vault.SettingsFlowDialogContent(activeSettingsDialog,
                    onDismiss = {
                        if (settingsDialog === activeSettingsDialog) settingsDialog = null
                        revision++
                    },
                    onComplete = complete@{ result ->
                        if (settingsDialog !== activeSettingsDialog || !lifetime.checkActive() || vault.isLocked) return@complete
                        settingsDialog = null
                        settingsHostActions.complete(activeSettingsDialog, result)
                        activeSettingsDialog.close()
                        // Tap gestures and the reveal timeout are presenter-captured; re-read them live.
                        when (activeSettingsDialog) {
                            is SettingsFlowDialog.BooleanSettings ->
                                if (activeSettingsDialog.flow.kind ==
                                    com.fairuniversal.offlineotp.ui.portable.BooleanSettingsKind.VAULT_BEHAVIOR)
                                    refreshDisplaySettings()
                            is SettingsFlowDialog.Choice ->
                                if (activeSettingsDialog.flow.kind == com.fairuniversal.offlineotp.ui.portable.ChoiceSettingsKind.SINGLE_TAP ||
                                    activeSettingsDialog.flow.kind == com.fairuniversal.offlineotp.ui.portable.ChoiceSettingsKind.DOUBLE_TAP)
                                    refreshDisplaySettings()
                            else -> Unit
                        }
                        revision++
                    })
            }
        },
        page = { page, onBack ->
            val pageWords = com.fairuniversal.offlineotp.ui.portable.PortablePageChrome.of(DesktopStrings.locale)
            // One settings projection and one backups projection for every build, over the one page
            // capability set every build publishes. The snapshot carries this window's facts; a row
            // whose state cannot be answered (quick unlock never enrolled here) is absent by state,
            // not by a second row list.
            val route = page.route
            val groups = when (page) {
                VaultSecondaryPage.SETTINGS ->
                    com.fairuniversal.offlineotp.ui.portable.SettingsOverviewProjection.groups(
                        settingsSnapshot,
                        DesktopStrings.locale,
                        pageWords
                    )
                VaultSecondaryPage.BACKUPS ->
                    // The backups page's words from the shared catalogue (DV-08/C4), timestamp
                    // state included: the same labels the tools-menu shortcuts carry.
                    com.fairuniversal.offlineotp.ui.portable.BackupOverviewProjection.groups(
                        com.fairuniversal.offlineotp.ui.portable.BackupOverviewSnapshot(
                            ready = true,
                            exportEnabled = vaultActions.onExportEncrypted != null,
                            restoreEnabled = vaultActions.onRestoreEncrypted != null,
                            appendDateTime = controller.savedBackupAppendDateTime()
                        ),
                        DesktopStrings.locale,
                        settingsSurfaces.strings
                    )
            }
            com.fairuniversal.offlineotp.ui.vault.VaultSecondaryPresentation(
                body = page.body,
                groups = groups,
                onSelectTool = { key ->
                    if (route == com.fairuniversal.offlineotp.ui.portable.VaultRoute.SETTINGS) {
                        // The tool-backed rows keep their presenter callbacks; every other row is
                        // a shared settings flow, dispatched by route exactly as on the phone.
                        desktopSettingsAction(key, vaultActions) { openSettingsFlow(key) }
                    } else {
                        // The page speaks page keys; the tools bar speaks tool names. Translating
                        // the key is what makes the row run its tool (the same step VaultView
                        // takes for the menu's rows).
                        com.fairuniversal.offlineotp.ui.portable.VaultSurfaceCatalogue.toolKey(key)
                            ?.let { tool -> runCatching { com.fairuniversal.offlineotp.ui.vault.VaultTool.valueOf(tool) }.getOrNull() }
                            ?.invoke(vaultActions)
                    }
                },
                onBack = onBack,
                words = pageWords,
                locale = DesktopStrings.locale
            )
        }
    ) {
        VaultView(
            state = state,
            strings = effectiveStrings,
            actions = vaultActions,
            appearance = presenter.appearance,
            artwork = artwork,
            toast = if (automaticBackup.failed) automaticBackup.message else copyNotice.orEmpty(),
            onDismissToast = { if (automaticBackup.failed) automaticBackup.dismissNotice() else copyNotice = null },
            settingsSnapshot = settingsSnapshot,
            settingsSurfaces = settingsSurfaces,
            backupAppendDateTime = controller.savedBackupAppendDateTime()
        )
    }
    if (showAutomaticBackup) com.fairuniversal.offlineotp.ui.vault.AutomaticBackupSurfaceContent(
        com.fairuniversal.offlineotp.ui.vault.AutomaticBackupSurface(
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
        onChooseFolder = {
            val picked = DesktopSavePicker.chooseFolder(window,
                java.io.File(automaticBackupFolder).takeIf { it.isDirectory })
            if (picked != null) automaticBackupFolder = picked.absolutePath
        },
        onDismiss = { showAutomaticBackup = false }, remembered = rememberedAutomaticBackup))
    hardwareRemoval.pending?.let { request ->
        HardwareSurfaceContent(HardwareSurface.Removal(
            phase = request.status.toRemovalPhase(),
            onRemove = { hardwareRemoval.confirm(request, lifetime::checkActive) },
            onDismiss = { hardwareRemoval.dismiss(request) }))
    }
    platformRemoval.pending?.let { request ->
        val title = platformTitleFor(platformProvider?.kind, platformStore.read()?.kindTag, DesktopStrings.locale)
        HardwareSurfaceContent(HardwareSurface.Removal(
            phase = request.status.toRemovalPhase(),
            onRemove = { platformRemoval.confirm(request, lifetime::checkActive) },
            onDismiss = { platformRemoval.dismiss(request) },
            strings = if (title != null) HardwareOperationStrings(
                removalTitle = VaultSentences.hardware.platformRemoveTitle(title),
                removeQuestion = VaultSentences.hardware.platformRemoveConfirm(title))
            else HardwareOperationStrings()))
    }
    hardwareCopy.pending?.let { request ->
        HardwareSurfaceContent(HardwareSurface.CopyWorkflow(
            inputKey = request, labels = request.labels, selected = request.selected,
            phase = request.status,
            onSelect = { index -> hardwareCopy.select(request, index, lifetime::checkActive) },
            onSubmit = { pin -> hardwareCopy.submit(request, pin, lifetime::checkActive) },
            strings = hardwareCopyStrings,
            onDismiss = {
                // A canceled copy may already have written the credential to the key.
                hardwareCopy.dismiss(request)?.let { warning -> copyNotice = warning; revision++ }
            }))
    }
    hardwareOath.pending?.let { request ->
        val rows = hardwareOath.rows(request, now)
        HardwareSurfaceContent(HardwareSurface.Oath(inputKey = request, labels = rows.map { it.label }, codes = rows.map { it.code }, counters = rows.map { it.counter },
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
                    copyNotice = com.fairuniversal.offlineotp.ui.portable.HardwareOperationPresentation.copied(
                        liveCode != null, liveCode?.let { clipboard.copy(it) } == true, VaultSentences.hardware)
                    revision++
                }
            }))
    }
    if (showStorageLocation) SettingsSurfaceContent(SettingsSurface.Storage(directory = location.dataDirectory,
        filenames = listOf(location.vaultFilename, location.backupFilename, location.settingsFilename, location.hardwareFilename),
        onDismiss = { showStorageLocation = false },
        strings = storageLocationStrings))
    val detailsRequest = emailDetails.pending
    if (detailsRequest != null) {
        val rows = emailDetails.rows(detailsRequest, presenter.isRevealed(detailsRequest.entryId))
        if (emailDetails.pending === detailsRequest) EmailDetailsDialog(rows = rows,
            secretsVisible = detailsRequest.secretsVisible,
            strings = emailDetailsStrings,
            onEditSettings = {
                if (lifetime.checkActive() && emailDetails.rows(detailsRequest, presenter.isRevealed(detailsRequest.entryId)) != null) {
                    modalNavigation.open(VaultModalKind.EDIT) { editing.open(detailsRequest.entryId, emailSettings = true) }
                }
                revision++
            },
            onEditPasswords = {
                if (lifetime.checkActive() && emailDetails.rows(detailsRequest, presenter.isRevealed(detailsRequest.entryId)) != null) {
                    modalNavigation.open(VaultModalKind.EDIT) { editing.openEmailPasswords(detailsRequest.entryId) }
                }
                revision++
            },
            onToggleSecrets = {
                if (lifetime.checkActive()) emailDetails.toggleSecrets(detailsRequest, presenter.isRevealed(detailsRequest.entryId))
                revision++
            }, onDismiss = { emailDetails.dismiss(detailsRequest); revision++ })
    }
    val sshBossRequest = sshBossImporter.pending
    if (sshBossRequest != null) {
        ImportSurfaceContent(ImportSurface.SshBoss(inputKey = sshBossRequest, busy = sshBossRequest.busy,
            count = sshBossRequest.count, failed = sshBossRequest.failed,
            onRead = { password -> sshBossImporter.submit(sshBossRequest, password, lifetime::checkActive) },
            choices = sshBossRequest.choiceLabels,
            onConfirm = { selected ->
                if (sshBossImporter.confirmSelected(sshBossRequest, selected, lifetime::checkActive)) revision++
            }, onDismiss = { sshBossImporter.dismiss(sshBossRequest) }))
    }
    sshBossImporter.importedCount?.let { count ->
        val noticeIdentity = sshBossImporter.noticeIdentity
        ImportResultNoticeContent(ImportResultNotice(ImportResultKind.SSHBOSS, count,
            onDismiss = { if (lifetime.checkActive()) sshBossImporter.dismissNotice(noticeIdentity) }))
    }
    val emailRequest = emailImporter.pending
    if (emailRequest != null) ImportSurfaceContent(ImportSurface.Email(inputKey = emailRequest, busy = emailRequest.busy,
        count = emailRequest.count, failed = emailRequest.failed,
        onRead = { password -> emailImporter.submit(emailRequest, password, lifetime::checkActive) },
        onConfirm = {
            if (emailImporter.confirm(emailRequest, lifetime::checkActive)) revision++
        }, onDismiss = { emailImporter.dismiss(emailRequest) }))
    emailImporter.importedCount?.let { count ->
        val noticeIdentity = emailImporter.noticeIdentity
        ImportResultNoticeContent(ImportResultNotice(ImportResultKind.EMAIL, count,
            onDismiss = { if (lifetime.checkActive()) emailImporter.dismissNotice(noticeIdentity) }))
    }
    val thunderbirdRequest = thunderbirdImporter.pending
    if (thunderbirdRequest != null) ImportSurfaceContent(ImportSurface.Thunderbird(
        busy = thunderbirdRequest.busy, failed = thunderbirdRequest.failed, count = thunderbirdRequest.count,
        onConfirm = {
            if (thunderbirdImporter.confirm(thunderbirdRequest, lifetime::checkActive)) revision++
        },
        onDismiss = { thunderbirdImporter.dismiss(thunderbirdRequest) }
    ))
    thunderbirdImporter.importedCount?.let { count ->
        val noticeIdentity = thunderbirdImporter.noticeIdentity
        ImportResultNoticeContent(ImportResultNotice(ImportResultKind.THUNDERBIRD, count,
            onDismiss = { if (lifetime.checkActive()) thunderbirdImporter.dismissNotice(noticeIdentity) }))
    }
    thunderbirdExporter.pending?.let { request ->
        PlaintextExportPresentationContent(PlaintextExportPresentation(
            phase = request.status,
            kind = PlaintextExportKind.THUNDERBIRD,
            count = request.count,
            onExport = { thunderbirdExporter.confirm(request, lifetime::checkActive) },
            onDismiss = { thunderbirdExporter.dismiss(request) },
            selection = {
                PlaintextExportPresentation.Selection.Credentials(CredentialExportSelection.emailExport(
                    operation = "thunderbirdExportSelect", inputKey = request, chooseFile = true,
                    items = request.candidates.map { it.label },
                    onConfirm = { selected ->
                        if (lifetime.checkActive() && thunderbirdExporter.pending === request) {
                            selectFile(FilePickerPurpose.EXPORT_THUNDERBIRD, { DesktopSavePicker.thunderbirdExport(window) },
                                { thunderbirdExporter.pending === request }) { target ->
                                thunderbirdExporter.choose(request, selected, target, lifetime::checkActive)
                            }
                        }
                    },
                    onDismiss = { thunderbirdExporter.dismiss(request) }
                ))
            }
        ))
    }
    val passwordRequest = passwordImporter.pending
    if (passwordRequest != null) PasswordImportDialog(inputKey = passwordRequest, busy = passwordRequest.busy,
        count = passwordRequest.count, failed = passwordRequest.failed,
        onRead = { mode -> passwordImporter.submit(passwordRequest, mode, lifetime::checkActive) },
        onConfirm = {
            if (passwordImporter.confirm(passwordRequest, lifetime::checkActive)) revision++
        }, onDismiss = { passwordImporter.dismiss(passwordRequest) })
    passwordImporter.importedCount?.let { count ->
        val noticeIdentity = passwordImporter.noticeIdentity
        ImportResultNoticeContent(ImportResultNotice(ImportResultKind.PASSWORDS, count,
            onDismiss = { if (lifetime.checkActive()) passwordImporter.dismissNotice(noticeIdentity) }))
    }
    val importRequest = uriImporter.pending
    if (importRequest?.confirmation != null) com.fairuniversal.offlineotp.ui.vault.ConfirmationSurfaceContent(
        com.fairuniversal.offlineotp.ui.vault.ConfirmationSurface.Message(
        title = com.fairuniversal.offlineotp.domain.MigrationPresentation.title,
        message = importRequest.confirmation.orEmpty(),
        confirmLabel = com.fairuniversal.offlineotp.ui.vault.UriImportWording.of(DesktopStrings.locale).importAction,
        dismissLabel = com.fairuniversal.offlineotp.ui.vault.UriImportWording.of(DesktopStrings.locale).closeCancelBatch,
        onConfirm = { cancelScreenRegionCapture(); uriImporter.confirm(importRequest, lifetime::checkActive); imageReader.clear(); revision++ },
        onDismiss = { cancelScreenRegionCapture(); imageReader.clear(); uriImporter.dismiss(importRequest); revision++ }))
    else if (importRequest != null) UriImportFlowContent(ImportSurface.Uri(inputKey = importRequest, message = importRequest.message,
        collecting = importRequest.collecting,
        onSubmit = { uri, allow ->
            uriImporter.submit(importRequest, uri, allow, lifetime::checkActive); revision++
        }, onDismiss = { cancelScreenRegionCapture(); imageReader.clear(); uriImporter.dismiss(importRequest); revision++ },
        imageBusy = imageReader.busy || screenCaptureOwner != null, imageReady = imageReader.ready,
        imageFailed = imageReader.failed, cameraInput = cameraInput,
        regionFailure = screenRegionFailure,
        onScanRegion = { _ -> beginScreenRegionCapture(importRequest) },
        strings = com.fairuniversal.offlineotp.ui.vault.UriImportWording.of(DesktopStrings.locale).copy(
            scanRegion = DesktopStrings.t("compose_uri_import_scan_region") ?: "Capture QR screen region…"
        ),
        onChooseImage = { _ ->
            if (lifetime.checkActive() && uriImporter.pending === importRequest) {
                cancelScreenRegionCapture()
                cameraInput = false
                imageReader.clear()
                selectFile(FilePickerPurpose.OPEN_QR_IMAGE, { DesktopSavePicker.openQrImage(window) },
                    { uriImporter.pending === importRequest }) { file ->
                    imageReader.submit(file) { lifetime.checkActive() && !vault.isLocked && uriImporter.pending === importRequest }
                }
            }
        },
        onDiscardImage = { imageReader.clear() },
        onImportImage = { allow ->
            if (lifetime.checkActive() && uriImporter.pending === importRequest) {
                imageReader.take()?.let { uri ->
                    uriImporter.submit(importRequest, uri, allow, lifetime::checkActive); revision++
                }
                revision++
            }
        }), camera = CameraCaptureRequest(
            defaultDevice = com.fairuniversal.offlineotp.desktop.qr.DesktopQrCamera.defaultDevice(),
            active = { lifetime.checkActive() && !vault.isLocked && uriImporter.pending === importRequest },
            onCapture = { device ->
                cancelScreenRegionCapture()
                cameraInput = true
                imageReader.submitCapture(
                    active = { lifetime.checkActive() && !vault.isLocked && uriImporter.pending === importRequest },
                    capture = { permitted -> com.fairuniversal.offlineotp.desktop.qr.DesktopQrCamera.capture(device, permitted) })
            }
        ))
    val restoreRequest = restorer.pending
    if (restoreRequest != null) TransferSurfaceContent(TransferSurface.Restore(inputKey = restoreRequest,
        busy = restoreRequest.busy, count = restoreRequest.count, failed = restoreRequest.failed,
        onDecode = { password -> restorer.submit(restoreRequest, password, lifetime::checkActive) },
        onDecodeSelected = { password, format -> restorer.submitSelected(restoreRequest, password, format, lifetime::checkActive) },
        onConfirm = { replace ->
            if (restorer.confirm(restoreRequest, replace, lifetime::checkActive)) revision++
        }, onDismiss = { restorer.dismiss(restoreRequest) }, strings = backupStrings))
    restorer.restoredCount?.let { count ->
        val noticeIdentity = restorer.noticeIdentity
        ImportResultNoticeContent(ImportResultNotice(ImportResultKind.RESTORE, count,
            onDismiss = { if (lifetime.checkActive()) restorer.dismissNotice(noticeIdentity) }))
    }
    val preferencesRequest = preferencesImporter.pending
    if (preferencesRequest != null) ImportSurfaceContent(ImportSurface.Preferences(busy = preferencesRequest.busy,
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
                    // One store, one adapter: the imported values are re-read exactly as a session
                    // start reads them, so an import cannot restore half a card display.
                    refreshDisplaySettings()
                }
                if (plan.contains(PreferencesExport.UI_THEME) || plan.contains(PreferencesExport.UI_THEME_BLACK_AUTO)) {
                    com.fairuniversal.offlineotp.ui.theme.ForestThemeState.applyStored(controller.savedTheme(), controller.savedThemeBlackAuto())
                }
                if (plan.contains(PreferencesExport.UI_SEARCH_INCLUDES)) presenter.applyFilter(presenter.filter.copy(searchIncludes = controller.savedSearchIncludes()))
            }
        }, onDismiss = { preferencesImporter.dismiss(preferencesRequest) }))
    preferencesImporter.appliedCount?.let { count ->
        val noticeIdentity = preferencesImporter.noticeIdentity
        ImportResultNoticeContent(ImportResultNotice(ImportResultKind.PREFERENCES, count,
            onDismiss = { if (lifetime.checkActive()) preferencesImporter.dismissNotice(noticeIdentity) }))
    }
    archiveExporter.pending?.let { request ->
        PlaintextExportPresentationContent(PlaintextExportPresentation(
            phase = request.status,
            kind = PlaintextExportKind.ARCHIVE,
            selectedPosition = request.selected + 1,
            onExport = { archiveExporter.confirm(request, lifetime::checkActive) },
            onDismiss = { archiveExporter.dismiss(request) },
            selection = {
                PlaintextExportPresentation.Selection.Archive(TransferSurface.Archive(
                    labels = request.labels,
                    onSelect = { index ->
                        if (lifetime.checkActive() && archiveExporter.pending === request) {
                            selectFile(FilePickerPurpose.EXPORT_ARCHIVE, { DesktopSavePicker.archiveExport(window) },
                                { archiveExporter.pending === request }) { target ->
                                archiveExporter.choose(request, index, target, lifetime::checkActive)
                            }
                        }
                    }, onDismiss = { archiveExporter.dismiss(request) }))
            }
        ))
    }
    passwordExporter.pending?.let { request ->
        PlaintextExportPresentationContent(PlaintextExportPresentation(
            phase = request.status,
            kind = PlaintextExportKind.PASSWORDS,
            count = request.groups.getOrNull(request.selected)?.count ?: 0,
            selectedPosition = request.selected + 1,
            onExport = { passwordExporter.confirm(request, lifetime::checkActive) },
            onDismiss = { passwordExporter.dismiss(request) },
            selection = {
                PlaintextExportPresentation.Selection.Password(TransferSurface.Password(
                    groups = passwordExportStrings.run {
                        request.groups.mapIndexed { index, group -> groupLabel(index + 1, PasswordCsvExport.browserName(group.dialect), group.count) }
                    },
                    foreign = request.foreignPasswords, archives = request.archives,
                    strings = passwordExportStrings,
                    onSelect = { index ->
                        if (lifetime.checkActive() && passwordExporter.pending === request) {
                            selectFile(FilePickerPurpose.EXPORT_PASSWORDS, { DesktopSavePicker.passwordExport(window) },
                                { passwordExporter.pending === request }) { target ->
                                passwordExporter.choose(request, index, target, lifetime::checkActive)
                            }
                        }
                    }, onDismiss = { passwordExporter.dismiss(request) }))
            }
        ))
    }
    emailExporter.pending?.let { request ->
        PlaintextExportPresentationContent(PlaintextExportPresentation(
            phase = request.status,
            kind = PlaintextExportKind.EMAIL,
            count = request.count, allAccounts = request.selectedIds == null,
            onExport = { emailExporter.confirm(request, lifetime::checkActive) },
            onDismiss = { emailExporter.dismiss(request) },
            selection = {
                PlaintextExportPresentation.Selection.Credentials(CredentialExportSelection.emailExport(
                    operation = "fairEmailExportSelect", inputKey = request, chooseFile = true,
                    items = request.candidates.map { it.label },
                    onConfirm = { selected ->
                        if (lifetime.checkActive() && emailExporter.pending === request) {
                            selectFile(FilePickerPurpose.EXPORT_EMAIL, { DesktopSavePicker.emailExport(window) },
                                { emailExporter.pending === request }) { target ->
                                emailExporter.choose(request, selected, target, lifetime::checkActive)
                            }
                        }
                    },
                    onDismiss = { emailExporter.dismiss(request) }
                ))
            }
        ))
    }
    val activePreferencesDisclosure = preferencesDisclosure
    if (showPreferencesExport && activePreferencesDisclosure != null && lifetime.checkActive() && !vault.isLocked) {
        com.fairuniversal.offlineotp.ui.vault.PreferencesExportDisclosureContent(
            disclosure = activePreferencesDisclosure,
            onDismiss = { showPreferencesExport = false },
            onConfirm = {
                val epoch = vault.generation
                showPreferencesExport = false
                val current = { preferencesDisclosure === activePreferencesDisclosure &&
                    vault.generation == epoch && lifetime.checkActive() && !vault.isLocked }
                if (current()) {
                    selectFile(FilePickerPurpose.EXPORT_PREFERENCES, { DesktopSavePicker.preferencesExport(window) },
                        current) { preferencesExporter.submit(it, current) }
                }
            }, strings = com.fairuniversal.offlineotp.ui.vault.PreferencesExportWording.of(DesktopStrings.locale),
            progress = com.fairuniversal.offlineotp.ui.vault.SharedProgressWording.of(DesktopStrings.locale))
    }
    preferencesExporter.status?.let { status -> VaultOperationNoticeContent(VaultOperationNotice.SettingsExport(
        phase = status.toSettingsExportPhase(), count = preferencesExporter.count,
        onDismiss = { preferencesExporter.dismiss() })) }
    val sshBossExportRequest = sshBossExporter.pending
    if (sshBossExportRequest != null) {
        val candidates = remember(sshBossExportRequest) { vault.entries().filter { it.isSshKey() || it.isPassword() }.map { it.getListId() to com.fairuniversal.offlineotp.ui.portable.SshBossCandidatePresentation.label(if (it.isSshKey()) "SSH_KEY" else "PASSWORD", it.getIssuer(), it.getLabel()) } }
        TransferSurfaceContent(TransferSurface.SshBoss(
            inputKey = sshBossExportRequest, choices = candidates.map { it.second }, busy = sshBossExportRequest.busy,
            error = sshBossExportRequest.failure?.let { VaultSentences.export.sshBossExportFailed },
            onSubmit = { selected, plainText, password, confirmation ->
                if (lifetime.checkActive() && sshBossExporter.pending === sshBossExportRequest &&
                    com.fairuniversal.offlineotp.ui.portable.SshBossExportInput.validationError(
                        selected.toList(), candidates.indices.toSet(), plainText, password, confirmation) == null) {
                    sshBossSelectedIds = selected.map { candidates[it].first }.toSet()
                    sshBossExporter.submit(sshBossExportRequest, password, confirmation, plainText)
                }
            }, onDismiss = { sshBossSelectedIds = emptySet(); sshBossExporter.dismiss(sshBossExportRequest) }))
    }
    if (sshBossExporter.saved) VaultOperationNoticeContent(VaultOperationNotice.Acknowledgement(
        kind = VaultAcknowledgementKind.SSHBOSS_SAVED, onDismiss = { sshBossExporter.dismissNotice() }))
    val exportRequest = exporter.pending
    if (exportRequest != null) TransferSurfaceContent(TransferSurface.BackupExport(inputKey = exportRequest, busy = exportRequest.busy,
        onSnapshot = { if (lifetime.checkActive()) exporter.submitSnapshot(exportRequest) },
        error = com.fairuniversal.offlineotp.ui.portable.VaultFailureStrings().backup(exportRequest.failure?.toPresentationFailure()),
        onSubmit = { password, confirmation ->
            if (lifetime.checkActive()) exporter.submit(exportRequest, password, confirmation)
        },
        onDismiss = { exporter.dismiss(exportRequest) }, strings = backupStrings))
    if (exporter.saved) VaultOperationNoticeContent(VaultOperationNotice.Acknowledgement(
        kind = VaultAcknowledgementKind.BACKUP_SAVED, onDismiss = { exporter.dismissNotice() }))
    if (showSearchFields) {
        val searchFlow = remember(vault, lifetime) {
            val generation = vault.generation
            com.fairuniversal.offlineotp.ui.portable.SearchFieldsFlow(
                object : com.fairuniversal.offlineotp.ui.portable.SearchFieldsPort {
                    override fun generation(): Long = vault.generation
                    override fun authorized(): Boolean = lifetime.checkActive() && !vault.isLocked && vault.generation == generation
                    override fun save(selection: List<String>): Boolean {
                        if (!authorized()) return false
                        val values = selection.map { name ->
                            Constants.SearchIncludes.values().firstOrNull { it.name == name } ?: return false
                        }
                        return controller.trySaveSearchIncludes(values)
                    }
                }, presenter.filter.searchIncludes.map { it.name })
        }
        DisposableEffect(searchFlow) { onDispose { searchFlow.close() } }
        com.fairuniversal.offlineotp.ui.vault.SearchFieldsFlowContent(searchFlow,
            onSaved = {
                presenter.applyFilter(presenter.filter.copy(searchIncludes = controller.savedSearchIncludes()))
                showSearchFields = false
                revision++
            },
            onDismiss = { showSearchFields = false; revision++ })
    }
    val activeAppearance = appearanceFlow
    if (activeAppearance != null) {
        DisposableEffect(activeAppearance) { onDispose { activeAppearance.close() } }
        com.fairuniversal.offlineotp.ui.vault.AppearanceFlowContent(activeAppearance,
            onSaved = {
                com.fairuniversal.offlineotp.ui.theme.ForestThemeState.applyStored(activeAppearance.theme, activeAppearance.blackInAuto)
                if (appearanceFlow === activeAppearance) appearanceFlow = null
                revision++
            }, onDismiss = {
                if (appearanceFlow === activeAppearance) appearanceFlow = null
                revision++
            }, strings = DesktopStrings.appearance)
    }
    val layoutRequest = layoutSettings.pending
    val displayFlow = layoutRequest?.let { layoutSettings.flow(it, lifetime::checkActive) }
    if (layoutRequest != null && displayFlow != null) {
        DisposableEffect(displayFlow) { onDispose { layoutSettings.dismiss(layoutRequest) } }
        com.fairuniversal.offlineotp.ui.vault.CardDisplayFlowContent(displayFlow,
            onSaved = {
                presenter.setDisplaySelection(displayFlow.selection)
                layoutSettings.dismiss(layoutRequest)
                revision++
            }, onDismiss = { layoutSettings.dismiss(layoutRequest); revision++ })
    }
    val timeoutRequest = autoLock.pending
    val timeoutFlow = timeoutRequest?.let { autoLock.flow(it, lifetime) }
    if (timeoutRequest != null && timeoutFlow != null) {
        DisposableEffect(timeoutFlow) { onDispose { autoLock.dismiss(timeoutRequest) } }
        com.fairuniversal.offlineotp.ui.vault.AutoLockFlowContent(timeoutFlow,
            onSaved = { autoLock.dismiss(timeoutRequest); revision++ },
            onDismiss = { autoLock.dismiss(timeoutRequest); revision++ },
            strings = autoLockStrings,
            relockOnBackgroundLabel = "Lock immediately when window is minimized")
    }
    moveFailure?.let { kind -> VaultOperationNoticeContent(VaultOperationNotice.Acknowledgement(
        kind = kind, onDismiss = { moveFailure = null })) }
    val copyRequest = copier.pending
    if (copyRequest != null) ActionChooserSurfaceContent(ActionChooserSurface(
        fields = if (copyRequest.passwordChoiceLabels.isNotEmpty()) copyRequest.passwordChoiceLabels
        else copyRequest.fields.map { field -> com.fairuniversal.offlineotp.ui.vault.CopyFieldWording.of(DesktopStrings.locale).label(field.toCopyFieldKind()) },
        onSelect = { index ->
            if (copyRequest.passwordChoiceLabels.isNotEmpty()) {
                reportCopyOutcome(copier.copyPasswordChoice(copyRequest, index, lifetime::checkActive))
            } else {
                copyRequest.fields.getOrNull(index)?.let { performCopy(copyRequest, it) }
            }
        },
        onDismiss = { copier.dismiss(copyRequest); revision++ }))
    val addRequest = creation.pending
    if (addRequest != null) {
        // OTPs are added by QR codes only: an OTP category opens the QR-tool menu instead of the
        // manual form (which carried the now-removed totp/hotp/motp type picker).
        if (AddEntryMenu.isOtpCategory(addRequest.initialCategory?.name)) {
            SharedAddOtpMenu(
                inputKey = addRequest,
                options = AddEntryMenu.otpOptions,
                onSelect = { key ->
                    if (creation.pending === addRequest) {
                        vaultActions.onAddOtpTool?.invoke(key)
                        creation.dismiss(addRequest); revision++
                    }
                },
                onDismiss = { if (creation.pending === addRequest) { creation.dismiss(addRequest); revision++ } }
            )
        } else {
        val defaults = EntryEditorRouting.creation(addRequest.initialCategory?.name.orEmpty())
        val addMode = defaults.mode
        val addInitialType = com.fairuniversal.offlineotp.Database.Entry.OTPType.valueOf(defaults.kind)
        ManualEntryDialog(
            inputKey = addRequest, artwork = artwork,
            initial = ManualEntryInput(type = addInitialType),
            initialCreationMode = addMode,
            submitNotice = com.fairuniversal.offlineotp.ui.portable.VaultFailureStrings().creationSubmitNotice,
            onModeChanged = { creation.clearFailure(addRequest); revision++ },
            onPasswordSubmit = { input ->
                creation.preparePassword(addRequest, input, lifetime::checkActive, ::beginCreation)
                revision++
            },
            onEmailSubmit = { input ->
                creation.prepareEmail(addRequest, input, lifetime::checkActive, ::beginCreation)
                revision++
            },
            error = com.fairuniversal.offlineotp.ui.portable.VaultFailureStrings().entry(addRequest.failure?.toPresentationFailure(), editing = false),
            onDismiss = { creation.dismiss(addRequest); revision++ },
            onSubmit = { input ->
                creation.prepare(addRequest, input, lifetime::checkActive, ::beginCreation)
                revision++
            }
        )
        }
    }
    val editRequest = editing.pending
    if (editRequest != null) EntryEditPresentationContent(EntryEditPresentation(
        kind = EntryEditorRouting.edit(editRequest.isEmail, editRequest.isPassword,
            editRequest.emailSettings, editRequest.emailPasswords),
        connections = {
            val initial = editing.initialEmailSettings(editRequest)
            if (initial != null) emailSettingsPresentation(
                inputKey = editRequest, initial = initial,
                failed = editRequest.failure != null,
                errorText = if (editRequest.failure != null) VaultSentences.controller.emailSettingsSaveFailed else null,
                onDismiss = { modalNavigation.dismissEditor { editing.pending === editRequest }; revision++ },
                onSubmit = { input ->
                    if (editing.submitEmailSettings(editRequest, input, presenter.isRevealed(editRequest.entryId), lifetime::checkActive)) {
                        revision++
                    }
                    revision++
                }) else null
        },
        credentials = {
            val initial = editing.initialEmailPasswords(editRequest)
            if (initial != null) emailPasswordPresentation(
                inputKey = editRequest, initial = initial,
                failed = editRequest.failure != null,
                errorText = if (editRequest.failure != null) VaultSentences.controller.emailCredentialsSaveFailed else null,
                onDismiss = { modalNavigation.dismissEditor { editing.pending === editRequest }; revision++ },
                onSubmit = { input ->
                    if (editing.submitEmailPasswords(editRequest, input, presenter.isRevealed(editRequest.entryId), lifetime::checkActive)) {
                        revision++
                    }
                    revision++
                }) else null
        },
        account = {
            val initial = editing.initialEmailEdit(editRequest)
            if (initial != null) emailEditPresentation(
                inputKey = editRequest, initial = initial,
                error = if (editRequest.failure != null) VaultSentences.controller.emailEntrySaveFailed else null,
                artwork = artwork,
                onDismiss = { modalNavigation.dismissEditor { editing.pending === editRequest }; revision++ },

                onViewDetails = {
                    modalNavigation.fromEditor(EntryEditKind.EMAIL_ACCOUNT, EntryEditorAction.DETAILS,
                        isCurrent = { editing.pending === editRequest }) {
                        emailDetails.open(editRequest.entryId, presenter.isRevealed(editRequest.entryId))
                    }
                    revision++
                },
                onDelete = {
                    modalNavigation.fromEditor(EntryEditorRouting.edit(editRequest.isEmail, editRequest.isPassword),
                        EntryEditorAction.DELETE, isCurrent = { editing.pending === editRequest }) {
                        dialogs.open(VaultDialogKind.DELETE, editRequest.entryId)
                    }
                    revision++
                },
                onSubmit = { input ->
                    if (editing.submitEmailEdit(editRequest, input, presenter.isRevealed(editRequest.entryId), lifetime::checkActive)) {
                        revision++
                    }
                    revision++
                }) else null
        },
        password = {
            val initial = editing.initialPasswordInput(editRequest)
            if (initial != null) passwordEntryPresentation(inputKey = editRequest, initial = initial,
                failed = editRequest.failure != null,
                artwork = artwork,
                onDismiss = { modalNavigation.dismissEditor { editing.pending === editRequest }; revision++ },

                onViewDetails = {
                    modalNavigation.fromEditor(EntryEditKind.PASSWORD, EntryEditorAction.DETAILS,
                        isCurrent = { editing.pending === editRequest }) {
                        entryActions.openPasswordDetails(editRequest.entryId, presenter.isRevealed(editRequest.entryId), lifetime::checkActive)
                    }
                    revision++
                },
                onExportArchive = {
                    if (editing.pending === editRequest) transferNavigation.launch(VaultTransferRoute.ARCHIVE_EXPORT) {
                        selectFile(FilePickerPurpose.EXPORT_ARCHIVE, { DesktopSavePicker.archiveExport(window) }) { target ->
                            archiveExporter.openForEntry(editRequest.entryId, target, lifetime::checkActive)
                        }
                    }
                    revision++
                },
                onDelete = {
                    modalNavigation.fromEditor(EntryEditorRouting.edit(editRequest.isEmail, editRequest.isPassword),
                        EntryEditorAction.DELETE, isCurrent = { editing.pending === editRequest }) {
                        dialogs.open(VaultDialogKind.DELETE, editRequest.entryId)
                    }
                    revision++
                },
                onSubmit = { input ->
                    if (lifetime.checkActive() && editing.submitPassword(editRequest, input, presenter.isRevealed(editRequest.entryId), lifetime::checkActive)) {
                        revision++
                    }
                    revision++
                }) else null
        },
        manual = {
            val initial = editing.initialInput(editRequest)
            val showQr = editing.canShowQr(editRequest)
            if (initial != null) manualEditPresentation(
                inputKey = editRequest, initial = initial, artwork = artwork,
                error = com.fairuniversal.offlineotp.ui.portable.VaultFailureStrings().entry(editRequest.failure?.toPresentationFailure(), editing = true),
                onDismiss = { modalNavigation.dismissEditor { editing.pending === editRequest }; revision++ },
                onShowQrCode = if (showQr) ({
                    modalNavigation.fromEditor(EntryEditKind.MANUAL, EntryEditorAction.QR,
                        isCurrent = { editing.pending === editRequest }) {
                        entryActions.openQr(editRequest.entryId, presenter.isRevealed(editRequest.entryId), lifetime::checkActive)
                    }
                    revision++
                }) else null,

                onViewDetails = {
                    modalNavigation.fromEditor(EntryEditKind.MANUAL, EntryEditorAction.DETAILS,
                        isCurrent = { editing.pending === editRequest }) {
                        entryActions.openEntryDetails(editRequest.entryId, presenter.isRevealed(editRequest.entryId), lifetime::checkActive)
                    }
                    revision++
                },
                onDelete = {
                    modalNavigation.fromEditor(EntryEditKind.MANUAL, EntryEditorAction.DELETE,
                        isCurrent = { editing.pending === editRequest }) {
                        dialogs.open(VaultDialogKind.DELETE, editRequest.entryId)
                    }
                    revision++
                },
                onSubmit = { input ->
                    if (editing.submit(editRequest, input, presenter.isRevealed(editRequest.entryId), lifetime::checkActive)) {
                        entryActions.pending?.let { entryActions.dismiss(it) }
                        revision++
                    }
                    revision++
                }
            ) else null
        }
    ))
    entryActions.pending?.let { actionRequest ->
        // Current reveal authority filters data before it reaches the common presentation owner.
        val revealed = presenter.isRevealed(actionRequest.entryId)
        EntryActionPresentationContent(EntryActionPresentation(
            kind = actionRequest.surface, inputKey = actionRequest, title = actionRequest.title,
            matrixSize = if (revealed) actionRequest.qrMatrix?.size ?: 0 else 0,
            matrixBits = if (revealed) actionRequest.qrMatrix?.bits.orEmpty() else "",
            initialCounter = actionRequest.initialCounter,
            detailsText = actionRequest.detailsText.takeIf { revealed },
            isCounterValid = DesktopEntryActions::isValidCounter,
            onCounter = { value ->
                if (entryActions.submitCounter(actionRequest, value, presenter.isRevealed(actionRequest.entryId), lifetime::checkActive)) {
                    revision++
                } else if (lifetime.checkActive()) {
                    copyNotice = VaultSentences.controller.counterSaveFailed
                }
                revision++
            }, onDismiss = { entryActions.dismiss(actionRequest) }))
    }
    val request = dialogs.pending
    if (request != null) {
        VaultEntryDialog(
            request = request,
            // Only the per-entry sentence is host input; the PIN and counter wording is the shared
            // default, so both builds show the same text.
            strings = com.fairuniversal.offlineotp.ui.vault.VaultDialogStrings(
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

/** Hosts the common startup-error surface; no platform-specific application widgets. */
private fun showStartupFailure(message: String) {
    if (java.awt.GraphicsEnvironment.isHeadless()) return
    application(exitProcessOnExit = false) {
        Window(onCloseRequest = ::exitApplication, title = "OfflineOTP") {
            com.fairuniversal.offlineotp.ui.unlock.SharedStartupFailureScreen(
                title = "OfflineOTP", message = message, closeLabel = "OK",
                onClose = ::exitApplication
            )
        }
    }
}

/** Wording for the controller's failure enum; the controller itself carries no UI strings. */


/** The shared settings row words, from the page's own resolver. */
/** Dispatch for the lowercase keys the shared settings projection emits. */
private fun desktopSettingsAction(key: String, actions: com.fairuniversal.offlineotp.ui.vault.VaultActions, openFlow: () -> Unit) {
    // Tool-backed rows use the same page-key catalogue as the tools bar and backups page. Native
    // callbacks remain in VaultTool; this host only translates the row's stable key.
    val tool = com.fairuniversal.offlineotp.ui.portable.VaultSurfaceCatalogue.toolKey(key)
    if (tool != null) {
        runCatching { com.fairuniversal.offlineotp.ui.vault.VaultTool.valueOf(tool) }
            .getOrNull()?.invoke(actions)
        return
    }
    when (key) {
        // The timeout has no tools-bar twin, but is one of the card display choices.
        "revealTimeout" -> actions.onConfigureLayout?.invoke()
        else -> openFlow()
    }
}
