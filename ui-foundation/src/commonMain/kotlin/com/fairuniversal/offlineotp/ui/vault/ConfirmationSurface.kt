package com.fairuniversal.offlineotp.ui.vault

import androidx.compose.runtime.Composable

/** Shared confirmation/choice requests. Hosts retain guarded effects and resolve words, never
 * form selection or layout. These ordinary classes are ephemeral, not saved drafts or generated
 * value-bearing diagnostic records. Busy/selection admission is enforced before invoking effects.
 */
sealed interface ConfirmationSurface {
    class Message(
        val title: String,
        val message: String,
        val confirmLabel: String,
        val dismissLabel: String,
        val onConfirm: () -> Unit,
        val onDismiss: () -> Unit,
        val error: String? = null,
        val busy: Boolean = false,
        val strings: SharedProgressStrings = SharedProgressWording.of()
    ) : ConfirmationSurface {
        fun confirm() { if (!busy) onConfirm() }
    }

    class Option(
        val inputKey: Any,
        val title: String,
        val message: String,
        val checkboxLabel: String,
        val confirmLabel: String,
        val dismissLabel: String,
        val onConfirm: (Boolean) -> Unit,
        val onDismiss: () -> Unit,
        val initialChecked: Boolean = false
    ) : ConfirmationSurface

    class Hideable(
        val inputKey: Any,
        val title: String,
        val message: String,
        val dontShowAgainLabel: String,
        val confirmLabel: String,
        val initialHidden: Boolean = false,
        val onHiddenChanged: (Boolean) -> Unit,
        val onDismiss: () -> Unit
    ) : ConfirmationSurface

    class MultiChoice(
        val inputKey: Any,
        val title: String,
        val message: String,
        val items: List<String>,
        val confirmLabel: String,
        val dismissLabel: String,
        val onConfirm: (Set<Int>) -> Unit,
        val onDismiss: () -> Unit,
        val initialSelected: Set<Int> = emptySet(),
        val allowEmpty: Boolean = false,
        val busy: Boolean = false,
        val error: String? = null,
        val strings: SharedProgressStrings = SharedProgressWording.of(),
        /** Rows that cannot be changed, with the reason shown under each. */
        val fixed: Map<Int, String> = emptyMap()
    ) : ConfirmationSurface {
        fun confirm(selection: Set<Int>) {
            if (busy || (!allowEmpty && selection.isEmpty()) || selection.any { it !in items.indices }) return
            onConfirm(selection.toSet())
        }
    }

    class SingleChoice(
        val inputKey: Any,
        val title: String,
        val items: List<String>,
        val initialSelected: Int,
        val confirmLabel: String,
        val dismissLabel: String,
        val onConfirm: (Int) -> Unit,
        val onDismiss: () -> Unit,
        val message: String = "",
        val enabledIndices: Set<Int>? = null,
        val busy: Boolean = false,
        val error: String? = null
    ) : ConfirmationSurface {
        fun confirm(index: Int) {
            if (busy || index !in items.indices || (enabledIndices != null && index !in enabledIndices)) return
            onConfirm(index)
        }
    }
}

/** Sole assembly point for message, option, acknowledgement and choice forms. */
@Composable
fun ConfirmationSurfaceContent(surface: ConfirmationSurface) {
    when (surface) {
        is ConfirmationSurface.Message -> EntryConfirmationDialog(
            title = surface.title,
            message = surface.message,
            confirmLabel = surface.confirmLabel,
            dismissLabel = surface.dismissLabel,
            onConfirm = surface::confirm,
            onDismiss = surface.onDismiss,
            error = surface.error,
            busy = surface.busy,
            strings = surface.strings
        )
        is ConfirmationSurface.Option -> CheckboxConfirmationDialog(
            inputKey = surface.inputKey,
            title = surface.title,
            message = surface.message,
            checkboxLabel = surface.checkboxLabel,
            confirmLabel = surface.confirmLabel,
            dismissLabel = surface.dismissLabel,
            onConfirm = surface.onConfirm,
            onDismiss = surface.onDismiss,
            initialChecked = surface.initialChecked
        )
        is ConfirmationSurface.Hideable -> HideableDialog(
            inputKey = surface.inputKey,
            title = surface.title,
            message = surface.message,
            dontShowAgainLabel = surface.dontShowAgainLabel,
            confirmLabel = surface.confirmLabel,
            initialHidden = surface.initialHidden,
            onHiddenChanged = surface.onHiddenChanged,
            onDismiss = surface.onDismiss
        )
        is ConfirmationSurface.MultiChoice -> MultiChoiceSelectionDialog(
            inputKey = surface.inputKey,
            title = surface.title,
            message = surface.message,
            items = surface.items,
            confirmLabel = surface.confirmLabel,
            dismissLabel = surface.dismissLabel,
            onConfirm = surface::confirm,
            onDismiss = surface.onDismiss,
            initialSelected = surface.initialSelected,
            allowEmpty = surface.allowEmpty,
            busy = surface.busy,
            error = surface.error,
            strings = surface.strings,
            fixed = surface.fixed
        )
        is ConfirmationSurface.SingleChoice -> SingleChoiceSelectionDialog(
            inputKey = surface.inputKey,
            title = surface.title,
            items = surface.items,
            initialSelected = surface.initialSelected,
            confirmLabel = surface.confirmLabel,
            dismissLabel = surface.dismissLabel,
            onConfirm = surface::confirm,
            onDismiss = surface.onDismiss,
            message = surface.message,
            enabledIndices = surface.enabledIndices,
            busy = surface.busy,
            error = surface.error
        )
    }
}
