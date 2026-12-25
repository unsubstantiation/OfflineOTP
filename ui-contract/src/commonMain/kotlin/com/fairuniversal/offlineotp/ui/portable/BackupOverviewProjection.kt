package com.fairuniversal.offlineotp.ui.portable

/** Capability snapshot only. Native handlers must revalidate authority when an action is invoked. */
class BackupOverviewSnapshot(
    val ready: Boolean = true,
    val exportEnabled: Boolean = true,
    val restoreEnabled: Boolean = true,
    /** Whether backup file names carry the date; the timestamp row says so. */
    val appendDateTime: Boolean = false,
    /** Rows this host cannot act on. They are drawn like every other row, but disabled. */
    val unavailable: Set<String> = emptySet()
)

/**
 * The backups page: every row, with its words, detail line and enablement. Every app draws exactly
 * this; a closed frame or a provider that is off disables a row, it never removes one.
 */
object BackupOverviewProjection {
    fun groups(state: BackupOverviewSnapshot, locale: String?,
               words: VaultSettingsStrings = PortablePageChrome.of(locale)): List<PortableToolGroup> {
        fun item(key: String, label: String, detail: String = "") = PortableToolItem(key, label, detail,
            enabled = state.ready && key !in state.unavailable && when (key) {
                "backupExport" -> state.exportEnabled
                "backupImport" -> state.restoreEnabled
                else -> true
            })
        val items = listOf(
            item("backupExport", words.backupExport, words.backupExportDetail),
            item("backupImport", words.backupImport),
            item("automaticBackup", words.automaticBackup, words.automaticBackupDetail),
            item("backupTimestamp", words.timestampLabel(state.appendDateTime),
                if (state.appendDateTime) words.timestampOnDetail else words.timestampOffDetail),
            item("csvExport", words.csvExport),
            item("archiveExport", words.archiveExport),
            item("importPasswordsCsv", words.importPasswordsCsv),
            item("uriImport", words.uriImport),
            item("qrCamera", words.qrCamera),
            item("qrImageFromTools", words.qrImage),
            item("fairEmailExport", words.fairEmailExport),
            item("fairEmailImport", words.fairEmailImport),
            item("thunderbirdExport", words.thunderbirdExport),
            item("thunderbirdImport", words.thunderbirdImport),
            item("sshBossExport", words.sshBossExport),
            item("sshBossImport", words.sshBossImport)
        ).associateBy { it.key }
        return sharedPageGroups(VaultPageBody.BACKUPS, items) { PortablePageChrome.sectionTitle(it, locale) }
    }
}
