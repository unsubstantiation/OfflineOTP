package com.fairuniversal.offlineotp.ui.unlock

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.fairuniversal.offlineotp.ui.theme.ForestPalette
import com.fairuniversal.offlineotp.ui.theme.ForestTheme
import com.fairuniversal.offlineotp.ui.theme.ForestType

/**
 * Fatal startup UI, usable before a vault/controller exists. Hosts supply failure wording and
 * the exit effect only; layout and typography stay common. This screen owns its theme because
 * the normal application root may not have been created when startup fails.
 */
@Composable
fun SharedStartupFailureScreen(
    title: String,
    message: String,
    closeLabel: String,
    onClose: () -> Unit
) {
    ForestTheme {
        SharedPreVaultFrame {
            Text(text = title, style = ForestType.title, color = ForestPalette.textPrimary)
            Text(text = message, style = ForestType.body, color = ForestPalette.textSecondary)
            Button(onClick = onClose, modifier = Modifier.fillMaxWidth()) {
                Text(text = closeLabel)
            }
        }
    }
}
