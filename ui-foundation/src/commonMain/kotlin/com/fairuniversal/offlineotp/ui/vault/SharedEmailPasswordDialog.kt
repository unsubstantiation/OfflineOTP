package com.fairuniversal.offlineotp.ui.vault

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import com.fairuniversal.offlineotp.ui.portable.PortableEmailPasswordDraft
import com.fairuniversal.offlineotp.ui.portable.PortableInputBounds
import com.fairuniversal.offlineotp.ui.vault.ForestText
import com.fairuniversal.offlineotp.ui.vault.ForestTextField

/**
 * Shared masked credential-only email password/token editor across Android, Desktop and iOS.
 *
 * Existing passwords are never preloaded; leaving a field blank preserves the stored credential.
 */
@Composable
fun SharedEmailPasswordDialog(
    inputKey: Any,
    initial: PortableEmailPasswordDraft,
    failed: Boolean,
    errorText: String? = null,
    busy: Boolean = false,
    strings: EmailDialogStrings = EmailDialogWording.of(),
    visualTransformation: VisualTransformation = PasswordVisualTransformation(),
    onSubmit: (PortableEmailPasswordDraft) -> Unit,
    onDismiss: () -> Unit
) {
    var input by remember(inputKey) { mutableStateOf(initial.withoutSecrets()) }
    fun dismiss() {
        input = input.withoutSecrets()
        onDismiss()
    }
    SharedDialogFrame(
        title = strings.passwordTitle,
        onDismiss = { dismiss() },
        confirmLabel = if (busy) strings.saving else strings.save,
        onConfirm = {
            secretFormSubmit(input, PortableEmailPasswordDraft::withoutSecrets, { input = it }, onSubmit)
        },
        confirmEnabled = !busy,
        dismissLabel = strings.cancel,
        message = errorText ?: if (failed) strings.passwordFailure else null,
        content = {
            ForestText(strings.warning)
            ForestText(strings.passwordHint)
            SharedCredentialField(strings.incomingCredential, input.incoming, visualTransformation, !busy) {
                input = input.copy(incoming = it)
            }
            input.outgoing.forEachIndexed { index, value ->
                val label = strings.outgoingCredential(index + 1)
                SharedCredentialField(label, value, visualTransformation, !busy) { next ->
                    input = input.copy(
                        outgoing = input.outgoing.mapIndexed { i, old -> if (i == index) next else old }
                    )
                }
            }
        }
    )
}

@Composable
private fun SharedCredentialField(
    label: String,
    value: String,
    visualTransformation: VisualTransformation,
    enabled: Boolean,
    change: (String) -> Unit
) {
    ForestTextField(
        value = value,
        onValueChange = { if (it.length <= PortableInputBounds.MAX_EMAIL_CREDENTIAL_CHARS) change(it) },
        enabled = enabled,
        singleLine = true,
        label = { ForestText(label) },
        visualTransformation = visualTransformation
    )
}
