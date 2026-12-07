package com.fairuniversal.offlineotp.ui.vault

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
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
    strings: HardwareCopyStrings = HardwareCopyStrings()
) {
    var pin by remember(inputKey) { mutableStateOf("") }
    var requireTouch by remember(inputKey, selected) { mutableStateOf(initialRequireTouch) }
    SharedDialogFrame(
        title = strings.title,
        onDismiss = { pin = ""; onDismiss() },
        confirmLabel = if (confirming) confirmLabel ?: strings.confirm else null,
        onConfirm = if (confirming) {
            {
                val value = pin.toCharArray(); pin = ""
                if (onSubmitWithTouch != null) onSubmitWithTouch(value, requireTouch) else onSubmit(value)
            }
        } else null,
        dismissLabel = dismissLabel ?: strings.dismiss,
        message = message,
        content = {
            if (selecting) {
                Text(text = strings.chooseNote)
                if (labels.isEmpty()) Text(text = strings.empty)
                labels.forEachIndexed { index, label -> ForestTextAction(text = label, onClick = { onSelect(index) }) }
            } else {
                Text(text = labels.getOrNull(selected).orEmpty())
                Text(text = transportNotice ?: strings.transportNotice)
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
                    singleLine = true, label = { Text(text = strings.passwordLabel) }, visualTransformation = PasswordVisualTransformation())
            }
        }
    )
}
