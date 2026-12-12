package com.fairuniversal.offlineotp.ui.vault

import androidx.compose.runtime.Composable
import com.fairuniversal.offlineotp.ui.unlock.*
import com.fairuniversal.offlineotp.ui.portable.HardwareInteractionPolicy

/** Ephemeral presentation requests, not engine state or saved drafts. Hosts supply guarded
 * effects and capability/wording values; secrets remain in the common leaf forms. Ordinary
 * classes deliberately avoid value-bearing generated diagnostic strings.
 */
enum class HardwareRemovalPhase { CONFIRM, REMOVING, REMOVED, FAILED }
enum class HardwareCopyPhase { SELECT, CONFIRM, WRITING, COPIED, FAILED, NO_KEY }
enum class HardwareEnrollmentPhase { INPUT, WORKING, ENROLLED, FAILED }

sealed interface HardwareSurface {
    class Enrollment(
        val inputKey: Any,
        val busy: Boolean,
        val result: String?,
        val onSubmit: (CharArray) -> Unit,
        val onDismiss: () -> Unit,
        val title: String? = null,
        val primaryWarning: String? = null,
        val secondaryWarning: String? = null,
        val pinLabel: String? = null,
        val busyLabel: String? = null,
        val submitLabel: String? = null,
        val cancelLabel: String? = null,
        val doneLabel: String? = null,
        val hideSecondaryWarning: Boolean = false,
        val strings: HardwareEnrollmentStrings = HardwareEnrollmentStrings()
    ) : HardwareSurface

    class Unlock(
        val busy: Boolean,
        val error: String?,
        val onSubmit: (CharArray) -> Unit,
        val onDismiss: () -> Unit,
        val onCancel: () -> Unit = onDismiss,
        val inputKey: Any = Unit,
        val transportNotice: String? = null,
        val pinLabel: String? = null,
        val confirmLabel: String? = null,
        val dismissLabel: String? = null,
        val cancelBusyLabel: String? = null,
        val busyNotice: String? = null,
        val strings: HardwareUnlockStrings = HardwareUnlockStrings()
    ) : HardwareSurface

    class Copy(
        val inputKey: Any,
        val labels: List<String>,
        val selected: Int,
        val selecting: Boolean,
        val confirming: Boolean,
        val message: String?,
        val onSelect: (Int) -> Unit,
        val onSubmit: (CharArray) -> Unit,
        val onDismiss: () -> Unit,
        val transportNotice: String? = null,
        val requireTouchLabel: String? = null,
        val initialRequireTouch: Boolean = DEFAULT_HARDWARE_COPY_REQUIRE_TOUCH,
        val confirmLabel: String? = null,
        val dismissLabel: String? = null,
        val onSubmitWithTouch: ((CharArray, Boolean) -> Unit)? = null,
        val strings: HardwareCopyStrings = HardwareCopyStrings()
    ) : HardwareSurface

    class Oath(
        val inputKey: Any,
        val labels: List<String>,
        val codes: List<String?>,
        val counters: List<Boolean>,
        val busy: Boolean,
        val message: String?,
        val onSubmit: (CharArray, Int?) -> Unit,
        val onDismiss: () -> Unit,
        val onCopyCode: ((Int) -> Unit)? = null,
        val onDelete: ((CharArray, Int) -> Unit)? = null,
        val onRename: ((CharArray, Int, String, String) -> Unit)? = null,
        val strings: HardwareOathDialogStrings = HardwareOathDialogStrings()
    ) : HardwareSurface {
        private var accepting = true

        private fun claim(index: Int?): Boolean {
            if (!accepting || busy || (index != null && index !in labels.indices)) return false
            accepting = false
            return true
        }

        /** Read/explicit account calculation. Selecting an HOTP action is per-command consent. */
        fun submit(pin: CharArray, index: Int?) {
            if (claim(index)) onSubmit(pin, index) else pin.fill('\u0000')
        }

        fun delete(pin: CharArray, index: Int) {
            val effect = onDelete
            if (effect != null && claim(index)) effect(pin, index) else pin.fill('\u0000')
        }

        fun rename(pin: CharArray, index: Int, issuer: String, name: String) {
            val effect = onRename
            if (effect != null && HardwareInteractionPolicy.canRename(busy, true, name, "RENAME") && claim(index))
                effect(pin, index, issuer, name)
            else pin.fill('\u0000')
        }

        fun copy(index: Int) {
            if (accepting && !busy && index in labels.indices && codes.getOrNull(index) != null) onCopyCode?.invoke(index)
        }

        fun dismiss() { accepting = false; onDismiss() }
    }
    class Transport(
        val busy: Boolean,
        val error: String?,
        val nfcAvailable: Boolean,
        val usbAvailable: Boolean,
        val onSubmit: (String, Boolean) -> Unit,
        val onCancel: () -> Unit,
        val strings: HardwareTransportStrings = HardwareTransportStrings()
    ) : HardwareSurface

    class Removal(
        val phase: HardwareRemovalPhase,
        val onRemove: () -> Unit,
        val onDismiss: () -> Unit,
        val strings: HardwareOperationStrings = HardwareOperationStrings()
    ) : HardwareSurface {
        val message: String get() = when (phase) {
            HardwareRemovalPhase.CONFIRM -> strings.removeQuestion
            HardwareRemovalPhase.REMOVING -> strings.removing
            HardwareRemovalPhase.REMOVED -> strings.removed
            HardwareRemovalPhase.FAILED -> strings.removalFailed
        }
        fun confirm() {
            if (phase == HardwareRemovalPhase.CONFIRM) onRemove() else onDismiss()
        }
    }

    class CopyWorkflow(
        val inputKey: Any,
        val labels: List<String>,
        val selected: Int,
        val phase: HardwareCopyPhase,
        val onSelect: (Int) -> Unit,
        val onSubmit: (CharArray) -> Unit,
        val onDismiss: () -> Unit,
        val strings: HardwareCopyStrings = HardwareCopyStrings(),
        val progress: HardwareOperationStrings = HardwareOperationStrings()
    ) : HardwareSurface {
        val message: String? get() = when (phase) {
            HardwareCopyPhase.SELECT, HardwareCopyPhase.CONFIRM -> null
            HardwareCopyPhase.WRITING -> progress.copying
            HardwareCopyPhase.COPIED -> progress.copied
            HardwareCopyPhase.FAILED -> progress.copyUncertain
            HardwareCopyPhase.NO_KEY -> progress.noKey
        }
        fun select(index: Int) {
            if (phase == HardwareCopyPhase.SELECT && index in labels.indices) onSelect(index)
        }
        fun submit(pin: CharArray) {
            if (phase == HardwareCopyPhase.CONFIRM && selected in labels.indices) onSubmit(pin)
            else pin.fill('\u0000')
        }
    }

    class EnrollmentWorkflow(
        val inputKey: Any,
        val phase: HardwareEnrollmentPhase,
        val onSubmit: (CharArray) -> Unit,
        val onDismiss: () -> Unit,
        val strings: HardwareEnrollmentStrings = HardwareEnrollmentStrings(),
        val progress: HardwareOperationStrings = HardwareOperationStrings()
    ) : HardwareSurface {
        val result: String? get() = when (phase) {
            HardwareEnrollmentPhase.ENROLLED -> progress.enrolled
            HardwareEnrollmentPhase.FAILED -> progress.enrollmentUncertain
            else -> null
        }
        fun submit(pin: CharArray) {
            if (phase == HardwareEnrollmentPhase.INPUT) onSubmit(pin) else pin.fill('\u0000')
        }
    }

}

/** Common selection and argument assembly for this presentation family. */
@Composable
fun HardwareSurfaceContent(surface: HardwareSurface) {
    when (surface) {
        is HardwareSurface.Removal -> ConfirmationSurfaceContent(ConfirmationSurface.Message(
            title = surface.strings.removalTitle, message = surface.message,
            confirmLabel = if (surface.phase == HardwareRemovalPhase.CONFIRM) surface.strings.removeAction else surface.strings.close,
            dismissLabel = surface.strings.cancel, onConfirm = surface::confirm, onDismiss = surface.onDismiss
        ))
        is HardwareSurface.CopyWorkflow -> HardwareSurfaceContent(HardwareSurface.Copy(
            inputKey = surface.inputKey, labels = surface.labels, selected = surface.selected,
            selecting = surface.phase == HardwareCopyPhase.SELECT, confirming = surface.phase == HardwareCopyPhase.CONFIRM,
            message = surface.message, onSelect = surface::select, onSubmit = surface::submit,
            onDismiss = surface.onDismiss, strings = surface.strings
        ))
        is HardwareSurface.EnrollmentWorkflow -> HardwareSurfaceContent(HardwareSurface.Enrollment(
            inputKey = surface.inputKey, busy = surface.phase == HardwareEnrollmentPhase.WORKING,
            result = surface.result, onSubmit = surface::submit, onDismiss = surface.onDismiss, strings = surface.strings
        ))
        is HardwareSurface.Transport -> HardwareTransportDialog(
            busy = surface.busy,
            error = surface.error,
            nfcAvailable = surface.nfcAvailable,
            usbAvailable = surface.usbAvailable,
            onSubmit = surface.onSubmit,
            onCancel = surface.onCancel,
            strings = surface.strings
        )
        is HardwareSurface.Enrollment -> HardwareEnrollmentDialog(
            inputKey = surface.inputKey,
            busy = surface.busy,
            result = surface.result,
            onSubmit = surface.onSubmit,
            onDismiss = surface.onDismiss,
            title = surface.title,
            primaryWarning = surface.primaryWarning,
            secondaryWarning = surface.secondaryWarning,
            pinLabel = surface.pinLabel,
            busyLabel = surface.busyLabel,
            submitLabel = surface.submitLabel,
            cancelLabel = surface.cancelLabel,
            doneLabel = surface.doneLabel,
            hideSecondaryWarning = surface.hideSecondaryWarning,
            strings = surface.strings
        )
        is HardwareSurface.Unlock -> HardwareUnlockDialog(
            busy = surface.busy,
            error = surface.error,
            onSubmit = surface.onSubmit,
            onDismiss = surface.onDismiss,
            onCancel = surface.onCancel,
            inputKey = surface.inputKey,
            transportNotice = surface.transportNotice,
            pinLabel = surface.pinLabel,
            confirmLabel = surface.confirmLabel,
            dismissLabel = surface.dismissLabel,
            cancelBusyLabel = surface.cancelBusyLabel,
            busyNotice = surface.busyNotice,
            strings = surface.strings
        )
        is HardwareSurface.Copy -> HardwareCopyDialog(
            inputKey = surface.inputKey,
            labels = surface.labels,
            selected = surface.selected,
            selecting = surface.selecting,
            confirming = surface.confirming,
            message = surface.message,
            onSelect = surface.onSelect,
            onSubmit = surface.onSubmit,
            onDismiss = surface.onDismiss,
            transportNotice = surface.transportNotice,
            requireTouchLabel = surface.requireTouchLabel,
            initialRequireTouch = surface.initialRequireTouch,
            confirmLabel = surface.confirmLabel,
            dismissLabel = surface.dismissLabel,
            onSubmitWithTouch = surface.onSubmitWithTouch,
            strings = surface.strings
        )
        is HardwareSurface.Oath -> HardwareOathDialog(
            inputKey = surface.inputKey,
            labels = surface.labels,
            codes = surface.codes,
            counters = surface.counters,
            busy = surface.busy,
            message = surface.message,
            onSubmit = surface::submit,
            onDismiss = surface::dismiss,
            onCopyCode = if (surface.onCopyCode != null) surface::copy else null,
            onDelete = if (surface.onDelete != null) surface::delete else null,
            onRename = if (surface.onRename != null) surface::rename else null,
            strings = surface.strings
        )
    }
}
