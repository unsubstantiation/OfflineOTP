package com.fairuniversal.offlineotp.ui.unlock

import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.text.input.ImeAction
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
import androidx.compose.ui.unit.dp
import com.fairuniversal.offlineotp.ui.portable.PortableInputBounds
import com.fairuniversal.offlineotp.ui.theme.ForestPalette
import com.fairuniversal.offlineotp.ui.theme.ForestType

/**
 * Password unlock, shared by every Compose host.
 *
 * The typed password lives in a `remember { mutableStateOf(...) }` and deliberately **not** in
 * `rememberSaveable`: process death must return to a closed vault, never to a filled field. The
 * composable clears the field before handing off an attempt. Failure requires re-entry, rather
 * than retaining the password in UI state during background work. Immutable strings cannot be reliably zeroized.
 *
 * [onSubmit] hands the password to a host adapter. Authentication, rate limiting, key derivation
 * and session authority remain outside this module; [error] is supplied by that adapter.
 *
 * A host whose OS needs to own the input widget — Android's field carries autofill hints, the
 * accessibility flags and the platform password transformation — passes [credentialInput] instead
 * of letting this screen draw a field. The slot is a *capability* adapter: the host's widget keeps
 * its value, this screen never reads it, and the unlock button calls [onSubmit] with an empty
 * string because the password never left the host. [title] and [message] are the same seam for the
 * one line of context a host knows, such as which authentication this is; the layout, the order of
 * the actions and every other word stay here. Android used to render a second, bare unlock screen
 * (`SharedAuthenticationScreen`) and this replaced it.
 */
@Composable
fun SharedUnlockScreen(
    strings: UnlockStrings,
    onSubmit: (String) -> Unit,
    modifier: Modifier = Modifier,
    error: String? = null,
    busy: Boolean = false,
    hint: String? = null,
    onHardwareUnlock: (() -> Unit)? = null,
    quickUnlockLabel: String? = null,
    creating: Boolean = false,
    onCreate: (String, String) -> Unit = { _, _ -> },
    onRestore: (() -> Unit)? = null,
    onSecurityKeyUnlock: (() -> Unit)? = null,
    title: String = strings.appTitle,
    message: String? = null,
    credentialInput: (@Composable () -> Unit)? = null,
    hostCanSubmit: Boolean = true,
    onBiometric: (() -> Unit)? = null,
    biometricLabel: String? = null
) {
    var password by remember(creating) { mutableStateOf("") }
    var confirmation by remember(creating) { mutableStateOf("") }
    val hostField = credentialInput
    val canSubmit = if (hostField != null) {
        !busy && hostCanSubmit
    } else {
        !busy && password.isNotEmpty() && (!creating || confirmation == password)
    }
    val submitPassword = {
        if (canSubmit) {
            if (hostField != null) {
                // The host owns the field; the empty argument says so rather than looking like input.
                onSubmit("")
            } else {
                val submitted = password
                val confirmed = confirmation
                password = ""
                confirmation = ""
                if (creating) onCreate(submitted, confirmed) else onSubmit(submitted)
            }
        }
    }
    val buttonColors = ButtonDefaults.buttonColors(
        containerColor = ForestPalette.surfaceVariant,
        contentColor = ForestPalette.textPrimary,
        disabledContainerColor = ForestPalette.surfaceVariant,
        disabledContentColor = ForestPalette.textPrimary
    )
    Box(modifier = modifier.fillMaxSize().background(ForestPalette.backgroundDeep)) {
        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .widthIn(max = 380.dp)
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(text = title, style = ForestType.title, color = ForestPalette.textPrimary)
            if (message != null) {
                Text(text = message, style = ForestType.body, color = ForestPalette.textSecondary)
            }
            if (hostField != null) hostField() else OutlinedTextField(
                value = password,
                enabled = !busy,
                onValueChange = { if (it.length <= PortableInputBounds.MAX_TEXT_CHARS) password = it },
                modifier = Modifier.fillMaxWidth().onPreviewKeyEvent { event ->
                    if (event.key == Key.Enter || event.key == Key.NumPadEnter) {
                        if (event.type == KeyEventType.KeyUp) submitPassword()
                        true
                    } else false
                },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { submitPassword() }),
                singleLine = true,
                label = { Text(text = strings.passwordLabel, style = ForestType.label) },
                visualTransformation = PasswordVisualTransformation(),
                shape = RoundedCornerShape(12.dp)
            )
            if (creating && hostField == null) {
                Text(text = strings.createNote,
                    style = ForestType.body, color = ForestPalette.textSecondary)
                OutlinedTextField(
                    value = confirmation,
                    onValueChange = { if (it.length <= PortableInputBounds.MAX_TEXT_CHARS) confirmation = it },
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth().onPreviewKeyEvent { event ->
                        if (event.key == Key.Enter || event.key == Key.NumPadEnter) {
                            if (event.type == KeyEventType.KeyUp) submitPassword()
                            true
                        } else false
                    },
                    singleLine = true,
                    label = { Text(text = strings.confirmPassword) },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { submitPassword() }))
            }
            if (error != null) {
                com.fairuniversal.offlineotp.ui.vault.SharedStatusMessage(error)
            }
            if (hint != null) {
                Text(text = hint, style = ForestType.label, color = ForestPalette.textHint)
            }
            Button(
                modifier = Modifier.fillMaxWidth(),
                colors = buttonColors,
                enabled = canSubmit,
                onClick = submitPassword
            ) {
                Text(text = if (busy) strings.unlocking else if (creating) strings.createAction else strings.unlockAction)
            }
            if (onRestore != null) Button(
                modifier = Modifier.fillMaxWidth(),
                colors = buttonColors,
                enabled = !busy,
                onClick = { password = ""; confirmation = ""; onRestore() }
            ) { Text(text = strings.restoreAction) }
            if (!creating && onSecurityKeyUnlock != null) Button(
                modifier = Modifier.fillMaxWidth(), colors = buttonColors, enabled = !busy,
                onClick = { password = ""; confirmation = ""; onSecurityKeyUnlock() }
            ) { Text(text = strings.securityKeyUnlockAction) }
            if (!creating && onBiometric != null && biometricLabel != null) Button(
                modifier = Modifier.fillMaxWidth(), colors = buttonColors, enabled = !busy,
                onClick = { password = ""; confirmation = ""; onBiometric() }
            ) { Text(text = biometricLabel) }
            if (!creating && onHardwareUnlock != null) Button(
                modifier = Modifier.fillMaxWidth(),
                colors = buttonColors,
                enabled = !busy,
                onClick = { password = ""; confirmation = ""; onHardwareUnlock() }
            ) {
                Text(text = quickUnlockLabel ?: strings.quickUnlock)
            }
        }
    }
}
