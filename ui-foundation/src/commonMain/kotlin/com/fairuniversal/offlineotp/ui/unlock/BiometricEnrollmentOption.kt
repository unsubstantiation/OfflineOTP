package com.fairuniversal.offlineotp.ui.unlock

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.selection.toggleable
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import com.fairuniversal.offlineotp.ui.theme.ForestPalette
import com.fairuniversal.offlineotp.ui.vault.ForestCheckbox
import com.fairuniversal.offlineotp.ui.vault.ForestText

/** An opt-in only. The host enrolls after password verification, never on a checkbox tap. */
@Composable
fun BiometricEnrollmentOption(label: String, checked: Boolean, enabled: Boolean, onChecked: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().toggleable(checked, enabled = enabled, role = Role.Checkbox, onValueChange = onChecked),
        verticalAlignment = Alignment.CenterVertically) {
        ForestCheckbox(checked = checked, onCheckedChange = null, enabled = enabled)
        ForestText(label, color = ForestPalette.textPrimary)
    }
}
