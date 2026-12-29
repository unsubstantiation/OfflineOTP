package com.fairuniversal.offlineotp.ui.vault

import androidx.compose.foundation.background
import com.fairuniversal.offlineotp.ui.theme.ForestPalette
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/** Application chrome around a native preview. Hosts map the common extent into their native
 * container; they do not choose control placement, text, typography or spacing.
 */
object ScannerOverlayMetrics {
    const val HEIGHT_DP = 72
    const val TOP_DP = 6
    const val TRAILING_DP = 16
    const val INSET_DP = 8
    const val INSET_VERTICAL_DP = 4
}

@Composable
fun SharedScannerControls(onCancel: () -> Unit, strings: CameraCaptureStrings = CameraCaptureStrings()) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = ScannerOverlayMetrics.TOP_DP.dp,
            end = ScannerOverlayMetrics.TRAILING_DP.dp),
        horizontalArrangement = Arrangement.End
    ) {
        Row(Modifier.background(ForestPalette.surface).padding(horizontal = ScannerOverlayMetrics.INSET_DP.dp,
                vertical = ScannerOverlayMetrics.INSET_VERTICAL_DP.dp)) {
            ForestTextAction(strings.cancel, onClick = onCancel)
        }
    }
}
