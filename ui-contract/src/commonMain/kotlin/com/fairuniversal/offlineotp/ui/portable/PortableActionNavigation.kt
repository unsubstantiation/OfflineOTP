package com.fairuniversal.offlineotp.ui.portable

/** Ordered navigation instructions, not native callbacks. Hosts perform cancellation/close, then
 * open, then picker launch. Picker identifiers are capability protocol keys, never display text.
 * Stateful editor/hardware/export commands remain with their dedicated shared workflow owners.
 */
class PortableActionRoute internal constructor(
    val surface: String? = null,
    val picker: String? = null,
    val closeCurrent: Boolean = false,
    val cancelPayload: Boolean = false,
    val clearDraft: Boolean = false,
    val keepDraft: Boolean = false
)
object PortableActionNavigation {
    private val plainSurfaces = setOf(VaultSurfaceKeys.ABOUT, VaultSurfaceKeys.AUTO_LOCK,
        VaultSurfaceKeys.PASSWORD_CHANGE, VaultSurfaceKeys.SETTINGS, VaultSurfaceKeys.BACKUPS,
        VaultSurfaceKeys.URI_IMPORT, VaultSurfaceKeys.STORAGE_LOCATION, VaultSurfaceKeys.CARD_LAYOUT,
        VaultSurfaceKeys.SEARCH_INCLUDES, VaultSurfaceKeys.APPEARANCE, VaultSurfaceKeys.AUTOMATIC_BACKUP,
        VaultSurfaceKeys.BACKUP_RETENTION)

    fun admitted(currentSurface: String, authorized: Boolean, submitting: Boolean,
                 surfaceGeneration: Long, sessionGeneration: Long): Boolean =
        authorized && !submitting && (currentSurface.isEmpty() || surfaceGeneration == sessionGeneration)

    fun route(action: String, currentSurface: String, authorized: Boolean, submitting: Boolean,
              surfaceGeneration: Long, sessionGeneration: Long): PortableActionRoute? {
        if (!admitted(currentSurface, authorized, submitting, surfaceGeneration, sessionGeneration)) return null
        if (action in plainSurfaces) return PortableActionRoute(surface = action)
        return when (action) {
            "prefsExport" -> PortableActionRoute(surface = VaultSurfaceKeys.PREFS_EXPORT_CONFIRM)
            // The card display form on these hosts is where the tap gestures and reveal timeout are edited.
            "revealTimeout", "singleTap", "doubleTap" -> PortableActionRoute(surface = VaultSurfaceKeys.CARD_LAYOUT)
            "backupExport" -> PortableActionRoute(surface = VaultSurfaceKeys.BACKUP_EXPORT_DIALOG, clearDraft = true, keepDraft = true)
            "switchToUriImport" -> PortableActionRoute(surface = VaultSurfaceKeys.URI_IMPORT, cancelPayload = true)
            "qrCamera" -> PortableActionRoute(picker = "qrCamera", closeCurrent = currentSurface != VaultSurfaceKeys.URI_IMPORT)
            "qrImageFromTools" -> PortableActionRoute(surface = VaultSurfaceKeys.URI_IMPORT, picker = "qrImage", cancelPayload = true)
            "qrImage" -> PortableActionRoute(picker = "qrImage", cancelPayload = true)
            "qrImageDiscard" -> PortableActionRoute(cancelPayload = true)
            "sshBossImport" -> PortableActionRoute(picker = "sshBoss", closeCurrent = true)
            "backupImport", "csvImport" -> PortableActionRoute(picker = "backup", closeCurrent = true)
            "importPasswordsCsv" -> PortableActionRoute(picker = "passwordsCsv", closeCurrent = true)
            "prefsImport" -> PortableActionRoute(picker = "preferences", closeCurrent = true)
            "fairEmailImport" -> PortableActionRoute(picker = "fairEmail", closeCurrent = true)
            "thunderbirdImport" -> PortableActionRoute(picker = "thunderbird", closeCurrent = true)
            else -> null
        }
    }
}
