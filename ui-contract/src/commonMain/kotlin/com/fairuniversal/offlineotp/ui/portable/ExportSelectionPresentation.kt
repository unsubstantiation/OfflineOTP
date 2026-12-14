package com.fairuniversal.offlineotp.ui.portable

class ExportSelectionPlan internal constructor(val surface: String?, val message: String) {
    val accepted: Boolean get() = surface != null
    val requiresSshBossSnapshot: Boolean get() = surface == VaultSurfaceKeys.SSHBOSS_EXPORT
}

/** Selection admission is presentation, not serialization. An empty browser plan never bypasses
 * plaintext consent by falling through to a direct native export capability.
 */
object ExportSelectionPresentation {
    fun handles(action: String): Boolean = action in setOf("csvExport", "archiveExport", "sshBossExport")
    fun plan(action: String, browserGroups: Int, foreignPasswords: Int, archives: Int,
             sshBossCandidates: Int, authorized: Boolean, submitting: Boolean,
             currentSurface: String, surfaceGeneration: Long, sessionGeneration: Long,
             words: VaultExportStrings): ExportSelectionPlan {
        if (!PortableActionNavigation.admitted(currentSurface, authorized, submitting, surfaceGeneration, sessionGeneration))
            return ExportSelectionPlan(null, "")
        return when (action) {
            "csvExport" -> if (browserGroups > 0 || foreignPasswords > 0 || archives > 0)
                ExportSelectionPlan(VaultSurfaceKeys.PASSWORD_EXPORT, "") else ExportSelectionPlan(null, words.noBrowserPasswords)
            "archiveExport" -> if (archives > 0) ExportSelectionPlan(VaultSurfaceKeys.ARCHIVE_EXPORT, "")
                else ExportSelectionPlan(null, words.noArchives)
            "sshBossExport" -> if (sshBossCandidates > 0) ExportSelectionPlan(VaultSurfaceKeys.SSHBOSS_EXPORT, "")
                else ExportSelectionPlan(null, words.noSshBossCandidates)
            else -> ExportSelectionPlan(null, "")
        }
    }
}
