package com.fairuniversal.offlineotp.ui.portable

/**
 * The hardware screens that change the *vault's* relationship with the key: enroll it as a second
 * way in, and remove that enrollment.
 *
 * Reading and copying OATH material is the other half and stays with the host's reader; what is
 * here is the layout, the order, the enabled conditions and the words both of those operations had
 * built for themselves in Swift, in the Android dialogs and in the desktop dialogs.
 */
class VaultHardwareSurfaces {
    var strings: VaultHardwareStrings = VaultHardwareStrings()

    fun enroll(summary: PortableHardwareSummary): PortableSurfaceState {
        val text = strings
        val enabled = !summary.busy
        return PortableSurfaceState("hardwareEnroll", text.enrollTitle, listOf(PortableSection("", listOf(
            PortableRow("hardwareEnrollInfo", text.enrollInfo, kind = PortableRow.KIND_INFO, detail = text.enrollDetail),
            PortableRow("hardwareFidoPIN", text.fidoPin, value = summary.fidoPin,
                kind = PortableRow.KIND_SECURE, enabled = enabled),
            PortableRow("hardwareEnrollNFC", text.enrollNfc, enabled = enabled && summary.supportedNfc),
            PortableRow("hardwareEnrollUSB", text.enrollUsb, enabled = enabled && summary.supportedUsb)
        ))), confirmLabel = text.done, dismissLabel = text.close, showConfirm = false,
            message = if (summary.busy) text.enrollBusy else summary.status())
    }

    fun remove(summary: PortableHardwareSummary): PortableSurfaceState {
        val text = strings
        return PortableSurfaceState("hardwareRemove", text.removeTitle, listOf(PortableSection("", listOf(
            PortableRow("hardwareRemoveInfo", text.removeInfo, kind = PortableRow.KIND_INFO),
            PortableRow("hardwareRemoveConfirm", text.removeAction)
        ))), confirmLabel = text.done, dismissLabel = text.cancel, showConfirm = false,
            message = summary.message)
    }
}
