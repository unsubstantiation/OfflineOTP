package com.fairuniversal.offlineotp.ui.vault

import androidx.compose.runtime.*
import com.fairuniversal.offlineotp.ui.portable.PreferencesImportFlow
import com.fairuniversal.offlineotp.ui.portable.PreferencesImportSummary

@Composable
fun PreferencesImportFlowContent(flow: PreferencesImportFlow, detail: String, strings: PreferencesImportStrings,
    onApplied: (PreferencesImportSummary) -> Unit, onDismiss: () -> Unit) {
    var revision by remember(flow) { mutableStateOf(0) }
    @Suppress("UNUSED_VARIABLE") val observed = revision
    DisposableEffect(flow) { onDispose { flow.close() } }
    // Apply failure permits retry; it does not turn an already validated preview into an unreadable file.
    ImportSurfaceContent(ImportSurface.Preferences(
        busy = flow.busy, count = flow.preview?.applied, skipped = flow.preview?.skipped ?: 0,
        failed = false, applyDetail = detail, strings = strings, platformName = "Android",
        retryError = if (flow.failure != null) strings.failureLine("Android") else null,
        onConfirm = { val applied = flow.confirm(); revision++; if (applied != null) onApplied(applied) },
        onDismiss = { flow.close(); onDismiss() }))
}
