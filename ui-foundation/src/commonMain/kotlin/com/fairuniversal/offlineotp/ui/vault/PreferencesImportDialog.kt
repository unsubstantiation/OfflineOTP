package com.fairuniversal.offlineotp.ui.vault

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable

/**
 * Portable-preferences import confirmation, shared by every Compose host.
 *
 * The host validates the picked file before showing this dialog and supplies the plan counts;
 * [onConfirm] applies it. [platformName] and [applyDetail] name the importing client, because a
 * preferences file is addressed to one platform and the settings it can carry differ per client.
 * [failureText] overrides the generic failure line when the host can name the problem safely, and
 * [applyDetail] overrides the value's fallback text.
 */
@Composable
fun PreferencesImportDialog(busy: Boolean, count: Int?, skipped: Int, failed: Boolean,
                            onConfirm: () -> Unit, onDismiss: () -> Unit,
                            platformName: String = "desktop",
                            applyDetail: String? = null,
                            failureText: String? = null,
                            strings: PreferencesImportStrings = PreferencesImportStrings()) {
    AlertDialog(onDismissRequest = onDismiss, title = { Text(text = strings.title) },
        text = { ScrollableDialogBody {
            Text(text = strings.onlyLine(platformName))
            if (busy) Text(text = strings.reading)
            if (count != null) {
                Text(text = strings.readyLine(count, skipped))
                Text(text = applyDetail ?: strings.applyDetail)
            }
            if (failed) SharedStatusMessage(failureText ?: strings.failureLine(platformName))
        } },
        confirmButton = { ForestTextAction(text = strings.applyAction, enabled = !busy && count != null && !failed, onClick = onConfirm) },
        dismissButton = { ForestTextAction(text = strings.cancel, onClick = onDismiss) })
}
