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

/**
 * The backups page, from the one shared body.
 *
 * A row is present when the host can answer it; a host without a capability omits it rather than
 * drawing a dead control. The two encrypted-backup rows are this page's own actions, so they stay
 * present whenever the host runs the page and are merely disabled — by a closed frame or by a
 * provider that is off — instead of disappearing and changing the page's shape.
 */
object BackupOverviewProjection {
    fun groups(state: BackupOverviewSnapshot, locale: String?, label: (String) -> String): List<PortableToolGroup> {
        val body = VaultPageBody.BACKUPS
        val items = body.rows().mapNotNull { row ->
            val item = when (row.key) {
                "EXPORT_ENCRYPTED" -> PortableToolItem(row.key, label(row.key),
                    enabled = state.ready && state.exportEnabled)
                "RESTORE_ENCRYPTED" -> PortableToolItem(row.key, label(row.key),
                    enabled = state.ready && state.restoreEnabled)
                else -> if (row.key in state.handedOffActions) PortableToolItem(row.key, label(row.key), enabled = state.ready) else null
            }
            item?.let { row.key to it }
        }.toMap()
        return sharedPageGroups(body, items) { PortablePageChrome.sectionTitle(it, locale) }
    }
}
