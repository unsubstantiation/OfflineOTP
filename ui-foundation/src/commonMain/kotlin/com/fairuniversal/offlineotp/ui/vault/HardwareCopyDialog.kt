package com.fairuniversal.offlineotp.ui.vault

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import com.fairuniversal.offlineotp.ui.portable.PortableInputBounds

/**
 * Whether a copied account starts out requiring a touch on the key for every future code.
 *
 * One value, because the three hosts had three answers: the desktop always required a touch and
 * offered no choice, the Apple seed picker defaulted its toggle to on, and the phone's checkbox
 * started unchecked — so the common case there produced a key-held account that anyone holding the
 * key could read a code from. A host that offers the choice starts from this value; a host that
 * hides the checkbox must copy with it.
 */
const val DEFAULT_HARDWARE_COPY_REQUIRE_TOUCH = true

/** Transport capability metadata, never a hardware handle or credential. */
class HardwareCopyTransport(val id: String, val label: String, val enabled: Boolean)

@Composable
fun HardwareCopyDialog(
    inputKey: Any,
    labels: List<String>,
    selected: Int,
    selecting: Boolean,
    confirming: Boolean,
    message: String?,
    onSelect: (Int) -> Unit,
    onSubmit: (CharArray) -> Unit,
    onDismiss: () -> Unit,
    transportNotice: String? = null,
    requireTouchLabel: String? = null,
    initialRequireTouch: Boolean = DEFAULT_HARDWARE_COPY_REQUIRE_TOUCH,
    confirmLabel: String? = null,
    dismissLabel: String? = null,
    onSubmitWithTouch: ((CharArray, Boolean) -> Unit)? = null,
    strings: HardwareCopyStrings = HardwareCopyWording.of(),
    busy: Boolean = false,
    selectionNotice: String? = null,
    consentLabel: String? = null,
    transportActions: List<HardwareCopyTransport>? = null,
    onTransportSubmit: ((String, CharArray, Boolean, Boolean) -> Unit)? = null
) {
    var pin by remember(inputKey) { mutableStateOf("") }
    var requireTouch by remember(inputKey, selected) { mutableStateOf(initialRequireTouch) }
    var consent by remember(inputKey, selected) { mutableStateOf(false) }
    SharedDialogFrame(
        title = strings.title,
        onDismiss = { pin = ""; consent = false; onDismiss() },
        confirmLabel = if (confirming && transportActions == null) confirmLabel ?: strings.confirm else null,
        onConfirm = if (confirming) {
            {
                if (!busy && transportActions == null && selected in labels.indices && (consentLabel == null || consent)) {
                    val value = pin.toCharArray(); pin = ""; consent = false
                    if (onSubmitWithTouch != null) onSubmitWithTouch(value, requireTouch) else onSubmit(value)
                }
            }
        } else null,
        confirmEnabled = !busy && (consentLabel == null || consent),
        dismissLabel = dismissLabel ?: strings.dismiss,
        message = message,
        content = {
            if (selecting) {
                Text(text = strings.chooseNote)
                if (!selectionNotice.isNullOrEmpty()) Text(text = selectionNotice)
                if (labels.isEmpty()) Text(text = strings.empty)
                labels.forEachIndexed { index, label -> ForestTextAction(text = label, enabled = !busy, onClick = { if (!busy) onSelect(index) }) }
            } else {
                Text(text = labels.getOrNull(selected).orEmpty())
                Text(text = transportNotice ?: strings.transportNotice)
                if (confirming && requireTouchLabel != null) {
                    SharedToggleRow(
                        label = requireTouchLabel,
                        checked = requireTouch,
                        enabled = !busy,
                        onCheckedChange = { if (!busy) requireTouch = it }
                    )
                }
                if (confirming && consentLabel != null) SharedToggleRow(
                    label = consentLabel, checked = consent, enabled = !busy,
                    onCheckedChange = { if (!busy) consent = it }
                )
                if (confirming) OutlinedTextField(value = pin, onValueChange = { if (it.length <= PortableInputBounds.MAX_TEXT_CHARS) pin = it },
                    enabled = !busy, singleLine = true, label = { Text(text = strings.passwordLabel) }, visualTransformation = PasswordVisualTransformation())
                if (confirming) transportActions?.forEach { action ->
                    ForestTextAction(text = action.label,
                        enabled = !busy && action.enabled && (consentLabel == null || consent), onClick = {
                            if (!busy && action.enabled && (consentLabel == null || consent) &&
                                selected in labels.indices && onTransportSubmit != null) {
                                val value = pin.toCharArray(); val authorized = consent
                                pin = ""; consent = false
                                onTransportSubmit(action.id, value, requireTouch, authorized)
                            }
                        })
                }
            }
        }
    )
}
