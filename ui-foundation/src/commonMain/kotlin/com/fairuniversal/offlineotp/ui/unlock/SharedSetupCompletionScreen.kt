package com.fairuniversal.offlineotp.ui.unlock

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.fairuniversal.offlineotp.ui.theme.ForestPalette
import com.fairuniversal.offlineotp.ui.theme.ForestType
import com.fairuniversal.offlineotp.ui.vault.ForestLinearProgressIndicator
import com.fairuniversal.offlineotp.ui.vault.ForestText

/** Explicit create/restore choice and result state; provisioning remains a host transaction. */
@Composable
fun SharedSetupCompletionScreen(title: String, message: String, createLabel: String, restoreLabel: String,
                                busy: Boolean, completed: Boolean, onCreate: () -> Unit, onRestore: () -> Unit) {
    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(PreVaultMetrics.CONTENT_SPACING_DP.dp)) {
        ForestText(text = title, style = ForestType.title, color = ForestPalette.textPrimary)
        ForestText(text = message, style = ForestType.body, color = ForestPalette.textSecondary)
        if (busy) ForestLinearProgressIndicator()
        if (!completed) {
            com.fairuniversal.offlineotp.ui.vault.ForestTextAction(text = createLabel, enabled = !busy, onClick = onCreate)
            com.fairuniversal.offlineotp.ui.vault.ForestTextAction(text = restoreLabel, enabled = !busy, onClick = onRestore)
        }
    }
}
