package com.fairuniversal.offlineotp.ui.portable

enum class VaultTransferRoute { BACKUP_EXPORT, SSHBOSS_EXPORT, RESTORE, URI_IMPORT, PASSWORD_IMPORT, EMAIL_IMPORT, THUNDERBIRD_IMPORT, SSHBOSS_IMPORT, ARCHIVE_EXPORT, PASSWORD_EXPORT, EMAIL_EXPORT, THUNDERBIRD_EXPORT, PREFERENCES_EXPORT, PREFERENCES_IMPORT }

interface VaultTransferNavigationPort {
    fun generation(): Long
    fun authorized(): Boolean
    fun activeRoutes(): Set<VaultTransferRoute>
    fun hardwareActive(): Boolean = false
    fun retireForms(): Boolean
}

/** Admission/launch owner for exclusive transfers, including native pickers with nested event loops.
 * Native transfer controllers still own payloads and must recheck destination/session identity before
 * accepting a picker result or mutating storage. Launch exclusion is not write authorization.
 */
class VaultTransferNavigation(private val port: VaultTransferNavigationPort) {
    private var launching = false
    private var closed = false

    val occupied: Boolean get() = launching || port.activeRoutes().isNotEmpty()

    fun launch(route: VaultTransferRoute, open: () -> Unit): Boolean {
        if (closed || launching) return false
        launching = true
        try {
            val generation = port.generation()
            fun current(): Boolean = !closed && port.authorized() && port.generation() == generation && !closed
            if (!current()) return false
            fun available(): Boolean {
                val active = port.activeRoutes()
                // Reopening an existing URI draft is not a second file-transfer request.
                return !port.hardwareActive() && (active.isEmpty() || (route == VaultTransferRoute.URI_IMPORT && active == setOf(route)))
            }
            if (!available() || !current() || !port.retireForms() || !available() || !current()) return false
            open()
            return true
        } finally { launching = false }
    }

    fun close() { closed = true }
}
