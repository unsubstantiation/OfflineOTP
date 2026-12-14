package com.fairuniversal.offlineotp.ui.vault

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import com.fairuniversal.offlineotp.ui.portable.AuthenticationPasswordEntry
import com.fairuniversal.offlineotp.ui.portable.AuthenticationPasswordEntryText
import com.fairuniversal.offlineotp.ui.portable.AuthenticationPasswordPolicy
import com.fairuniversal.offlineotp.ui.unlock.CredentialPairState
import com.fairuniversal.offlineotp.ui.unlock.SharedCredentialPair

/** Ephemeral field owner; no saved state, generated diagnostics or retained submitted credential. */
class AuthenticationPasswordForm(val entry: AuthenticationPasswordEntry) {
    val input = CredentialPairState(AuthenticationPasswordPolicy::valid)
    fun take(): String? {
        if (input.closed || !entry.admit(input.password, input.confirmation)) return null
        return input.take()
    }
    fun close() { entry.close(); input.close() }
}

@Composable
fun AuthenticationPasswordFields(form: AuthenticationPasswordForm, onPassword: (String) -> Unit) {
    val entry = form.entry
    SharedCredentialPair(form.input, entry.text(AuthenticationPasswordEntryText.PASSWORD),
        entry.text(AuthenticationPasswordEntryText.CONFIRMATION), entry.text(AuthenticationPasswordEntryText.SHOW),
        entry.text(AuthenticationPasswordEntryText.HIDE), { form.take()?.let(onPassword) })
}

@Composable
fun AuthenticationPasswordEntryContent(form: AuthenticationPasswordForm, onPassword: (String) -> Unit,
    onDismiss: () -> Unit,
    protectedFields: @Composable () -> Unit = { AuthenticationPasswordFields(form, onPassword) }) {
    DisposableEffect(form) { onDispose { form.close() } }
    val entry = form.entry
    ConfirmedSecretPreferenceDialog(entry.text(AuthenticationPasswordEntryText.TITLE),
        entry.text(AuthenticationPasswordEntryText.DESCRIPTION), entry.text(AuthenticationPasswordEntryText.CONFIRM),
        entry.text(AuthenticationPasswordEntryText.CANCEL), form.input.valid,
        { form.take()?.let(onPassword) }, { form.close(); onDismiss() }, protectedFields)
}
