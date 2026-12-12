package com.fairuniversal.offlineotp.ui.vault

import androidx.compose.runtime.Composable

/** Only labels and callback identity enter a chooser, never values being copied. */
class ActionChooserSurface(
    fields: List<String>,
    val onSelect: (Int) -> Unit,
    val onDismiss: () -> Unit,
    val title: String? = null,
    val cancelLabel: String? = null,
    val message: String? = null,
    val strings: EntryCopyStrings = EntryCopyStrings(),
    val busy: Boolean = false,
    enabledIndices: Set<Int>? = null
) {
    val fields: List<String> = fields.toList()
    val enabledIndices: Set<Int>? = enabledIndices?.toSet()
    private var active = true

    fun canSelect(index: Int): Boolean = active && !busy && index in fields.indices &&
        (enabledIndices == null || index in enabledIndices)

    fun select(index: Int) { if (canSelect(index)) onSelect(index) }
    fun dismiss() { active = false; onDismiss() }
}

/** The only leaf assembly point for copy fields, sorting and entry-action menus. */
@Composable
fun ActionChooserSurfaceContent(surface: ActionChooserSurface) {
    EntryCopyDialog(
        fields = surface.fields, onSelect = surface::select, onDismiss = surface::dismiss,
        title = surface.title, cancelLabel = surface.cancelLabel, message = surface.message,
        strings = surface.strings, busy = surface.busy, enabledIndices = surface.enabledIndices
    )
}
