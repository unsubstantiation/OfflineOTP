package com.fairuniversal.offlineotp.ui.unlock

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.input.PasswordVisualTransformation
import com.fairuniversal.offlineotp.ui.portable.PortableInputBounds
import com.fairuniversal.offlineotp.ui.vault.ForestText
import com.fairuniversal.offlineotp.ui.vault.ForestTextAction
import com.fairuniversal.offlineotp.ui.vault.ForestTextField
import com.fairuniversal.offlineotp.ui.vault.SharedDialogFrame

/** A host capability, not a device handle or enrollment authority. */
class HardwareEnrollmentAction(val id: String, val label: String, val enabled: Boolean)

@Composable
fun HardwareEnrollmentDialog(
    inputKey: Any,
    busy: Boolean,
    result: String?,
    onSubmit: (CharArray) -> Unit,
    onDismiss: () -> Unit,
    title: String? = null,
    primaryWarning: String? = null,
    secondaryWarning: String? = null,
    pinLabel: String? = null,
    busyLabel: String? = null,
    submitLabel: String? = null,
    cancelLabel: String? = null,
    doneLabel: String? = null,
    hideSecondaryWarning: Boolean = false,
    strings: HardwareEnrollmentStrings = HardwareEnrollmentStrings(),
    transportActions: List<HardwareEnrollmentAction>? = null,
    onTransportSubmit: ((String, CharArray) -> Unit)? = null,
    cancelWhileBusy: Boolean = false,
    message: String? = null,
    /** Platform enrollments confirm through the method's own prompt, not a typed PIN. */
    hidePinField: Boolean = false
) {
    var pin by remember(inputKey) { mutableStateOf("") }
    val secondary = when {
        hideSecondaryWarning -> null
        secondaryWarning != null -> secondaryWarning
        else -> strings.secondaryWarning
    }
    fun close() {
        if (busy && !cancelWhileBusy) return
        pin = ""
        onDismiss()
    }
    val enrolled = result != null
    SharedDialogFrame(
        title = title ?: strings.title,
        onDismiss = { close() },
        confirmLabel = if (enrolled) doneLabel ?: strings.doneLabel
            else if (transportActions == null) submitLabel ?: strings.submitLabel else null,
        onConfirm = {
            if (!busy && enrolled) {
                pin = ""
                onDismiss()
            } else if (!busy && transportActions == null) {
                val submitted = pin.toCharArray()
                pin = ""
                onSubmit(submitted)
            }
        },
        confirmEnabled = !busy,
        // Once the key is enrolled the only way out is Done, as it was before the frame.
        dismissLabel = if (enrolled) null else cancelLabel ?: strings.cancelLabel,
        dismissEnabled = !busy || cancelWhileBusy,
        message = message,
        content = {
            ForestText(text = primaryWarning ?: strings.primaryWarning)
            if (!secondary.isNullOrEmpty()) ForestText(text = secondary)
            if (busy) ForestText(text = busyLabel ?: strings.busyLabel)
            else if (enrolled) ForestText(text = result)
            else if (hidePinField) Unit
            else ForestTextField(value = pin, onValueChange = { if (it.length <= PortableInputBounds.MAX_TEXT_CHARS) pin = it },
                singleLine = true, label = { ForestText(text = pinLabel ?: strings.pinLabel) }, visualTransformation = PasswordVisualTransformation())
            if (!enrolled) transportActions?.forEach { action ->
                ForestTextAction(text = action.label, enabled = !busy && action.enabled, onClick = {
                    if (!busy && action.enabled && onTransportSubmit != null) {
                        val submitted = pin.toCharArray(); pin = ""
                        onTransportSubmit(action.id, submitted)
                    }
                })
            }
        }
    )
}
