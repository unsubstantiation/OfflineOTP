package com.fairuniversal.offlineotp.ui.vault

import androidx.compose.runtime.Composable
import com.fairuniversal.offlineotp.ui.portable.PortablePasswordImportMode

/** Import presentation values and effects shared by every host. File bytes, engine plans,
 * storage handles and session authority stay in the adapters. Requests are not saved state;
 * ordinary classes avoid generated diagnostics containing account names or callback captures.
 * Secret drafts remain only in the existing common leaf forms, which clear before callbacks.
 */
sealed interface ImportSurface {

    /** Which screen-region failure the import form words, when the failure is the region path's. */
    enum class RegionFailureKind { CAPTURE, SCAN }

    class Email(
        val inputKey: Any,
        val busy: Boolean,
        val count: Int?,
        val failed: Boolean,
        val onRead: (String) -> Unit,
        val onConfirm: () -> Unit,
        val onDismiss: () -> Unit,
        val strings: EmailImportStrings = EmailImportWording.of()
    ) : ImportSurface

    class SshBoss(
        val inputKey: Any,
        val busy: Boolean,
        val count: Int?,
        val failed: Boolean,
        val onRead: (String) -> Unit,
        val onConfirm: (Set<Int>) -> Unit,
        val onDismiss: () -> Unit,
        val choices: List<String>,
        val secretLabel: String? = null,
        val strings: SshBossImportStrings = SshBossImportWording.of()
    ) : ImportSurface

    class Uri(
        val inputKey: Any,
        val message: String?,
        val collecting: Boolean,
        val onSubmit: (String, Boolean) -> Unit,
        val allowAdditionalInitially: Boolean = false,
        val onDismiss: () -> Unit,
        val imageBusy: Boolean = false,
        val imageReady: Boolean = false,
        val imageFailed: Boolean = false,
        val onChooseImage: ((Boolean) -> Unit)? = null,
        val onDiscardImage: () -> Unit = {},
        val onImportImage: (Boolean) -> Unit = {},
        val onScanCamera: ((Boolean) -> Unit)? = null,
        val onScanRegion: ((Boolean) -> Unit)? = null,
        val cameraInput: Boolean = false,
        /** Words the failure as a screen-region one while a failure is shown; null keeps the file/camera wording. */
        val regionFailure: RegionFailureKind? = null,
        val strings: UriImportStrings = UriImportWording.of()
    ) : ImportSurface {
        /** Replace only the app-owned camera transition; preserve the current URI/image payload. */
        fun withCameraAction(action: (Boolean) -> Unit): Uri = Uri(
            inputKey = inputKey, message = message, collecting = collecting,
            onSubmit = onSubmit, allowAdditionalInitially = allowAdditionalInitially,
            onDismiss = onDismiss, imageBusy = imageBusy,
            imageReady = imageReady, imageFailed = imageFailed, onChooseImage = onChooseImage,
            onDiscardImage = onDiscardImage, onImportImage = onImportImage,
            onScanCamera = action, onScanRegion = onScanRegion, cameraInput = cameraInput,
            regionFailure = regionFailure, strings = strings
        )
    }

    class Password(
        val inputKey: Any,
        val busy: Boolean,
        val count: Int?,
        val failed: Boolean,
        val onRead: (PortablePasswordImportMode) -> Unit,
        val onConfirm: () -> Unit,
        val onDismiss: () -> Unit,
        val strings: SharedPasswordImportStrings = SharedPasswordImportWording.of()
    ) : ImportSurface

    class Preferences(
        val busy: Boolean,
        val count: Int?,
        val skipped: Int,
        val failed: Boolean,
        val onConfirm: () -> Unit,
        val onDismiss: () -> Unit,
        val platformName: String = "desktop",
        val applyDetail: String? = null,
        val failureText: String? = null,
        val retryError: String? = null,
        val strings: PreferencesImportStrings = PreferencesImportWording.of()
    ) : ImportSurface
    class Thunderbird(
        val busy: Boolean,
        val count: Int?,
        val failed: Boolean,
        val onConfirm: () -> Unit,
        val onDismiss: () -> Unit,
        val retryAllowed: Boolean = false,
        val title: String? = null,
        val message: String? = null,
        val errorText: String? = null,
        val confirmLabel: String? = null,
        val dismissLabel: String? = null,
        val strings: ThunderbirdImportStrings = ThunderbirdImportWording.of()
    ) : ImportSurface {
        val canImport: Boolean get() = count != null && !busy && (!failed || retryAllowed)
        fun confirm() {
            if (busy) return
            if (canImport) onConfirm() else onDismiss()
        }
        val displayMessage: String get() = message ?: when {
            busy -> strings.reading
            failed -> strings.failed
            count != null -> strings.question(count)
            else -> strings.preparing
        }
    }

}

/** Sole selection/argument owner for the import form family. */
@Composable
fun ImportSurfaceContent(surface: ImportSurface) {
    when (surface) {
        is ImportSurface.Thunderbird -> ConfirmationSurfaceContent(ConfirmationSurface.Message(
            title = surface.title ?: surface.strings.title,
            message = surface.displayMessage,
            busy = surface.busy,
            error = surface.errorText,
            confirmLabel = surface.confirmLabel ?: if (surface.canImport) surface.strings.importAction else surface.strings.close,
            dismissLabel = surface.dismissLabel ?: surface.strings.cancel,
            onConfirm = surface::confirm,
            onDismiss = surface.onDismiss
        ))
        is ImportSurface.Email -> EmailImportDialog(
            inputKey = surface.inputKey,
            busy = surface.busy,
            count = surface.count,
            failed = surface.failed,
            onRead = surface.onRead,
            onConfirm = surface.onConfirm,
            onDismiss = surface.onDismiss,
            strings = surface.strings
        )
        is ImportSurface.SshBoss -> SshBossImportDialog(
            inputKey = surface.inputKey,
            busy = surface.busy,
            count = surface.count,
            failed = surface.failed,
            onRead = surface.onRead,
            onConfirm = surface.onConfirm,
            onDismiss = surface.onDismiss,
            choices = surface.choices,
            secretLabel = surface.secretLabel,
            strings = surface.strings
        )
        is ImportSurface.Uri -> UriImportDialog(
            inputKey = surface.inputKey,
            message = surface.message,
            collecting = surface.collecting,
            onSubmit = surface.onSubmit,
            onDismiss = surface.onDismiss,
            imageBusy = surface.imageBusy,
            imageReady = surface.imageReady,
            imageFailed = surface.imageFailed,
            allowAdditionalInitially = surface.allowAdditionalInitially,
            onChooseImage = surface.onChooseImage,
            onDiscardImage = surface.onDiscardImage,
            onImportImage = surface.onImportImage,
            onScanCamera = surface.onScanCamera,
            onScanRegion = surface.onScanRegion,
            cameraInput = surface.cameraInput,
            regionFailure = surface.regionFailure,
            strings = surface.strings
        )
        is ImportSurface.Password -> SharedPasswordImportDialog(
            inputKey = surface.inputKey,
            busy = surface.busy,
            count = surface.count,
            failed = surface.failed,
            onRead = surface.onRead,
            onConfirm = surface.onConfirm,
            onDismiss = surface.onDismiss,
            strings = surface.strings
        )
        is ImportSurface.Preferences -> PreferencesImportDialog(
            busy = surface.busy,
            count = surface.count,
            skipped = surface.skipped,
            failed = surface.failed,
            onConfirm = surface.onConfirm,
            onDismiss = surface.onDismiss,
            platformName = surface.platformName,
            applyDetail = surface.applyDetail,
            failureText = surface.failureText,
            retryError = surface.retryError,
            strings = surface.strings
        )
    }
}
