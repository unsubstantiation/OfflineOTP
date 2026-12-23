package com.fairuniversal.offlineotp.ui.vault

import androidx.compose.runtime.Composable

/** Ephemeral account/credential checklist; contains labels, never entries, files or secret bytes.
 * Index meaning remains bound to the native request captured by the guarded effect.
 */
class CredentialExportSelection(
    val inputKey: Any,
    val title: String,
    val message: String,
    items: List<String>,
    val confirmLabel: String,
    val dismissLabel: String,
    private val onConfirm: (Set<Int>) -> Unit,
    private val onDismiss: () -> Unit,
    initialSelected: Set<Int> = com.fairuniversal.offlineotp.ui.portable.CredentialExportChecklist.initialSelection(items.size),
    val busy: Boolean = false,
    val error: String? = null,
    val strings: SharedProgressStrings = SharedProgressWording.of()
) {
    companion object {
        fun emailExport(operation: String, inputKey: Any, items: List<String>, chooseFile: Boolean,
                        onConfirm: (Set<Int>) -> Unit, onDismiss: () -> Unit,
                        words: com.fairuniversal.offlineotp.ui.portable.VaultOperationStrings = com.fairuniversal.offlineotp.ui.portable.VaultSentences.operations): CredentialExportSelection {
            val state = com.fairuniversal.offlineotp.ui.portable.CredentialExportChecklist.describe(operation, chooseFile, words)
            return CredentialExportSelection(inputKey, state.title, state.message, items, state.confirmLabel,
                state.dismissLabel, onConfirm, onDismiss)
        }
    }
    val items = items.toList()
    val initialSelected = initialSelected.filter { it in this.items.indices }.toSet()
    private var active = true
    private var confirming = false
    fun confirm(selected: Set<Int>) {
        if (!active || busy || confirming || selected.isEmpty() || selected.any { it !in items.indices }) return
        confirming = true
        try { onConfirm(selected.toSet()) } finally { confirming = false }
    }
    fun dismiss() { if (active) { active = false; onDismiss() } }
    override fun toString(): String = "CredentialExportSelection(redacted)"
}

/** Sole credential export checklist assembly; native callers provide wording and guarded effects. */
@Composable
fun CredentialExportSelectionContent(selection: CredentialExportSelection) {
    ConfirmationSurfaceContent(ConfirmationSurface.MultiChoice(
        inputKey = selection.inputKey, title = selection.title, message = selection.message,
        items = selection.items, confirmLabel = selection.confirmLabel, dismissLabel = selection.dismissLabel,
        initialSelected = selection.initialSelected, busy = selection.busy, error = selection.error,
        strings = selection.strings, onConfirm = selection::confirm, onDismiss = selection::dismiss
    ))
}
