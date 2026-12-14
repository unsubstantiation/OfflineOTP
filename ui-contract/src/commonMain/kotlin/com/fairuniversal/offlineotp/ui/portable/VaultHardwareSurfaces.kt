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
        val enabled = !summary.busy && summary.enrollmentPhase == HardwareEnrollmentStage.INPUT
        return PortableSurfaceState("hardwareEnroll", text.enrollTitle, listOf(PortableSection("", listOf(
            PortableRow("hardwareEnrollInfo", text.enrollInfo, kind = PortableRow.KIND_INFO, detail = text.enrollDetail),
            PortableRow("hardwareFidoPIN", text.fidoPin, value = summary.fidoPin,
                kind = PortableRow.KIND_SECURE, enabled = enabled),
            PortableRow("hardwareEnrollNFC", text.enrollNfc, enabled = enabled && summary.supportedNfc),
            PortableRow("hardwareEnrollUSB", text.enrollUsb, enabled = enabled && summary.supportedUsb)
        ))), confirmLabel = text.done, dismissLabel = text.close, showConfirm = false,
            busy = summary.busy, message = if (summary.busy) text.enrollBusy else summary.status(text))
    }

    fun remove(summary: PortableHardwareSummary): PortableSurfaceState {
        val text = strings
        val phase = if (summary.busy && summary.removalPhase == PortableHardwareRemovalPhase.CONFIRM)
            PortableHardwareRemovalPhase.REMOVING else summary.removalPhase
        return PortableSurfaceState("hardwareRemove", text.removeTitle, listOf(PortableSection("", listOf(
            PortableRow("hardwareRemoveInfo", text.removeInfo, value = phase.name, kind = PortableRow.KIND_INFO),
            PortableRow("hardwareRemoveConfirm", text.removeAction, enabled = !summary.busy && phase == PortableHardwareRemovalPhase.CONFIRM)
        ))), confirmLabel = text.done, dismissLabel = text.cancel, showConfirm = false,
            busy = phase == PortableHardwareRemovalPhase.REMOVING, message = summary.message)
    }

    fun seedCopy(summary: PortableHardwareSummary): PortableSurfaceState {
        val text = strings
        val enabled = !summary.busy && summary.copyPhase in setOf(HardwareSeedCopyStage.SELECT, HardwareSeedCopyStage.CONFIRM)
        val rows = mutableListOf(info("hardwareSeedInfo", text.seedInfo, text.seedDetail))
        if (summary.copyIndex >= 0) {
            rows += info("hardwareSeedSelected", text.seedSelected, summary.copyName)
            rows += PortableRow("hardwareSeedPassword", text.seedPassword, value = summary.copyPassword,
                kind = PortableRow.KIND_SECURE, enabled = enabled)
            rows += PortableRow("hardwareSeedTouch", text.seedTouch,
                value = summary.copyTouch.toString(), kind = PortableRow.KIND_TOGGLE,
                checked = summary.copyTouch, enabled = enabled)
            rows += PortableRow("hardwareSeedConsent", text.seedConsent,
                value = summary.copyConsent.toString(), kind = PortableRow.KIND_TOGGLE,
                checked = summary.copyConsent, enabled = enabled)
            rows += PortableRow("hardwareSeedNFC", text.seedNfc, enabled = enabled && summary.supportedNfc)
            rows += PortableRow("hardwareSeedUSB", text.seedUsb, enabled = enabled && summary.supportedUsb)
        } else {
            // The host filtered these with its own copy policy; an empty list is why the row exists.
            for (candidate in summary.copyCandidates) {
                rows += PortableRow("hardwareSeedSelect:${candidate.index}", candidate.name, enabled = enabled)
            }
            if (summary.copyCandidates.isEmpty()) rows += info("hardwareSeedEmpty", text.seedEmpty)
        }
        return PortableSurfaceState("hardwareSeedCopy", text.seedTitle, listOf(PortableSection("", rows)),
            confirmLabel = text.done, dismissLabel = text.close, showConfirm = false,
            busy = summary.busy, message = if (summary.busy) text.seedBusy else summary.status(text))
    }

    fun oath(summary: PortableHardwareSummary): PortableSurfaceState {
        val text = strings
        val enabled = !summary.busy
        val rows = mutableListOf(
            info("hardwareInfo", text.oathInfo, text.oathDetail),
            PortableRow("hardwarePassword", text.oathPassword, value = summary.oathPassword,
                kind = PortableRow.KIND_SECURE, enabled = enabled),
            PortableRow("hardwareCounterConsent", text.oathCounterConsent,
                value = summary.counterConsent.toString(), kind = PortableRow.KIND_TOGGLE,
                checked = summary.counterConsent, enabled = enabled),
            PortableRow("hardwareNFC", text.oathNfc, enabled = enabled && summary.supportedNfc),
            PortableRow("hardwareUSB", text.oathUsb, enabled = enabled && summary.supportedUsb)
        )
        summary.accounts.forEachIndexed { index, account ->
            rows += info("hardwareAccount:$index", account.label, value = account.counterBased.toString())
            rows += PortableRow("hardwareCalculate:$index", text.calculate(account.label),
                enabled = enabled,
                detail = if (account.counterBased) text.calculateHotpDetail else text.calculateTimeDetail)
        }
        summary.accounts.forEachIndexed { index, account ->
            rows += PortableRow("hardwareDeleteSelect:$index", text.deleteSelect(account.label), enabled = enabled)
        }
        summary.accounts.forEachIndexed { index, account ->
            rows += PortableRow("hardwareRenameSelect:$index", text.renameSelect(account.label),
                enabled = enabled && account.canRename,
                detail = if (account.canRename) text.renameDetail else text.renameUnsupportedDetail)
        }
        summary.accounts.getOrNull(summary.renameIndex)?.let { account ->
            rows += info("hardwareRenameWarning", text.renameWarning(account.label), value = summary.renameIndex.toString(), enabled = account.canRename)
            rows += PortableRow("hardwareRenameIssuer", text.renameIssuer, value = summary.renameIssuer,
                kind = PortableRow.KIND_TEXT, enabled = enabled)
            rows += PortableRow("hardwareRenameName", text.renameName, value = summary.renameName,
                kind = PortableRow.KIND_TEXT, enabled = enabled)
            rows += PortableRow("hardwareRenameConfirmation", text.renameConfirmation,
                value = summary.renameConfirmation, kind = PortableRow.KIND_TEXT, enabled = enabled)
            rows += PortableRow("hardwareRenameConfirm", text.renameConfirm,
                enabled = HardwareInteractionPolicy.canRename(summary.busy, account.canRename,
                    summary.renameName, summary.renameConfirmation))
        }
        summary.accounts.getOrNull(summary.deleteIndex)?.let { account ->
            rows += info("hardwareDeleteWarning", text.deleteWarning(account.label), value = summary.deleteIndex.toString())
            rows += PortableRow("hardwareDeleteConfirmation", text.deleteConfirmation,
                value = summary.deleteConfirmation, kind = PortableRow.KIND_TEXT, enabled = enabled)
            rows += PortableRow("hardwareDeleteConfirm", text.deleteConfirm,
                enabled = HardwareInteractionPolicy.canDelete(summary.busy, summary.deleteConfirmation))
        }
        if (summary.code.isNotEmpty()) {
            rows += info("hardwareCode", text.code, value = summary.code)
            rows += PortableRow("hardwareCopy", text.copyCode, enabled = enabled)
        }
        return PortableSurfaceState("hardwareOath", text.oathTitle, listOf(PortableSection("", rows)),
            confirmLabel = text.done, dismissLabel = text.closeOnly, showConfirm = false,
            message = if (summary.busy) text.oathBusy else summary.status(text))
    }

    private fun info(key: String, title: String, detail: String? = null, value: String = "", enabled: Boolean = true) =
        PortableRow(key, title, value = value, kind = PortableRow.KIND_INFO, detail = detail.orEmpty(), enabled = enabled)
}
