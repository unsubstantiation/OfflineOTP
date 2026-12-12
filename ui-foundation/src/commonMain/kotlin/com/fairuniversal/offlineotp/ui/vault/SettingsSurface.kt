package com.fairuniversal.offlineotp.ui.vault

import androidx.compose.runtime.Composable
import com.fairuniversal.offlineotp.ui.portable.PortableLibraryNotice
import com.fairuniversal.offlineotp.ui.portable.PortableInputBounds

/** Ephemeral common settings/navigation presentation. Hosts project engine state and provide
 * guarded effects; this family owns widget selection and all optional field/callback assembly.
 * Never serialize these values: callbacks and request identity belong to the current host lifetime.
 */
sealed interface SettingsSurface {
    class Biometric(
        val inputKey: Any,
        val title: String,
        val detail: String,
        val passwordLabel: String,
        val confirmLabel: String,
        val cancelLabel: String,
        val initialError: String?,
        val onConfirm: (String) -> String?,
        val onDismiss: () -> Unit,
        val busy: Boolean = false,
        val operationError: String? = null
    ) : SettingsSurface {
        private var active = true
        fun confirm(password: String): String? =
            if (active && !busy && password.isNotEmpty() && password.length <= PortableInputBounds.MAX_TEXT_CHARS)
                onConfirm(password) else null
        // Closing remains available while native biometric work is pending; hosts cancel it.
        fun dismiss() { active = false; onDismiss() }
    }

    class Appearance(
        val inputKey: Any,
        val current: String,
        val blackInAuto: Boolean,
        val onSave: (String, Boolean) -> Unit,
        val onDismiss: () -> Unit,
        val strings: AppearanceStrings = AppearanceStrings(),
        val error: String? = null
    ) : SettingsSurface

    class AutoLock(
        val inputKey: Any,
        val currentSeconds: Int,
        val failed: Boolean,
        val relockOnBackground: Boolean?,
        val onSave: (Int, Boolean) -> Unit,
        val onDismiss: () -> Unit,
        val relockOnBackgroundLabel: String? = null,
        val strings: AutoLockStrings = AutoLockStrings()
    ) : SettingsSurface

    class Storage(
        val directory: String,
        val filenames: List<String>,
        val onDismiss: () -> Unit,
        val title: String? = null,
        val guidance: List<String>? = null,
        val strings: StorageLocationStrings = StorageLocationStrings()
    ) : SettingsSurface

    class AboutPage(
        val version: String,
        val onOpenLink: (String) -> Boolean,
        val libraries: List<PortableLibraryNotice>,
        val extraLinks: List<AboutLink>,
        val onVersionTap: () -> Unit,
        val onBack: () -> Unit,
        val notice: String,
        val onDismissNotice: () -> Unit,
        val strings: AboutStrings,
        val navigation: SharedNavigationStrings
    ) : SettingsSurface

    class About(
        val version: String,
        val onDismiss: () -> Unit,
        val onOpenLink: (String) -> Boolean,
        val libraries: List<PortableLibraryNotice>,
        val strings: AboutStrings = AboutStrings()
    ) : SettingsSurface
}

/** One typed dispatcher for the settings-dialog family on Android, desktop and Apple. */
@Composable
fun SettingsSurfaceContent(surface: SettingsSurface) {
    when (surface) {
        is SettingsSurface.Biometric -> BiometricEnableDialog(
            inputKey = surface.inputKey, title = surface.title, detail = surface.detail,
            passwordLabel = surface.passwordLabel, confirmLabel = surface.confirmLabel,
            cancelLabel = surface.cancelLabel, initialError = surface.initialError,
            onConfirm = surface::confirm, onDismiss = surface::dismiss,
            busy = surface.busy, operationError = surface.operationError)

        is SettingsSurface.Appearance -> AppearanceDialog(
            inputKey = surface.inputKey, current = surface.current, blackInAuto = surface.blackInAuto,
            onSave = surface.onSave, onDismiss = surface.onDismiss, strings = surface.strings,
            error = surface.error)
        is SettingsSurface.AutoLock -> AutoLockDialog(
            inputKey = surface.inputKey, currentSeconds = surface.currentSeconds,
            options = AutoLockOptions.seconds, failed = surface.failed,
            relockOnBackground = surface.relockOnBackground,
            relockOnBackgroundLabel = surface.relockOnBackgroundLabel,
            onSave = { seconds -> surface.onSave(seconds, surface.relockOnBackground == true) },
            onSaveWithBackground = if (surface.relockOnBackground == null) null else surface.onSave,
            onDismiss = surface.onDismiss, strings = surface.strings)
        is SettingsSurface.Storage -> StorageLocationDialog(
            directory = surface.directory, filenames = surface.filenames, onDismiss = surface.onDismiss,
            title = surface.title, guidance = surface.guidance, strings = surface.strings)
        is SettingsSurface.AboutPage -> SharedFeedbackPage(surface.notice, surface.onDismissNotice) {
            SharedAboutScreen(
                version = surface.version, onOpenLink = surface.onOpenLink, libraries = surface.libraries,
                extraLinks = surface.extraLinks, onVersionTap = surface.onVersionTap, onBack = surface.onBack,
                strings = surface.strings, navigation = surface.navigation)
        }
        is SettingsSurface.About -> AboutDialog(
            version = surface.version, onDismiss = surface.onDismiss, onOpenLink = surface.onOpenLink,
            libraries = surface.libraries, strings = surface.strings)
    }
}
