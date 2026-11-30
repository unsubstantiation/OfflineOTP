package com.fairuniversal.offlineotp.ui.portable

/** Toolkit/engine-free dialog navigation. Confined to the host UI thread; contains no secrets.
 * Hosts execute cleanup before publishing open/close, and retain native request identity checks.
 * This is not a session authorization mechanism or a substitute for operation admission.
 */
class PortableSurfaceNavigation {
    var key: String = ""
        private set
    var generation: Long = 0
        private set

    fun open(key: String, generation: Long) {
        this.key = key
        this.generation = generation
    }

    fun close() {
        key = ""
        generation = 0
    }

    /** Preview/read/confirm stays within its operation surface. Reopening that surface preserves
     * scoped buffers; replacing it with another operation cancels and releases them.
     */
    fun cleanup(nextKey: String, dismissing: Boolean): PortableSurfaceCleanup {
        val leaving = dismissing || key != nextKey
        return PortableSurfaceCleanup(
            cancelRestore = key == "restore" && leaving,
            clearBackupSecrets = key == "automaticBackup" && leaving,
            cancelHardware = key in HARDWARE && leaving,
            cancelMigrationImport = leaving && key == "uriImport",
            clearLinScpImport = leaving && key == "linScpImport",
            clearPendingImport = leaving && key in IMPORTS
        )
    }

    private companion object {
        val HARDWARE = setOf("hardwareOath", "hardwareEnroll", "hardwareRemove", "hardwareSeedCopy")
        val IMPORTS = setOf("restore", "fairEmailImport", "passwordImportChoice", "thunderbirdConfirm", "prefsConfirm")
    }
}

/** Effect instructions only: the platform still owns cancellation handles and buffer lifetimes. */
class PortableSurfaceCleanup(
    val cancelRestore: Boolean,
    val clearBackupSecrets: Boolean,
    val cancelHardware: Boolean,
    val cancelMigrationImport: Boolean,
    val clearLinScpImport: Boolean,
    val clearPendingImport: Boolean
)
