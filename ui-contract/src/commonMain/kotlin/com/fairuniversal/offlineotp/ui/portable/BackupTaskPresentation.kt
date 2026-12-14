package com.fairuniversal.offlineotp.ui.portable

enum class BackupTaskKind { NONE, EXPORT, RESTORE }
enum class BackupTaskRoute { IGNORE, EXPORT_SAVED, EXPORT_FAILED, RESTORE_PREVIEW, RESTORE_FAILED }
class BackupTaskControls(val allowExit: Boolean, val exportEnabled: Boolean, val restoreEnabled: Boolean)

/** Presentation decisions for retained backup tasks. A successful decode only opens a preview;
 * it never installs entries or announces a restore. Native task adapters retain payloads and map
 * safe resource errors, while this owner chooses progress/confirmation/result navigation.
 */
object BackupTaskPresentation {
    fun complete(kind: BackupTaskKind, success: Boolean, hasDecodedPayload: Boolean): BackupTaskRoute = when (kind) {
        BackupTaskKind.NONE -> BackupTaskRoute.IGNORE
        BackupTaskKind.EXPORT -> if (success) BackupTaskRoute.EXPORT_SAVED else BackupTaskRoute.EXPORT_FAILED
        BackupTaskKind.RESTORE -> if (success && hasDecodedPayload) BackupTaskRoute.RESTORE_PREVIEW else BackupTaskRoute.RESTORE_FAILED
    }
    fun failed(kind: BackupTaskKind, saveDocumentPending: Boolean): BackupTaskRoute =
        if (kind == BackupTaskKind.EXPORT || saveDocumentPending) BackupTaskRoute.EXPORT_FAILED else BackupTaskRoute.RESTORE_FAILED

    fun progress(kind: BackupTaskKind, running: Boolean): BackupTaskControls? =
        if (kind == BackupTaskKind.NONE) null else BackupTaskControls(!running, !running, !running)
}
