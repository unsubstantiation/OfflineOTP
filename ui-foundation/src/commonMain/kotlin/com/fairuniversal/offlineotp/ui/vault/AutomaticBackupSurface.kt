package com.fairuniversal.offlineotp.ui.vault

import androidx.compose.runtime.Composable
import com.fairuniversal.offlineotp.ui.portable.PortableAutomaticBackupPolicy
import com.fairuniversal.offlineotp.ui.portable.PortableInputBounds

/** Ephemeral common form request. Folder strings are display/input, never native directory authority.
 * Worker cancellation (disable) remains available while a backup is running, but not while a
 * configuration submission is already pending. Native adapters independently revalidate authority.
 */
class AutomaticBackupSurface(
    val inputKey: Any,
    val initialFolder: String,
    val enabled: Boolean,
    val busy: Boolean,
    val status: String,
    private val onEnable: (String, String, String, Int, Int) -> Boolean,
    private val onDisable: () -> Unit,
    private val onRunNow: () -> Unit,
    private val onDismiss: () -> Unit,
    val remembered: Boolean = false,
    val initialMinutes: Int = PortableAutomaticBackupPolicy.DEFAULT_MINUTES,
    val initialRetention: Int = PortableAutomaticBackupPolicy.DEFAULT_RETENTION,
    val vaultCopyEnabled: Boolean = false,
    val initialVaultCopy: Boolean = true,
    private val onEnableSnapshots: ((String, Int, Int) -> Boolean)? = null,
    private val onChooseFolder: (() -> Unit)? = null,
    val submitting: Boolean = false,
    val strings: AutomaticBackupDialogStrings = AutomaticBackupDialogStrings()
) {
    private var active = true
    private var configurationAccepted = false
    private var configuring = false
    private fun configure(effect: () -> Boolean): Boolean {
        configuring = true
        return try { effect().also { if (it) configurationAccepted = true } }
        finally { configuring = false }
    }
    val snapshotsSupported: Boolean get() = onEnableSnapshots != null
    val folderPickerSupported: Boolean get() = onChooseFolder != null
    private fun validDestination(folder: String): Boolean = folder.isNotBlank() && folder.length <= 4096
    fun enable(folder: String, password: String, confirmation: String, minutes: Int, keep: Int): Boolean {
        if (!active || configuring || configurationAccepted || enabled || busy || submitting || !validDestination(folder) ||
            !PortableAutomaticBackupPolicy.valid(minutes, keep, password.length, password == confirmation) ||
            confirmation.length > PortableInputBounds.MAX_TEXT_CHARS) return false
        return configure { onEnable(folder, password, confirmation, minutes, keep) }
    }
    fun enableSnapshots(folder: String, minutes: Int, keep: Int): Boolean {
        if (!active || configuring || configurationAccepted || enabled || busy || submitting || !validDestination(folder) ||
            minutes !in 1..1440 || keep !in 1..100) return false
        return configure { onEnableSnapshots?.invoke(folder, minutes, keep) == true }
    }
    fun chooseFolder() { if (active && !enabled && !busy && !submitting) onChooseFolder?.invoke() }
    fun disable() { if (active && !submitting && (enabled || remembered)) onDisable() }
    fun runNow() { if (active && enabled && !busy && !submitting) onRunNow() }
    fun dismiss() { if (active) { active = false; onDismiss() } }
    /**
     * Retire this surface without asking the host to close: a rebuilt surface (for example after
     * the destination folder changed) supersedes the old one, and the host stays open for the new.
     */
    fun supersede() { active = false }
    override fun toString(): String = "AutomaticBackupSurface(redacted)"
}

/** Sole application form assembly for desktop and portable/Apple automatic backups. */
@Composable
fun AutomaticBackupSurfaceContent(surface: AutomaticBackupSurface) {
    AutomaticBackupDialog(
        inputKey = surface.inputKey, initialFolder = surface.initialFolder,
        enabled = surface.enabled, busy = surface.busy || surface.submitting, status = surface.status,
        onEnable = surface::enable, onDisable = surface::disable, onRunNow = surface::runNow,
        onDismiss = surface::dismiss, remembered = surface.remembered,
        initialMinutes = surface.initialMinutes, initialRetention = surface.initialRetention,
        vaultCopyEnabled = surface.vaultCopyEnabled, initialVaultCopy = surface.initialVaultCopy,
        onEnableSnapshots = if (surface.snapshotsSupported) surface::enableSnapshots else null,
        onChooseFolder = if (surface.folderPickerSupported) surface::chooseFolder else null,
        disableEnabled = !surface.submitting, strings = surface.strings)
}
