package com.fairuniversal.offlineotp.ui.vault

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.fairuniversal.offlineotp.ui.portable.CardDisplayFlow

/** Common attachment of a card-display operation to its shared form. */
@Composable
fun CardDisplayFlowContent(
    flow: CardDisplayFlow,
    onSaved: () -> Unit,
    onDismiss: () -> Unit,
    strings: SharedCardLayoutStrings = SharedCardLayoutWording.of()
) {
    var revision by remember(flow) { mutableStateOf(0) }
    @Suppress("UNUSED_VARIABLE") val observed = revision
    SettingsSurfaceContent(SettingsSurface.CardDisplay(
        inputKey = flow, current = flow.selection, allowDefaultGrouping = flow.allowDefaultGrouping,
        minimizeOnCopySupported = flow.minimizeOnCopySupported,
        busy = flow.submitting, failed = flow.failed, error = flow.error.ifEmpty { null },
        onSave = { selection ->
            val saved = flow.submit(selection)
            revision++
            if (saved) onSaved()
        }, onDismiss = { flow.close(); onDismiss() }, strings = strings
    ))
}
