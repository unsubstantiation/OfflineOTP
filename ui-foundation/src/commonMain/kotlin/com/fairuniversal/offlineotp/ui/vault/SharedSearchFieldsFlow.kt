package com.fairuniversal.offlineotp.ui.vault

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.fairuniversal.offlineotp.ui.portable.PortableSurfaceState
import com.fairuniversal.offlineotp.ui.portable.SearchFieldsFlow

/** Common checklist assembly: hosts supply semantic rows, never widget or index decisions. */
@Composable
fun PreferenceChecklistSurfaceContent(
    state: PortableSurfaceState,
    inputKey: Any,
    onSelection: (String) -> Unit,
    onDismiss: () -> Unit,
    allowEmpty: Boolean = false
) {
    if (!state.showConfirm) {
        ConfirmationSurfaceContent(ConfirmationSurface.Message(
            title = state.title, message = state.message,
            confirmLabel = state.dismissLabel, dismissLabel = state.dismissLabel,
            onConfirm = onDismiss, onDismiss = onDismiss))
        return
    }
    val choices = state.sections.flatMap { it.rows }.filter { it.key.startsWith("choice:") }
    ConfirmationSurfaceContent(ConfirmationSurface.MultiChoice(
        inputKey = inputKey,
        title = state.title,
        message = state.sections.firstOrNull()?.title.orEmpty(),
        items = choices.map { it.title },
        confirmLabel = state.confirmLabel,
        dismissLabel = state.dismissLabel,
        initialSelected = choices.indices.filter { choices[it].checked }.toSet(),
        fixed = choices.indices.filter { !choices[it].enabled }.associateWith { choices[it].detail },
        allowEmpty = allowEmpty,
        busy = state.busy,
        error = state.message.ifEmpty { null },
        onConfirm = { selected ->
            // Refuse an invalid selection whole, never silently save a different selection.
            if (selected.all { it in choices.indices }) {
                onSelection(selected.sorted().joinToString(",") { choices[it].key.removePrefix("choice:") })
            }
        },
        onDismiss = onDismiss
    ))
}

/** Composition for a capability-backed host; draft, admission and completion live in common code. */
@Composable
fun SearchFieldsFlowContent(flow: SearchFieldsFlow, onSaved: () -> Unit, onDismiss: () -> Unit) {
    var state by remember(flow) { mutableStateOf(flow.state) }
    PreferenceChecklistSurfaceContent(state, flow, onSelection = { selection ->
        flow.change("selectedIndices", selection)
        val saved = flow.confirm()
        state = flow.state
        if (saved) onSaved()
    }, onDismiss = {
        flow.close()
        onDismiss()
    })
}

/** The same renderer serves capability-backed boolean settings; no platform assembles the checklist. */
@Composable
fun BooleanSettingsFlowContent(
    flow: com.fairuniversal.offlineotp.ui.portable.BooleanSettingsFlow,
    onSaved: (com.fairuniversal.offlineotp.ui.portable.BooleanSettingsEffects) -> Unit,
    onDismiss: () -> Unit
) {
    var state by remember(flow) { mutableStateOf(flow.state) }
    PreferenceChecklistSurfaceContent(state, flow, onSelection = { selection ->
        val saved = flow.confirm(selection)
        state = flow.state
        if (saved) onSaved(flow.effectsOnSave)
    }, onDismiss = { flow.close(); onDismiss() }, allowEmpty = true)
}
