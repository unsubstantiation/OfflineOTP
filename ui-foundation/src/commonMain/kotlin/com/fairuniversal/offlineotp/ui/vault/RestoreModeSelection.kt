package com.fairuniversal.offlineotp.ui.vault

import androidx.compose.runtime.Composable
import com.fairuniversal.offlineotp.ui.vault.ForestText

/**
 * One merge/replace disclosure for password-encrypted and native-picker restore flows.
 *
 * The selection is embedded, not a dialog of its own: `EncryptedRestoreDialog` holds the state (merge
 * by default) and draws this under the entry count, and the first-run restore uses the same frame.
 * A second, standalone `RestoreModeDialog` asked the same question in its own frame and was called by
 * nobody — a host that asked before the picker took over that flow years ago.
 */
@Composable
fun RestoreModeSelection(replace: Boolean, busy: Boolean,
                         strings: BackupDialogStrings = BackupDialogWording.of(),
                         onReplaceChange: (Boolean) -> Unit) {
    ForestText(text = strings.mergeDisclosure)
    ForestTextAction(text = if (!replace) strings.mergeSelected else strings.merge, enabled = !busy,
        onClick = { if (!busy) onReplaceChange(false) })
    ForestTextAction(text = if (replace) strings.replaceSelected else strings.replaceAllCurrent, enabled = !busy,
        onClick = { if (!busy) onReplaceChange(true) })
    if (replace) ForestText(text = strings.replaceWarning)
}
