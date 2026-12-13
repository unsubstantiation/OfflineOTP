package com.fairuniversal.offlineotp.ui.portable

/** Service projection only; no directory capability or credential material. */
class PortableAutomaticBackupState(val enabled: Boolean, val workerBusy: Boolean, val vaultCopy: Boolean,
    val minutes: Long, val keep: Long, val folder: String, val status: String, val remembered: Boolean) {
    override fun toString() = "PortableAutomaticBackupState(redacted)"
}

/** Explicit typed service metadata; never infer scheduling or encryption mode from translated rows. */
class PortableAutomaticBackupPresentation(val state: PortableAutomaticBackupState,
                                         val words: PortableAutomaticBackupStrings) {
    override fun toString(): String = "PortableAutomaticBackupPresentation(redacted)"
}

class PortableAutomaticBackupSurfaces {
    /**
     * Every word this screen shows. A host assigns its own [PortableAutomaticBackupStrings] to translate
     * the form; the default is the English the surface has always produced, so an existing host that
     * assigns nothing renders what it rendered before.
     */
    var strings: PortableAutomaticBackupStrings = PortableAutomaticBackupStrings()

    fun settings(state: PortableAutomaticBackupState, draft: Map<String, String>): PortableSurfaceState {
        val text = strings
        fun info(key: String, title: String, value: String = "", detail: String = "") =
            PortableRow(key, title, value = value, detail = detail, kind = "info")
        val rows = mutableListOf(
            info("automaticInfo", text.overview, detail = text.detail),
            info("automaticStatus", state.status))
        if (state.enabled) {
            rows += listOf(info("automaticActiveFolder", text.destination, state.folder),
                info("automaticEncryption", text.encryption,
                    if (state.vaultCopy) text.vaultCopyEncryption else text.backupPasswordEncryption),
                info("automaticActivePolicy", text.policy, text.intervalValue(state.minutes, state.keep)),
                PortableRow("automaticRun", text.backUpNow, enabled = !state.workerBusy),
                PortableRow("automaticDisable", text.disableAndForget))
        } else {
            val copy = draft["automaticVaultCopy"]?.let { it == "true" } ?: state.vaultCopy
            rows += listOf(info("automaticDestination", text.destination, state.folder),
                PortableRow("automaticChooseFolder", text.chooseFolder),
                PortableRow("automaticVaultCopy", text.vaultCopyToggle, kind = "toggle", checked = copy))
            if (copy) rows += info("automaticCopyInfo", text.copyInfo)
            else rows += listOf(PortableRow("automaticPassword", text.password, value = draft["automaticPassword"].orEmpty(), kind = "secure"),
                PortableRow("automaticConfirmation", text.confirmation, value = draft["automaticConfirmation"].orEmpty(), kind = "secure"))
            rows += listOf(PortableRow("automaticMinutes", text.minutes, value = draft["automaticMinutes"] ?: state.minutes.toString(), kind = "text"),
                PortableRow("automaticKeep", text.keep, value = draft["automaticKeep"] ?: state.keep.toString(), kind = "text"),
                PortableRow("automaticEnable", text.enable))
            if (state.remembered) rows += PortableRow("automaticDisable", text.forget)
        }
        return PortableSurfaceState("automaticBackup", text.title, listOf(PortableSection("", rows)),
            confirmLabel = text.done, dismissLabel = text.close, showConfirm = false,
            automaticBackup = PortableAutomaticBackupPresentation(state, text))
    }
}
