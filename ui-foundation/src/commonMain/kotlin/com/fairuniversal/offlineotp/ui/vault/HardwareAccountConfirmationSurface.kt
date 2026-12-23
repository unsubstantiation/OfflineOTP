package com.fairuniversal.offlineotp.ui.vault

import androidx.compose.runtime.Composable
import com.fairuniversal.offlineotp.ui.portable.PortableInputBounds

/** Ephemeral account-bound confirmation requests. The leaf owns typed confirmation and secrets;
 * native effects still validate session/device/account identity before issuing a command.
 */
sealed interface HardwareAccountConfirmationSurface {
    class Delete(
        val inputKey: Any,
        val label: String,
        val busy: Boolean,
        val onConfirm: (CharArray) -> Unit,
        val onDismiss: () -> Unit,
        val strings: HardwareOathDialogStrings = HardwareOathDialogWording.of(),
        val errorText: String? = null
    ) : HardwareAccountConfirmationSurface {
        private var active = true
        fun confirm(pin: CharArray) {
            if (active && !busy && pin.size <= PortableInputBounds.MAX_TEXT_CHARS) {
                active = false; onConfirm(pin)
            } else pin.fill('\u0000')
        }
        fun dismiss() { active = false; onDismiss() }
    }

    class Rename(
        val inputKey: Any,
        val label: String,
        val busy: Boolean,
        val onConfirm: (CharArray, String, String) -> Unit,
        val onDismiss: () -> Unit,
        val strings: HardwareOathDialogStrings = HardwareOathDialogWording.of(),
        val errorText: String? = null,
        val capable: Boolean = true
    ) : HardwareAccountConfirmationSurface {
        private var active = true
        fun confirm(pin: CharArray, issuer: String, name: String) {
            if (active && !busy && capable && name.isNotEmpty() && issuer.length <= 64 && name.length <= 64 &&
                pin.size <= PortableInputBounds.MAX_TEXT_CHARS) {
                active = false; onConfirm(pin, issuer, name)
            } else pin.fill('\u0000')
        }
        fun dismiss() { active = false; onDismiss() }
    }
}

/** Sole assembly owner for hardware rename/delete confirmation forms on every host. */
@Composable
fun HardwareAccountConfirmationSurfaceContent(surface: HardwareAccountConfirmationSurface) {
    when (surface) {
        is HardwareAccountConfirmationSurface.Delete -> HardwareOathDeleteDialog(
            inputKey = surface.inputKey, label = surface.label, busy = surface.busy,
            strings = surface.strings, errorText = surface.errorText,
            onConfirm = surface::confirm, onDismiss = surface::dismiss
        )
        is HardwareAccountConfirmationSurface.Rename -> HardwareOathRenameDialog(
            inputKey = surface.inputKey, label = surface.label, busy = surface.busy || !surface.capable,
            strings = surface.strings, errorText = surface.errorText,
            onConfirm = surface::confirm, onDismiss = surface::dismiss
        )
    }
}
