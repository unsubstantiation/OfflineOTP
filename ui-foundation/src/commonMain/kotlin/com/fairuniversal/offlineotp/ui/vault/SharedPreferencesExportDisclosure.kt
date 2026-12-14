package com.fairuniversal.offlineotp.ui.vault

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import com.fairuniversal.offlineotp.ui.portable.PreferencesExportDisclosure

@Composable
fun PreferencesExportDisclosureContent(disclosure: PreferencesExportDisclosure,
    onConfirm: (Boolean) -> Unit, onDismiss: () -> Unit,
    strings: PreferencesExportStrings, progress: SharedProgressStrings) {
    DisposableEffect(disclosure) { onDispose { disclosure.close() } }
    PreferencesExportDialog(inputKey = disclosure, detail = disclosure.detail,
        allowBackupPassword = disclosure.allowBackupPassword, strings = strings, progress = progress,
        onConfirm = { include -> disclosure.confirm(include)?.let(onConfirm) },
        onDismiss = { disclosure.close(); onDismiss() })
}
