package com.fairuniversal.offlineotp.ui.unlock

import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import com.fairuniversal.offlineotp.ui.theme.ForestPalette
import com.fairuniversal.offlineotp.ui.theme.ForestType
import com.fairuniversal.offlineotp.ui.vault.ForestText

/** Common wizard chrome. Hosts enforce credential readiness and own platform result delivery. */
@Composable
fun SharedSetupShell(step: Int, count: Int, backLabel: String, nextLabel: String,
                     busy: Boolean, completed: Boolean, onBack: () -> Unit, onNext: () -> Unit,
                     strings: SharedSetupStrings = SharedSetupWording.of(),
                     content: @Composable () -> Unit) {
    SharedPreVaultFrame {
        ForestText(strings.stepCounter(step + 1, count),
            style = ForestType.label, color = ForestPalette.textSecondary)
        content()
        Row {
            com.fairuniversal.offlineotp.ui.vault.ForestTextAction(backLabel, onClick = onBack,
                enabled = step > 0 && !busy && !completed, style = ForestType.navAction)
            com.fairuniversal.offlineotp.ui.vault.ForestTextAction(nextLabel, onClick = onNext,
                enabled = !busy && (step < count - 1 || completed), style = ForestType.navAction)
        }
    }
}
