@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package com.fairuniversal.offlineotp.ui.unlock

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.window.ComposeUIViewController
import com.fairuniversal.offlineotp.ui.platform.SafeAreaPage
import com.fairuniversal.offlineotp.ui.theme.ForestTheme
import com.fairuniversal.offlineotp.ui.vault.AboutNavigation
import platform.UIKit.UIViewController

/** Native methods export as void-returning Swift protocol methods, not Kotlin lambda wrappers. */
interface UnlockActions {
    fun unlock(password: String, enrollBiometric: Boolean)
    fun create(password: String, confirmation: String, enrollBiometric: Boolean)
    fun quickUnlock()
    fun restore()
    fun about()
    fun hardwareUnlock()
    fun hardwareSubmit(pin: String, usb: Boolean)
    fun hardwareCancel()
}

/** Main-thread UIKit bridge; the native host owns authentication and app-switcher privacy. */
class UnlockPresentation {
    private var busy by mutableStateOf(false)
    private var error by mutableStateOf<String?>(null)
    private var creating by mutableStateOf(false)
    private var quickUnlockLabel by mutableStateOf<String?>(null)
    private var hint by mutableStateOf<String?>(null)
    private var hardwareAvailable by mutableStateOf(false)
    private var nfcAvailable by mutableStateOf(false)
    private var usbAvailable by mutableStateOf(false)
    private var hardwareVisible by mutableStateOf(false)
    private var hardwareError by mutableStateOf<String?>(null)
    private var active by mutableStateOf(true)
    // The lock screen's enrolment checkbox (chunk C15), the phone's existing affordance: the
    // host states whether this device could enrol now, and reads the choice back at submit.
    private var enrollAvailable by mutableStateOf(false)
    private var enrollBiometrics by mutableStateOf(false)
    // The first-run wizard is the shared one; the store's own error is its failure notice.
    private val setup = SetupWizardState()

    fun update(busy: Boolean, error: String?, creating: Boolean, quickUnlockLabel: String?, hint: String?,
               biometricEnrollAvailable: Boolean) {
        if (!active) return
        this.busy = busy
        this.error = error
        this.creating = creating
        this.quickUnlockLabel = quickUnlockLabel
        this.hint = hint
        enrollAvailable = biometricEnrollAvailable
        if (!biometricEnrollAvailable) enrollBiometrics = false
        // First run renders the shared wizard; the store's message is its failed-setup notice.
        setup.render(busy = busy, completed = false)
        setup.renderRestore(restoring = busy, notice = if (busy) "" else (error ?: ""))
    }

    fun updateHardware(available: Boolean, visible: Boolean, error: String?, nfcAvailable: Boolean, usbAvailable: Boolean) {
        if (!active) return
        hardwareAvailable = available; hardwareVisible = visible; hardwareError = error
        this.nfcAvailable = nfcAvailable; this.usbAvailable = usbAvailable
    }

    fun close() { active = false; setup.close(); nfcAvailable = false; usbAvailable = false; hardwareAvailable = false; hardwareVisible = false; hardwareError = null; error = null; busy = false; hint = null; quickUnlockLabel = null; enrollAvailable = false; enrollBiometrics = false }

    /**
     * The wording this host shows.
     *
     * Swift cannot use Kotlin default arguments — the generated initializer takes every member — so a
     * call site in `ComposeUnlockHost.swift` had to name all of them and broke twice when the value
     * changed. The host names none of them now: it hands this to `viewController`.
     */
    val strings: UnlockStrings = UnlockStrings()

    fun localizedStrings(locale: String?): UnlockStrings = UnlockWordingResolver.of(locale)

    fun viewController(strings: UnlockStrings, actions: UnlockActions): UIViewController =
        ComposeUIViewController {
            ForestTheme {
                if (active) SafeAreaPage {
                    AboutNavigation(onAbout = { if (active && !busy) actions.about() }) {
                        // First run: the same three-step wizard Android and the desktop mount. The
                        // platform half is the store behind `actions`; the flow is not this build's.
                        StartupPresentationContent(StartupPresentation(
                            creating = creating,
                            setup = {
                                StartupSurface.Setup(setup,
                                    onCreate = { password, confirmation -> if (active && !busy && creating) actions.create(password, confirmation, enrollBiometrics) },
                                    onRestore = { if (active && !busy && creating) actions.restore() },
                                    onFinish = {},
                                    credentialOptions = if (!enrollAvailable) null else ({
                                        BiometricEnrollmentOption(strings.biometricEnrollLabel, enrollBiometrics, !busy) { enrollBiometrics = it }
                                    }))
                            },
                            unlock = {
                                StartupSurface.Unlock(strings, onSubmit = { password ->
                                    if (active && !busy) actions.unlock(password, enrollBiometrics)
                                }, busy = busy, error = error, hint = hint,
                                    onSecurityKeyUnlock = if (!hardwareAvailable) null else ({ if (active && !busy) actions.hardwareUnlock() }),
                                    onBiometric = if (quickUnlockLabel == null) null else ({
                                        if (active && !busy) actions.quickUnlock()
                                    }),
                                    biometricLabel = quickUnlockLabel,
                                    credentialOptions = if (!enrollAvailable) null else ({
                                        BiometricEnrollmentOption(strings.biometricEnrollLabel, enrollBiometrics, !busy) { enrollBiometrics = it }
                                    }))
                            }
                        ))
                        if (hardwareVisible) com.fairuniversal.offlineotp.ui.vault.HardwareSurfaceContent(com.fairuniversal.offlineotp.ui.vault.HardwareSurface.Transport(busy = busy, error = hardwareError,
                            nfcAvailable = nfcAvailable, usbAvailable = usbAvailable,
                            onSubmit = { pin, usb -> if (active && !busy && !creating) actions.hardwareSubmit(pin, usb) },
                            onCancel = { if (active) actions.hardwareCancel() }))
                    }
                }
            }
        }
}
