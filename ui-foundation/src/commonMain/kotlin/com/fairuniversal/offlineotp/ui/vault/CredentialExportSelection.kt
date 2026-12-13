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
    initialSelected: Set<Int> = items.indices.toSet(),
    val busy: Boolean = false,
    val error: String? = null,
    val strings: SharedProgressStrings = SharedProgressStrings()
) {
    val items = items.toList()
    val initialSelected = initialSelected.filter { it in this.items.indices }.toSet()
    private var active = true
    fun confirm(selected: Set<Int>) {
        if (!active || busy || selected.isEmpty() || selected.any { it !in items.indices }) return
        onConfirm(selected.toSet())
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
