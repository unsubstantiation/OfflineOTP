package com.fairuniversal.offlineotp.ui.host

import android.content.Context
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.AbstractComposeView
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.foundation.layout.fillMaxSize
import com.fairuniversal.offlineotp.ui.theme.ForestTheme
import com.fairuniversal.offlineotp.ui.vault.SharedScannerSurface

/** A raw camera preview is the only native View. Controls, failure UI and geometry stay common. */
class ScannerComposeView(
    context: Context,
    private val preview: View,
    private val cancelLabel: String,
    private val failureMessage: String,
    private val onCancel: () -> Unit
) : AbstractComposeView(context) {
    private var failed by mutableStateOf(false)

    fun showFailure() { failed = true }

    @Composable
    override fun Content() {
        ForestTheme {
            SharedScannerSurface(
                preview = { AndroidView(factory = { preview }, modifier = Modifier.fillMaxSize()) },
                failureMessage = if (failed) failureMessage else null,
                cancelLabel = cancelLabel,
                onCancel = onCancel
            )
        }
    }
}
