package com.fairuniversal.offlineotp.ui.vault

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.fairuniversal.offlineotp.ui.theme.ForestPalette

/** Full-screen live capture surface. Only [preview] is a platform capability, never app chrome.
 * Failure replaces the preview rather than leaving a potentially sensitive frozen camera frame.
 */
@Composable
fun SharedScannerSurface(
    preview: @Composable () -> Unit,
    failureMessage: String?,
    cancelLabel: String,
    onCancel: () -> Unit
) {
    Box(Modifier.fillMaxSize().background(ForestPalette.background)) {
        if (failureMessage == null) preview()
        Column {
            SharedScannerControls(onCancel = onCancel, strings = CameraCaptureStrings(cancel = cancelLabel))
            if (failureMessage != null) SharedStatusMessage(failureMessage)
        }
    }
}
