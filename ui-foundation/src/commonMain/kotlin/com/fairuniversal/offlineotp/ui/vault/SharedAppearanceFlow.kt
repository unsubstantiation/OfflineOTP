package com.fairuniversal.offlineotp.ui.vault

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.fairuniversal.offlineotp.ui.portable.AppearanceFlow

/** Native windows attach a common operation, not a separate appearance save workflow. */
@Composable
fun AppearanceFlowContent(flow: AppearanceFlow, onSaved: () -> Unit, onDismiss: () -> Unit,
                          strings: AppearanceStrings = AppearanceWording.of()) {
    var revision by remember(flow) { mutableStateOf(0) }
    @Suppress("UNUSED_VARIABLE") val observed = revision
    SettingsSurfaceContent(SettingsSurface.Appearance(
        inputKey = flow, current = flow.theme, blackInAuto = flow.blackInAuto,
        busy = flow.submitting, error = flow.error.ifEmpty { null }, strings = strings,
        onSave = { theme, blackAuto ->
            val saved = flow.submit(theme, blackAuto)
            revision++
            if (saved) onSaved()
        }, onDismiss = { flow.close(); onDismiss() }))
}
