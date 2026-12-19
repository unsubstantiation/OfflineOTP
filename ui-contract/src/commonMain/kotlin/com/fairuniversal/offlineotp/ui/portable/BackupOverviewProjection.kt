package com.fairuniversal.offlineotp.ui.portable

/** Capability snapshot only. Native handlers must revalidate authority when an action is invoked. */
class BackupOverviewSnapshot(
    val ready: Boolean,
    val exportEnabled: Boolean,
    val restoreEnabled: Boolean
)

/**
 * The backups page, from the one shared body.
 *
 * Every row is drawn on every build. The two encrypted-backup rows are this page's own actions: they
 * stay present whenever the host runs the page and state their enablement from the snapshot — a
 * closed frame or a provider that is off makes them disabled, not absent. Every other row exists
 * because its feature does, on every build, and is enabled by the same token.
 */
object BackupOverviewProjection {
    fun groups(state: BackupOverviewSnapshot, locale: String?, label: (String) -> String): List<PortableToolGroup> {
        val body = VaultPageBody.BACKUPS
        val items = body.rows().associate { row ->
            val enabled = when (row.key) {
                "backupExport" -> state.ready && state.exportEnabled
                "backupImport" -> state.ready && state.restoreEnabled
                else -> state.ready
            }
            row.key to PortableToolItem(row.key, label(row.key), enabled = enabled)
        }
        return sharedPageGroups(body, items) { PortablePageChrome.sectionTitle(it, locale) }
    }
}
