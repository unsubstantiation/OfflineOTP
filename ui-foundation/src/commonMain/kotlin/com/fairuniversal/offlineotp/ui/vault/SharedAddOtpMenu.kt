package com.fairuniversal.offlineotp.ui.vault

import androidx.compose.runtime.Composable
import com.fairuniversal.offlineotp.ui.portable.OtpAddOption

/**
 * The shared add-OTP tool menu: a small dialog listing the QR-based tools a host can run.
 *
 * OTPs are added by QR codes only, so the add button opens this menu instead of a type picker. The
 * entry type is whatever the QR payload declares. The host passes only the options it can actually
 * run (a host without a camera leaves [OtpAddOption.SCAN_QR] out, for example); [onSelect] receives
 * the chosen option's key and the host dispatches it to its import action.
 *
 * Secrets never enter this menu: it lists import *actions*, not entry values.
 */
@Composable
fun SharedAddOtpMenu(
    inputKey: Any,
    options: List<OtpAddOption>,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit,
    strings: SharedAddOtpMenuStrings = SharedAddOtpMenuWording.of()
) {
    SharedDialogFrame(
        title = strings.title,
        onDismiss = onDismiss,
        dismissLabel = strings.close,
        content = {
            for (option in options) {
                ForestTextAction(
                    text = strings.label(option),
                    onClick = { onSelect(option.key) }
                )
            }
        }
    )
}
