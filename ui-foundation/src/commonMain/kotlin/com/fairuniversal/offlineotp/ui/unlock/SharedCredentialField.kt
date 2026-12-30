package com.fairuniversal.offlineotp.ui.unlock

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.semantics.contentType
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.onAutofillText
import androidx.compose.ui.semantics.onFillData
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.input.PasswordVisualTransformation
import com.fairuniversal.offlineotp.ui.portable.PortableInputBounds
import com.fairuniversal.offlineotp.ui.theme.ForestShape
import com.fairuniversal.offlineotp.ui.theme.ForestType
import com.fairuniversal.offlineotp.ui.vault.ForestText
import com.fairuniversal.offlineotp.ui.vault.ForestTextField

/**
 * Common application credential renderer. The owner keeps transient state and clears it before
 * dispatching an operation, on cancellation and when its session ends. This component retains no
 * credential and performs no authentication. A caller's modifier can carry protection policy;
 * rendering must not be replaced with a native widget to implement that policy.
 *
 * Password keyboard and visual masking are not an autofill/accessibility policy or a guarantee
 * that an input method cannot observe text. Android policy parity still needs device verification.
 */
@Composable
fun SharedCredentialField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    enabled: Boolean,
    onSubmit: () -> Unit,
    modifier: Modifier = Modifier,
    maxChars: Int = PortableInputBounds.MAX_TEXT_CHARS,
    revealed: Boolean = false,
    imeAction: ImeAction = ImeAction.Done,
    onAutofill: ((String) -> Boolean)? = null
) {
    ForestTextField(
        value = value,
        enabled = enabled,
        onValueChange = { if (enabled && it.length <= maxChars) onValueChange(it) },
        modifier = modifier.fillMaxWidth().semantics {
            contentType = ContentType.Password
            // Only the autofill semantics actions carry provenance. Ordinary onValueChange must
            // never invoke this callback. Hosts gate repeats if a platform dispatches both actions.
            if (onAutofill != null) {
                @Suppress("DEPRECATION")
                onAutofillText { text -> enabled && text.length <= maxChars && onAutofill(text.text) }
                onFillData { data ->
                    val text = data.textValue?.toString()
                    enabled && text != null && text.length <= maxChars && onAutofill(text)
                }
            }
        }.onPreviewKeyEvent { event ->
            if (event.key == Key.Enter || event.key == Key.NumPadEnter) {
                if (enabled && event.type == KeyEventType.KeyUp) onSubmit()
                true
            } else false
        },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = imeAction),
        keyboardActions = KeyboardActions(onDone = { if (enabled) onSubmit() }, onNext = { if (enabled) onSubmit() }),
        singleLine = true,
        label = { ForestText(text = label, style = ForestType.label) },
        visualTransformation = if (revealed) VisualTransformation.None else PasswordVisualTransformation(),
        shape = ForestShape.card
    )
}
