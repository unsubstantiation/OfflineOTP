package com.fairuniversal.offlineotp.ui.vault

import androidx.compose.runtime.Composable
import com.fairuniversal.offlineotp.ui.portable.PortableEmailPasswordDraft

/** Thin `:ui` adapter mapping [EmailPasswordInput] onto [SharedEmailPasswordDialog] in `:ui-foundation`. */
@Composable
fun EmailPasswordDialog(
    inputKey: Any,
    initial: EmailPasswordInput,
    failed: Boolean,
    onSubmit: (EmailPasswordInput) -> Unit,
    onDismiss: () -> Unit,
    errorText: String? = null,
    strings: EmailDialogStrings = EmailDialogWording.of()
) {
    EmailEditorSurfaceContent(emailPasswordPresentation(
        inputKey = inputKey,
        initial = initial,
        failed = failed,
        onSubmit = onSubmit,
        onDismiss = onDismiss,
        errorText = errorText,
        strings = strings
    ))
}

/** Pure JVM value/effect projection; common code selects whether this request is needed. */
fun emailPasswordPresentation(
    inputKey: Any,
    initial: EmailPasswordInput,
    failed: Boolean,
    onSubmit: (EmailPasswordInput) -> Unit,
    onDismiss: () -> Unit,
    errorText: String? = null,
    strings: EmailDialogStrings = EmailDialogWording.of()
): EmailEditorSurface.Credentials {
    val input = initial.withoutSecrets()
    return EmailEditorSurface.Credentials(
        inputKey = inputKey,
        initial = PortableEmailPasswordDraft(incoming = input.incoming, outgoing = input.outgoing),
        failed = failed,
        errorText = errorText,
        strings = strings,
        onSubmit = { draft ->
            val submitted = EmailPasswordInput(incoming = draft.incoming, outgoing = draft.outgoing)
            onSubmit(submitted)
        },
        onDismiss = onDismiss
    )
}
