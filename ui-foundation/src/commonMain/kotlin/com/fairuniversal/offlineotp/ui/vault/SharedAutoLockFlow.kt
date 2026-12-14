package com.fairuniversal.offlineotp.ui.vault

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.fairuniversal.offlineotp.ui.portable.AutoLockFlow
import com.fairuniversal.offlineotp.ui.portable.PortableSurfaceState

/** One field/label assembly for the portable route and capability-backed native windows. */
@Composable
fun AutoLockSurfaceContent(
    state: PortableSurfaceState,
    inputKey: Any,
    onSave: (Int, Boolean) -> Unit,
    onDismiss: () -> Unit,
    strings: AutoLockStrings,
    relockOnBackgroundLabel: String? = null
) {
    val rows = state.sections.flatMap { it.rows }
    val seconds = rows.firstOrNull { it.key == "seconds" }?.value?.toIntOrNull() ?: 0
    val originalSeconds = remember(inputKey) { seconds }
    val background = rows.firstOrNull { it.key == "relockOnBackground" }
    SettingsSurfaceContent(SettingsSurface.AutoLock(
        inputKey = inputKey, currentSeconds = originalSeconds,
        failed = state.message.isNotEmpty(),
        relockOnBackground = background?.let { it.value == "true" || it.checked },
        onSave = onSave, onDismiss = onDismiss,
        relockOnBackgroundLabel = relockOnBackgroundLabel,
        strings = strings, busy = state.busy, error = state.message.ifEmpty { null }
    ))
}

@Composable
fun AutoLockFlowContent(
    flow: AutoLockFlow,
    onSaved: () -> Unit,
    onDismiss: () -> Unit,
    strings: AutoLockStrings,
    relockOnBackgroundLabel: String? = null
) {
    var state by remember(flow) { mutableStateOf(flow.state) }
    AutoLockSurfaceContent(state, flow, onSave = { seconds, background ->
        val saved = flow.submit(seconds, background)
        state = flow.state
        if (saved) onSaved()
    }, onDismiss = { flow.close(); onDismiss() }, strings = strings,
        relockOnBackgroundLabel = relockOnBackgroundLabel)
}
