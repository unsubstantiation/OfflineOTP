package com.fairuniversal.offlineotp.ui.unlock

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.unit.dp
import com.fairuniversal.offlineotp.ui.portable.PortableInputBounds
import com.fairuniversal.offlineotp.ui.vault.ForestTextAction

/** Transient single credential: never save or serialize. Strings cannot be reliably zeroized. */
class CredentialInputState {
    var value by mutableStateOf("")
        private set
    var revealed by mutableStateOf(false)
        private set
    var closed by mutableStateOf(false)
        private set
    fun change(value: String) {
        if (!closed && value.length <= PortableInputBounds.MAX_TEXT_CHARS) this.value = value
    }
    fun toggleVisibility() { if (!closed) revealed = !revealed }
    fun clear() { value = ""; revealed = false }
    fun close() { clear(); closed = true }
    fun take(): String? {
        if (closed) return null
        val submitted = value
        clear()
        return submitted
    }
}

/** Common field, visibility and focus behavior; platform policy cannot supply another renderer. */
@Composable
fun SharedCredentialInput(
    state: CredentialInputState, label: String, showLabel: String, hideLabel: String,
    enabled: Boolean, focusRequest: Long, onSubmit: () -> Unit, onAutofill: (String) -> Boolean
) {
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    DisposableEffect(state) { onDispose { state.close() } }
    LaunchedEffect(focusRequest, enabled) {
        if (enabled && !state.closed) { focus.requestFocus(); keyboard?.show() }
    }
    Column(verticalArrangement = Arrangement.spacedBy(PreVaultMetrics.CONTENT_SPACING_DP.dp)) {
        SharedCredentialField(value = state.value, onValueChange = state::change, label = label,
            enabled = enabled && !state.closed, onSubmit = onSubmit,
            modifier = Modifier.focusRequester(focus), revealed = state.revealed, onAutofill = onAutofill)
        ForestTextAction(text = if (state.revealed) hideLabel else showLabel,
            enabled = enabled && !state.closed, onClick = state::toggleVisibility)
    }
}
