package com.fairuniversal.offlineotp.ui.unlock

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.input.ImeAction
import com.fairuniversal.offlineotp.ui.portable.PortableInputBounds
import com.fairuniversal.offlineotp.ui.vault.ForestTextAction

/** Transient state only: never saved or serialized. Strings cannot be reliably zeroized. */
class CredentialPairState(private val canConfirm: (String, String) -> Boolean) {
    var password by mutableStateOf("")
        private set
    var confirmation by mutableStateOf("")
        private set
    var revealed by mutableStateOf(false)
        private set
    var closed by mutableStateOf(false)
        private set
    val valid: Boolean get() = !closed && password == confirmation && canConfirm(password, confirmation)

    fun changePassword(value: String) {
        if (!closed && value.length <= PortableInputBounds.MAX_TEXT_CHARS) password = value
    }
    fun changeConfirmation(value: String) {
        if (!closed && value.length <= PortableInputBounds.MAX_TEXT_CHARS) confirmation = value
    }
    fun toggleVisibility() { if (!closed) revealed = !revealed }
    fun close() { closed = true; password = ""; confirmation = ""; revealed = false }
    /** Revalidate at handoff, consume once, clear before invoking any host effect. */
    fun take(): String? {
        if (!valid) return null
        val value = password
        close()
        return value
    }
}

/** Both fields and visibility presentation have one owner; platform protection surrounds this UI. */
@Composable
fun SharedCredentialPair(
    state: CredentialPairState,
    passwordLabel: String,
    confirmationLabel: String,
    showLabel: String,
    hideLabel: String,
    onConfirm: () -> Unit
) {
    DisposableEffect(state) { onDispose { state.close() } }
    val confirmationFocus = remember { FocusRequester() }
    Column(verticalArrangement = Arrangement.spacedBy(PreVaultMetrics.CONTENT_SPACING_DP.dp)) {
    SharedCredentialField(
        value = state.password, onValueChange = state::changePassword, label = passwordLabel,
        enabled = !state.closed, onSubmit = { confirmationFocus.requestFocus() },
        revealed = state.revealed, imeAction = ImeAction.Next
    )
    SharedCredentialField(
        value = state.confirmation, onValueChange = state::changeConfirmation, label = confirmationLabel,
        enabled = !state.closed, onSubmit = { if (state.valid) onConfirm() },
        modifier = Modifier.focusRequester(confirmationFocus), revealed = state.revealed
    )
    ForestTextAction(text = if (state.revealed) hideLabel else showLabel,
        enabled = !state.closed, onClick = state::toggleVisibility)
    }
}
