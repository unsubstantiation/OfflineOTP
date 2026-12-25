package com.fairuniversal.offlineotp.ui.vault

import androidx.compose.runtime.Composable
import com.fairuniversal.offlineotp.ui.unlock.*
import com.fairuniversal.offlineotp.ui.portable.HardwareInteractionPolicy

/** Ephemeral presentation requests, not engine state or saved drafts. Hosts supply guarded
 * effects and capability/wording values; secrets remain in the common leaf forms. Ordinary
 * classes deliberately avoid value-bearing generated diagnostic strings.
 */
typealias HardwareRemovalPhase = com.fairuniversal.offlineotp.ui.portable.PortableHardwareRemovalPhase
typealias HardwareCopyPhase = com.fairuniversal.offlineotp.ui.portable.HardwareSeedCopyStage
typealias HardwareEnrollmentPhase = com.fairuniversal.offlineotp.ui.portable.HardwareEnrollmentStage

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
        val strings: HardwareEnrollmentStrings = HardwareEnrollmentStrings(),
        val transportActions: List<HardwareEnrollmentAction>? = null,
        val onTransportSubmit: ((String, CharArray) -> Unit)? = null,
        val cancelWhileBusy: Boolean = false,
        val message: String? = null,
        /** Platform enrollments (Windows Hello, a fingerprint reader) have no PIN to type: the
         * method's own prompt is the confirmation, so the field is not drawn and confirming
         * submits an empty PIN. */
        val hidePinField: Boolean = false
    ) : HardwareSurface

    /** Portable transports share the native enrollment form, not a second PIN/layout owner. */
    class EnrollmentTransports(
        val inputKey: Any,
        val busy: Boolean,
        val title: String,
        val primaryWarning: String,
        val secondaryWarning: String,
        val pinLabel: String,
        val busyLabel: String,
        val cancelLabel: String,
        val message: String?,
        actions: List<HardwareEnrollmentAction>,
        val onSubmit: (String, CharArray) -> Unit,
        val onDismiss: () -> Unit
    ) : HardwareSurface {
        val actions: List<HardwareEnrollmentAction> = actions.toList()
        private var active = true
        fun submit(id: String, pin: CharArray) {
            if (active && !busy && pin.size <= com.fairuniversal.offlineotp.ui.portable.PortableInputBounds.MAX_TEXT_CHARS &&
                actions.count { it.id == id } == 1 && actions.any { it.id == id && it.enabled }) {
                active = false
                onSubmit(id, pin)
            } else pin.fill('\u0000')
        }
        fun dismiss() { active = false; onDismiss() }
    }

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
        val strings: HardwareUnlockStrings = com.fairuniversal.offlineotp.ui.unlock.HardwareUnlockWording.of()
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
        val strings: HardwareCopyStrings = HardwareCopyWording.of(),
        val busy: Boolean = false,
        val selectionNotice: String? = null,
        val consentLabel: String? = null,
        val transportActions: List<HardwareCopyTransport>? = null,
        val onTransportSubmit: ((String, CharArray, Boolean, Boolean) -> Unit)? = null
    ) : HardwareSurface

    class SeedCopyTransports(
        val inputKey: Any,
        labels: List<String>,
        val selected: Int,
        val busy: Boolean,
        val message: String?,
        val selectionNotice: String,
        val requireTouchLabel: String?,
        val consentLabel: String?,
        val initialRequireTouch: Boolean,
        actions: List<HardwareCopyTransport>,
        val onSelect: (Int) -> Unit,
        val onSubmit: (String, CharArray, Boolean, Boolean) -> Unit,
        val onDismiss: () -> Unit,
        val strings: HardwareCopyStrings
    ) : HardwareSurface {
        val labels: List<String> = labels.toList()
        val actions: List<HardwareCopyTransport> = actions.toList()
        private var active = true
        fun select(index: Int) { if (active && !busy && selected < 0 && index in labels.indices) onSelect(index) }
        fun submit(id: String, pin: CharArray, touch: Boolean, consent: Boolean) {
            if (active && selected in labels.indices && pin.size <= com.fairuniversal.offlineotp.ui.portable.PortableInputBounds.MAX_TEXT_CHARS &&
                actions.count { it.id == id } == 1 && HardwareInteractionPolicy.canCopy(busy, true, consent,
                    actions.any { it.id == id && it.enabled })) {
                active = false; onSubmit(id, pin, touch, consent)
            } else pin.fill('\u0000')
        }
        fun dismiss() { active = false; onDismiss() }
    }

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
        val strings: HardwareOathDialogStrings = HardwareOathDialogWording.of(),
        val transportControls: HardwareOathTransportControls? = null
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
        private var accepting = true
        fun confirm() {
            if (!accepting) return
            accepting = false
            if (phase == HardwareRemovalPhase.CONFIRM) onRemove() else onDismiss()
        }
        fun dismiss() { accepting = false; onDismiss() }
    }

    class CopyWorkflow(
        val inputKey: Any,
        val labels: List<String>,
        val selected: Int,
        val phase: HardwareCopyPhase,
        val onSelect: (Int) -> Unit,
        val onSubmit: (CharArray) -> Unit,
        val onDismiss: () -> Unit,
        val strings: HardwareCopyStrings = HardwareCopyWording.of(),
        val progress: HardwareOperationStrings = HardwareOperationStrings()
    ) : HardwareSurface {
        val message: String? get() = com.fairuniversal.offlineotp.ui.portable.HardwareSeedCopyPresentation.message(
            phase, progress.copying, progress.copied, progress.copyUncertain, progress.noKey)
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
        val progress: HardwareOperationStrings = HardwareOperationStrings(),
        /** Platform enrollments draw no PIN field; see [Enrollment.hidePinField]. The title and
         * warning overrides replace the security-key sentences the defaults carry. */
        val hidePinField: Boolean = false,
        val title: String? = null,
        val primaryWarning: String? = null,
        val busyLabel: String? = null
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
            dismissLabel = surface.strings.cancel, onConfirm = surface::confirm, onDismiss = surface::dismiss
        ))
        is HardwareSurface.CopyWorkflow -> HardwareSurfaceContent(HardwareSurface.Copy(
            inputKey = surface.inputKey, labels = surface.labels, selected = surface.selected,
            selecting = surface.phase == HardwareCopyPhase.SELECT, confirming = surface.phase == HardwareCopyPhase.CONFIRM,
            message = surface.message, onSelect = surface::select, onSubmit = surface::submit,
            onDismiss = surface.onDismiss, strings = surface.strings
        ))
        is HardwareSurface.EnrollmentWorkflow -> HardwareSurfaceContent(HardwareSurface.Enrollment(
            inputKey = surface.inputKey, busy = surface.phase == HardwareEnrollmentPhase.WORKING,
            result = surface.result, onSubmit = surface::submit, onDismiss = surface.onDismiss, strings = surface.strings,
            title = surface.title, primaryWarning = surface.primaryWarning, busyLabel = surface.busyLabel,
            hidePinField = surface.hidePinField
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
        is HardwareSurface.EnrollmentTransports -> HardwareSurfaceContent(HardwareSurface.Enrollment(
            inputKey = surface.inputKey, busy = surface.busy, result = null,
            onSubmit = { it.fill('\u0000') }, onDismiss = surface::dismiss,
            title = surface.title, primaryWarning = surface.primaryWarning,
            secondaryWarning = surface.secondaryWarning, pinLabel = surface.pinLabel,
            busyLabel = surface.busyLabel, cancelLabel = surface.cancelLabel,
            transportActions = surface.actions, onTransportSubmit = surface::submit,
            cancelWhileBusy = true, message = surface.message
        ))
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
            strings = surface.strings,
            transportActions = surface.transportActions, onTransportSubmit = surface.onTransportSubmit,
            cancelWhileBusy = surface.cancelWhileBusy, message = surface.message,
            hidePinField = surface.hidePinField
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
        is HardwareSurface.SeedCopyTransports -> HardwareSurfaceContent(HardwareSurface.Copy(
            inputKey = surface.inputKey, labels = surface.labels, selected = surface.selected,
            selecting = surface.selected < 0, confirming = surface.selected in surface.labels.indices,
            busy = surface.busy, message = surface.message, selectionNotice = surface.selectionNotice,
            requireTouchLabel = surface.requireTouchLabel, consentLabel = surface.consentLabel,
            initialRequireTouch = surface.initialRequireTouch, transportActions = surface.actions,
            onSelect = surface::select, onSubmit = { it.fill('\u0000') }, onDismiss = surface::dismiss,
            onTransportSubmit = surface::submit, strings = surface.strings
        ))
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
            strings = surface.strings, busy = surface.busy, selectionNotice = surface.selectionNotice,
            consentLabel = surface.consentLabel, transportActions = surface.transportActions,
            onTransportSubmit = surface.onTransportSubmit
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
            strings = surface.strings, transportControls = surface.transportControls
        )
    }
}
