package com.fairuniversal.offlineotp.ui.portable

/** Service projection only; no directory capability or credential material. */
class PortableAutomaticBackupState(val enabled: Boolean, val workerBusy: Boolean, val vaultCopy: Boolean,
    val minutes: Long, val keep: Long, val folder: String, val status: String, val remembered: Boolean) {
    override fun toString() = "PortableAutomaticBackupState(redacted)"
}

class PortableAutomaticBackupSurfaces {
    fun settings(state: PortableAutomaticBackupState, draft: Map<String, String>): PortableSurfaceState {
        fun info(key: String, title: String, value: String = "", detail: String = "") =
            PortableRow(key, title, value = value, detail = detail, kind = "info")
        val rows = mutableListOf(
            info("automaticInfo", "Automatic full-file backups or encrypted exports for this unlocked foreground session", detail =
                "Runs after successful vault saves (coalesced), at the selected interval, and on request. Configuration and separate backup password are remembered encrypted under the vault key, outside preferences. Resumes after unlock/foreground; never while locked. Key/password changes may require reconfiguration. Full-file mode copies the saved portable vault unchanged and uses its recovery password. Password-encrypted exports remain separate. No OS background scheduling. Writes to OfflineOTP-automatic; retention only removes matching files after a successful new backup. Keep a separate verified backup."),
            info("automaticStatus", state.status))
        if (state.enabled) {
            rows += listOf(info("automaticActiveFolder", "Destination folder", state.folder),
                info("automaticEncryption", "Encryption", if (state.vaultCopy) "Vault recovery password (file copy)" else "Backup password"),
                info("automaticActivePolicy", "Periodic interval / retention", "${state.minutes} minutes / ${state.keep} files"),
                PortableRow("automaticRun", "Back up now", enabled = !state.workerBusy),
                PortableRow("automaticDisable", "Disable and forget saved configuration"))
        } else {
            val copy = draft["automaticVaultCopy"]?.let { it == "true" } ?: state.vaultCopy
            rows += listOf(info("automaticDestination", "Destination folder", state.folder),
                PortableRow("automaticChooseFolder", "Choose destination folder…"),
                PortableRow("automaticVaultCopy", "Full saved vault file copies (no extra encryption layer)", kind = "toggle", checked = copy))
            if (copy) rows += info("automaticCopyInfo", "Copies the saved encrypted vault unchanged; recover each copy using the vault recovery password at the time. No separate backup password. Migrate a legacy vault in Backups first. Does not include preferences or device unlock credentials.")
            else rows += listOf(PortableRow("automaticPassword", "Separate backup password", value = draft["automaticPassword"].orEmpty(), kind = "secure"),
                PortableRow("automaticConfirmation", "Confirm backup password", value = draft["automaticConfirmation"].orEmpty(), kind = "secure"))
            rows += listOf(PortableRow("automaticMinutes", "Interval minutes (1–1440)", value = draft["automaticMinutes"] ?: state.minutes.toString(), kind = "text"),
                PortableRow("automaticKeep", "Backups to retain (1–100)", value = draft["automaticKeep"] ?: state.keep.toString(), kind = "text"),
                PortableRow("automaticEnable", "Enable and remember encrypted"))
            if (state.remembered) rows += PortableRow("automaticDisable", "Forget saved configuration")
        }
        return PortableSurfaceState("automaticBackup", "Automatic encrypted backups", listOf(PortableSection("", rows)),
            confirmLabel = "Done", dismissLabel = "Close", showConfirm = false)
    }
}
