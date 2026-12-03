package com.fairuniversal.offlineotp.ui.vault

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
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

const val DEFAULT_HARDWARE_COPY_NOTICE =
    "This exports the secret seed to the first connected PC/SC OATH key. Connect only the intended key. Touch is required for future calculations. Existing hardware credentials with the same ID are refused, not overwritten. The vault copy remains. HOTP copies start at the stored counter and can diverge if both copies are used. Cancellation cannot undo an issued device write."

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
    transportNotice: String = DEFAULT_HARDWARE_COPY_NOTICE,
    requireTouchLabel: String? = null,
    initialRequireTouch: Boolean = DEFAULT_HARDWARE_COPY_REQUIRE_TOUCH,
    confirmLabel: String = "Export seed to connected key",
    dismissLabel: String = "Close",
    onSubmitWithTouch: ((CharArray, Boolean) -> Unit)? = null
) {
    var pin by remember(inputKey) { mutableStateOf("") }
    var requireTouch by remember(inputKey, selected) { mutableStateOf(initialRequireTouch) }
    AlertDialog(onDismissRequest = { pin = ""; onDismiss() }, title = { Text(text = "Copy OTP seed to security key") },
        text = { Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
            if (selecting) {
                Text(text = "Choose a compatible TOTP/HOTP entry. Hidden and filtered-out entries are included. Other types or unsupported names/parameters are omitted.")
                if (labels.isEmpty()) Text(text = "No compatible entries.")
                labels.forEachIndexed { index, label -> ForestTextAction(text = label, onClick = { onSelect(index) }) }
            } else {
                Text(text = labels.getOrNull(selected).orEmpty())
                Text(text = transportNotice)
                if (confirming && requireTouchLabel != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth().clickable { requireTouch = !requireTouch },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(checked = requireTouch, onCheckedChange = { requireTouch = it })
                        Text(text = requireTouchLabel)
                    }
                }
                if (confirming) OutlinedTextField(value = pin, onValueChange = { if (it.length <= PortableInputBounds.MAX_TEXT_CHARS) pin = it },
                    singleLine = true, label = { Text(text = "OATH password (optional; not FIDO PIN)") }, visualTransformation = PasswordVisualTransformation())
            }
            if (message != null) Text(text = message)
        } }, confirmButton = {
            if (confirming) ForestTextAction(text = confirmLabel, onClick = {
                val value = pin.toCharArray(); pin = ""
                if (onSubmitWithTouch != null) onSubmitWithTouch(value, requireTouch) else onSubmit(value)
            })
        }, dismissButton = { ForestTextAction(text = dismissLabel, onClick = { pin = ""; onDismiss() }) })
}
