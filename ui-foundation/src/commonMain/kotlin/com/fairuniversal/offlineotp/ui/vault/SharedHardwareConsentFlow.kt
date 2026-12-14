package com.fairuniversal.offlineotp.ui.vault

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import com.fairuniversal.offlineotp.ui.portable.*

/** Sole hardware consent form selector; native hosts do not choose warning layout or defaults. */
@Composable
fun HardwareConsentFlowContent(flow: HardwareConsentFlow, onConfirmed: (CharArray) -> Unit, onDismiss: () -> Unit) {
    DisposableEffect(flow) { onDispose { flow.close() } }
    if (flow.kind == HardwareConsentKind.ENROLL_UNLOCK) {
        HardwareSurfaceContent(HardwareSurface.Enrollment(inputKey = flow, busy = false, result = null,
            onSubmit = { pin -> if (flow.confirm()) onConfirmed(pin) else pin.fill('\u0000') },
            onDismiss = { flow.close(); onDismiss() }, title = flow.title, primaryWarning = flow.warning,
            hideSecondaryWarning = true, pinLabel = flow.text(HardwareConsentText.PIN),
            submitLabel = flow.text(HardwareConsentText.CONFIRM), cancelLabel = flow.text(HardwareConsentText.CANCEL)))
    } else ConfirmationSurfaceContent(ConfirmationSurface.Message(title = flow.title, message = flow.warning,
        confirmLabel = flow.text(HardwareConsentText.CONFIRM), dismissLabel = flow.text(HardwareConsentText.CANCEL),
        onConfirm = { if (flow.confirm()) onConfirmed(charArrayOf()) }, onDismiss = { flow.close(); onDismiss() }))
}
