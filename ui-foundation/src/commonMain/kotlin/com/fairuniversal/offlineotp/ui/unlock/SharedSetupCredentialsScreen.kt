package com.fairuniversal.offlineotp.ui.unlock

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.fairuniversal.offlineotp.ui.portable.PortableInputBounds
import com.fairuniversal.offlineotp.ui.theme.ForestPalette
import com.fairuniversal.offlineotp.ui.theme.ForestType
import com.fairuniversal.offlineotp.ui.vault.ForestText
import com.fairuniversal.offlineotp.ui.vault.ForestTextField

/**
 * Controlled, non-saveable credential form. Hosts own validation and clear both field values.
 *
 * Like [SharedSetupCompletionScreen] this paints no surface, so every line carries the wizard's type
 * and a palette colour rather than Material's black default.
 */
@Composable
fun SharedSetupCredentialsScreen(
    title: String, description: String, choices: List<String>, selected: Int, enabledChoices: Set<Int>,
    passwordRequired: Boolean, password: String, confirmation: String, passwordLabel: String, confirmationLabel: String,
    warning: String, onSelect: (Int) -> Unit, onPassword: (String) -> Unit, onConfirmation: (String) -> Unit,
    onNext: () -> Unit,
    /** A hint under the credential section (e.g. the UTF-16 counting rule); blank when none. */
    passwordHint: String = "",
    /** A rooted-device warning shown above the fields; the hosts supply it, blank when clean. */
    rootWarning: String = "",
    /** A heading for the credential section when the page has already introduced itself. */
    sectionTitle: String = "", sectionDescription: String = "",
    credentialOptions: (@Composable () -> Unit)? = null,
    /** Above the title, before the page says anything: the first-run language row. */
    topSlot: (@Composable () -> Unit)? = null
) {
    // No inset and no scroll of its own: [SharedPreVaultFrame] owns both, so the wizard's fields line
    // up with the unlock screen's.
    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(PreVaultMetrics.CONTENT_SPACING_DP.dp)) {
        topSlot?.invoke()
        ForestText(text = title, style = ForestType.title, color = ForestPalette.textPrimary)
        ForestText(text = description, style = ForestType.body, color = ForestPalette.textSecondary)
        // The welcome text and the password section share one page, so the fields keep their own
        // heading: a form that starts directly under a greeting reads as part of the paragraph.
        if (sectionTitle.isNotEmpty()) ForestText(text = sectionTitle, style = ForestType.section, color = ForestPalette.textPrimary)
        if (sectionDescription.isNotEmpty()) ForestText(text = sectionDescription, style = ForestType.body, color = ForestPalette.textSecondary)
        choices.forEachIndexed { index, label ->
            com.fairuniversal.offlineotp.ui.vault.ForestTextAction(
                text = if (index == selected) "Selected: $label" else label, enabled = index in enabledChoices,
                onClick = { onSelect(index) })
        }
        if (rootWarning.isNotEmpty()) ForestText(rootWarning, style = ForestType.body, color = ForestPalette.warning)
        if (passwordRequired) {
            ForestTextField(value = password, onValueChange = { if (it.length <= PortableInputBounds.MAX_TEXT_CHARS) onPassword(it) },
                label = { ForestText(passwordLabel) }, singleLine = true, visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password))
            ForestTextField(value = confirmation, onValueChange = { if (it.length <= PortableInputBounds.MAX_TEXT_CHARS) onConfirmation(it) },
                label = { ForestText(confirmationLabel) }, singleLine = true, visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done), keyboardActions = KeyboardActions(onDone = { onNext() }))
            credentialOptions?.invoke()
            if (passwordHint.isNotEmpty()) ForestText(passwordHint, style = ForestType.body, color = ForestPalette.textSecondary)
        }
        // The wizard's validation warning replaces the native warning row: it carries its own
        // colour so a blocked step is not mistaken for body copy.
        if (warning.isNotEmpty()) ForestText(warning, style = ForestType.body, color = ForestPalette.warning)
    }
}
