package com.fairuniversal.offlineotp.ui.vault

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue

/**
 * The one appearance switch, for every build that draws one.
 *
 * [current] is the portable stored value — the `ui_theme` key (`system`, `light`, `dark`, `black`)
 * — and [blackInAuto] the sibling flag (black only when the system is dark), which together express
 * the whole policy the Android appearance rows expose (auto + light/dark/black + black-in-auto).
 * The flag row is drawn only while the system-following option is selected, because it means
 * nothing for a fixed choice — matching the phone, where the black-in-auto row exists only in
 * auto mode. A host persists the two values and applies them through `ForestThemeState`; the
 * dialog itself owns no storage.
 *
 * The four options are the cross-build vocabulary, so the dialog renders the same choice on the
 * desktop and on the iPhone. A host passes its own words for every member [strings]; the defaults
 * are the English the other shared dialogs ship. [error] renders a host-worded refusal or failure
 * beside the frame's buttons: the iPhone passes its frame's refusal text through, the desktop
 * renders the dialog without one (it saves silently), and the phone does not use this dialog.
 */
@Composable
fun AppearanceDialog(
    inputKey: Any,
    current: String,
    blackInAuto: Boolean,
    onSave: (theme: String, blackInAuto: Boolean) -> Unit,
    onDismiss: () -> Unit,
    strings: AppearanceStrings = AppearanceStrings(),
    error: String? = null,
    busy: Boolean = false
) {
    val normalized = remember(inputKey) {
        when (current.trim().lowercase()) {
            "light" -> "light"
            "dark" -> "dark"
            "black" -> "black"
            else -> "system"
        }
    }
    var selected by remember(inputKey) { mutableStateOf(normalized) }
    var blackAuto by remember(inputKey) { mutableStateOf(blackInAuto) }
    SharedDialogFrame(
        title = strings.title,
        onDismiss = onDismiss,
        dismissLabel = strings.cancel,
        confirmLabel = strings.save,
        onConfirm = { if (!busy) onSave(selected, selected == "system" && blackAuto) },
        confirmEnabled = !busy,
        message = error,
        content = {
            val options = listOf(
                "system" to strings.followSystem,
                "light" to strings.light,
                "dark" to strings.dark,
                "black" to strings.black
            )
            for ((value, label) in options) {
                ForestTextAction(
                    text = if (value == selected) strings.selected(label) else label,
                    enabled = !busy,
                    onClick = { if (!busy) selected = value }
                )
            }
            if (selected == "system") {
                SharedToggleRow(
                    label = strings.blackInSystemDark,
                    checked = blackAuto,
                    enabled = !busy,
                    onCheckedChange = { if (!busy) blackAuto = it }
                )
            }
        }
    )
}
