package com.fairuniversal.offlineotp.ui.portable

/** Capability snapshot only. Native handlers must revalidate authority when an action is invoked. */
class BackupOverviewSnapshot(
    val ready: Boolean,
    val exportEnabled: Boolean,
    val restoreEnabled: Boolean,
    handedOffActions: Set<String>
) {
    val handedOffActions: Set<String> = handedOffActions.toSet()
}

/** The expanded backup page uses the common catalogue, ordering and grouping, not host-built rows. */
object BackupOverviewProjection {
    fun groups(state: BackupOverviewSnapshot, locale: String?, label: (String) -> String): List<PortableToolGroup> {
        val body = VaultPageBody.BACKUPS_ANDROID
        val items = body.rows().associate { row ->
            val supported = when (row.key) {
                "EXPORT_ENCRYPTED" -> state.exportEnabled
                "RESTORE_ENCRYPTED" -> state.restoreEnabled
                else -> row.key in state.handedOffActions
            }
            row.key to PortableToolItem(row.key, label(row.key), enabled = state.ready && supported)
        }
        return sharedPageGroups(body, items) { PortablePageChrome.sectionTitle(it, locale) }
    }
}
