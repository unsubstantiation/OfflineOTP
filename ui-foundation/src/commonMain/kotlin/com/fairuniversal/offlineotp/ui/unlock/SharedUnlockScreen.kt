package com.fairuniversal.offlineotp.ui.unlock

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
 * Android uses [credentialInput] to host the common credential renderer inside an OS-policy
 * container. The slot does not authorize a platform-specific field implementation. Its owner
 * clears state and handles submission; the screen's button passes an empty argument through
 * [onSubmit] because the slot owner supplies the actual credential to authentication.
 * [title] and [message] are the heading and the line under it, defaulted from [strings] so every host that
 * does not translate them itself shows the same words the phone shows; a host that does translate them passes
 * its own.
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
    onSecurityKeyUnlock: (() -> Unit)? = null,
    title: String = strings.title,
    message: String? = strings.message,
    credentialInput: (@Composable () -> Unit)? = null,
    hostCanSubmit: Boolean = true,
    onBiometric: (() -> Unit)? = null,
    biometricLabel: String? = null,
    credentialOptions: (@Composable () -> Unit)? = null
) {
    var password by remember { mutableStateOf("") }
    val hostField = credentialInput
    val canSubmit = if (hostField != null) {
        !busy && hostCanSubmit
    } else {
        !busy && password.isNotEmpty()
    }
    val submitPassword = {
        if (canSubmit) {
            if (hostField != null) {
                // The host owns the field; the empty argument says so rather than looking like input.
                onSubmit("")
            } else {
                val submitted = password
                password = ""
                onSubmit(submitted)
            }
        }
    }
    val buttonColors = ButtonDefaults.buttonColors(
        containerColor = ForestPalette.surfaceVariant,
        contentColor = ForestPalette.textPrimary,
        disabledContainerColor = ForestPalette.surfaceVariant,
        disabledContentColor = ForestPalette.textPrimary
    )
    SharedPreVaultFrame(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
            Text(text = title, style = ForestType.title, color = ForestPalette.textPrimary)
            if (message != null) {
                Text(text = message, style = ForestType.body, color = ForestPalette.textSecondary)
            }
            if (hostField != null) hostField() else SharedCredentialField(
                value = password,
                enabled = !busy,
                onValueChange = { password = it },
                label = strings.passwordLabel,
                onSubmit = submitPassword
            )
            credentialOptions?.invoke()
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
                Text(text = if (busy) strings.unlocking else strings.unlockAction)
            }
            if (onSecurityKeyUnlock != null) Button(
                modifier = Modifier.fillMaxWidth(), colors = buttonColors, enabled = !busy,
                onClick = { password = ""; onSecurityKeyUnlock() }
            ) { Text(text = strings.securityKeyUnlockAction) }
            if (onBiometric != null && biometricLabel != null) Button(
                modifier = Modifier.fillMaxWidth(), colors = buttonColors, enabled = !busy,
                onClick = { password = ""; onBiometric() }
            ) { Text(text = biometricLabel) }
            if (onHardwareUnlock != null) Button(
                modifier = Modifier.fillMaxWidth(),
                colors = buttonColors,
                enabled = !busy,
                onClick = { password = ""; onHardwareUnlock() }
            ) {
                Text(text = quickUnlockLabel ?: strings.quickUnlock)
            }
    }
}
