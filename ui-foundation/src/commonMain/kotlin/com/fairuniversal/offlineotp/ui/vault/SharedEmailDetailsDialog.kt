package com.fairuniversal.offlineotp.ui.vault

import androidx.compose.runtime.Composable
import com.fairuniversal.offlineotp.ui.portable.PortableDetailRow
import com.fairuniversal.offlineotp.ui.vault.ForestText

/**
 * Shared read-only FairEmail connection details dialog across Android, Desktop and iOS.
 *
 * Host supplies current [rows] only; no remembered, saveable or selectable credential copies.
 */
@Composable
fun SharedEmailDetailsDialog(
    rows: List<PortableDetailRow>?,
    secretsVisible: Boolean,
    onToggleSecrets: (() -> Unit)?,
    onDismiss: () -> Unit,
    onEditPasswords: (() -> Unit)? = null,
    onEditSettings: (() -> Unit)? = null,
    strings: SharedEmailDetailsStrings = SharedEmailDetailsWording.of()
) {
    SharedDialogFrame(
        title = strings.title,
        onDismiss = onDismiss,
        confirmLabel = strings.close,
        onConfirm = onDismiss,
        content = {
            ForestText(text = strings.warning)
            if (rows == null) {
                ForestText(text = strings.unavailable)
            } else {
                for (row in rows) {
                    ForestText(text = row.label)
                    ForestText(text = row.value)
                }
                if (onEditSettings != null) {
                    ForestTextAction(text = strings.editSettings, onClick = onEditSettings)
                }
                if (onEditPasswords != null) {
                    ForestTextAction(text = strings.changePasswords, onClick = onEditPasswords)
                }
                if (onToggleSecrets != null) {
                    ForestTextAction(
                        text = if (secretsVisible) strings.hideSecrets else strings.showSecrets,
                        onClick = onToggleSecrets
                    )
                }
            }
        }
    )
}
