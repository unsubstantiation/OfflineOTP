package com.fairuniversal.offlineotp.ui.unlock

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/** Ephemeral locked-startup presentation; authentication/session authority remains native.
 * The optional credential slot is the existing Android OS-policy container around a common field,
 * not permission to provide a separate native credential widget or application layout.
 */
sealed class StartupSurface {
    final override fun toString(): String = "StartupSurface(redacted)"

    class Setup(
        val state: SetupWizardState,
        val strings: SharedSetupWizardStrings = SharedSetupWizardWording.of(),
        val chrome: SharedSetupStrings = SharedSetupWording.of(),
        val onCreate: (String, String) -> Unit,
        val onRestore: () -> Unit,
        val onFinish: () -> Unit,
        val credentialOptions: (@Composable () -> Unit)? = null
    ) : StartupSurface()

    class Unlock(
        val strings: UnlockStrings,
        val onSubmit: (String) -> Unit,
        val modifier: Modifier = Modifier,
        val error: String? = null,
        val busy: Boolean = false,
        val hint: String? = null,
        val onHardwareUnlock: (() -> Unit)? = null,
        val quickUnlockLabel: String? = null,
        val onSecurityKeyUnlock: (() -> Unit)? = null,
        val title: String = strings.title,
        val message: String? = strings.message,
        val credentialInput: (@Composable () -> Unit)? = null,
        val hostCanSubmit: Boolean = true,
        val onBiometric: (() -> Unit)? = null,
        val biometricLabel: String? = null,
        val credentialOptions: (@Composable () -> Unit)? = null
    ) : StartupSurface()
}

/** Native initialization projects a value, not its own setup-versus-unlock render branch.
 * Evaluate only the selected typed request; no credentials are loaded to choose the other form.
 */
class StartupPresentation(
    private val creating: Boolean,
    private val setup: () -> StartupSurface.Setup?,
    private val unlock: () -> StartupSurface.Unlock?
) {
    fun request(): StartupSurface? = if (creating) setup() else unlock()
    override fun toString(): String = "StartupPresentation(redacted)"
}

@Composable
fun StartupPresentationContent(presentation: StartupPresentation) {
    presentation.request()?.let { StartupSurfaceContent(it) }
}

/** Sole selector/caller of the common first-run wizard and locked-vault screen. */
@Composable
fun StartupSurfaceContent(surface: StartupSurface) {
    com.fairuniversal.offlineotp.ui.vault.OfflineOtpApp(
        com.fairuniversal.offlineotp.ui.vault.AppDestination.Locked(surface)
    )
}

@Composable
internal fun StartupBody(surface: StartupSurface) {
    when (surface) {
        is StartupSurface.Setup -> SharedSetupWizardScreen(
            state = surface.state, strings = surface.strings, chrome = surface.chrome,
            onCreate = surface.onCreate, onRestore = surface.onRestore, onFinish = surface.onFinish,
            credentialOptions = surface.credentialOptions)
        is StartupSurface.Unlock -> SharedUnlockScreen(
            strings = surface.strings, onSubmit = surface.onSubmit, modifier = surface.modifier,
            error = surface.error, busy = surface.busy, hint = surface.hint,
            onHardwareUnlock = surface.onHardwareUnlock, quickUnlockLabel = surface.quickUnlockLabel,
            onSecurityKeyUnlock = surface.onSecurityKeyUnlock, title = surface.title, message = surface.message,
            credentialInput = surface.credentialInput, hostCanSubmit = surface.hostCanSubmit,
            onBiometric = surface.onBiometric, biometricLabel = surface.biometricLabel,
            credentialOptions = surface.credentialOptions)
    }
}
