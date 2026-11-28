package com.fairuniversal.offlineotp.ui.vault

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.input.PasswordVisualTransformation
import com.fairuniversal.offlineotp.ui.portable.PortableInputBounds
import com.fairuniversal.offlineotp.ui.portable.PortableAutomaticBackupPolicy

/** Session-scoped credentials must never enter saveable state or portable preferences. */
@Composable
fun AutomaticBackupDialog(inputKey: Any, initialFolder: String, enabled: Boolean, busy: Boolean, status: String,
    onEnable: (String, String, String, Int, Int) -> Boolean, onDisable: () -> Unit, onRunNow: () -> Unit, onDismiss: () -> Unit,
    remembered: Boolean = false,
    initialMinutes: Int = PortableAutomaticBackupPolicy.DEFAULT_MINUTES,
    initialRetention: Int = PortableAutomaticBackupPolicy.DEFAULT_RETENTION,
    vaultCopyEnabled: Boolean = false,
    initialVaultCopy: Boolean = true,
    onEnableSnapshots: ((String, Int, Int) -> Boolean)? = null) {
    var folder by remember(inputKey, initialFolder) { mutableStateOf(initialFolder) }
    var password by remember(inputKey) { mutableStateOf("") }
    var confirmation by remember(inputKey) { mutableStateOf("") }
    var minutes by remember(inputKey, initialMinutes) { mutableStateOf(initialMinutes.toString()) }
    var keep by remember(inputKey, initialRetention) { mutableStateOf(initialRetention.toString()) }
    var useSnapshots by remember(inputKey, initialVaultCopy) { mutableStateOf(onEnableSnapshots != null && initialVaultCopy) }
    var invalid by remember(inputKey) { mutableStateOf(false) }
    fun clear() { password = ""; confirmation = "" }
    AlertDialog(onDismissRequest = { clear(); onDismiss() }, title = { Text("Automatic backups and exports") },
        text = { ScrollableDialogBody {
            Text("Runs after successful vault saves (coalesced), at the selected interval, and on request while this vault is unlocked. The configuration, including the password, is remembered encrypted under this vault's key, outside portable preferences, and resumes after unlock. Vault key/password changes may require reconfiguration. No locked-vault or OS background scheduling.")
            Text("Writes to an OfflineOTP-automatic subfolder. Retention removes only matching automatic-backup files, after a successful new write. Keep a separate verified backup. Disabling does not delete backups.")
            SharedStatusMessage(status)
            if (!enabled) {
                OutlinedTextField(enabled = !busy, value = folder, onValueChange = { if (it.length <= 4096) folder = it }, label = { Text("Existing private destination folder") })
                if (onEnableSnapshots != null) {
                    ForestTextAction(if (useSnapshots) "Use a separately encrypted export instead" else "Use full vault file copies instead", enabled = !busy,
                        onClick = { clear(); invalid = false; useSnapshots = !useSnapshots })
                    if (useSnapshots) Text("Copies the saved self-contained encrypted vault unchanged. No extra backup password, recipients, serialization or encryption layer. Recover copies with the vault recovery password used when each copy was made. Migrate legacy vaults in Backups first. Includes entries, not preferences or device unlock credentials.")
                }
                if (!useSnapshots) {
                    OutlinedTextField(enabled = !busy, value = password, onValueChange = { if (it.length <= PortableInputBounds.MAX_TEXT_CHARS) password = it }, label = { Text("Separate backup password") }, visualTransformation = PasswordVisualTransformation())
                    OutlinedTextField(enabled = !busy, value = confirmation, onValueChange = { if (it.length <= PortableInputBounds.MAX_TEXT_CHARS) confirmation = it }, label = { Text("Confirm backup password") }, visualTransformation = PasswordVisualTransformation())
                }
                OutlinedTextField(enabled = !busy, value = minutes, onValueChange = { if (it.length <= 4) minutes = it }, label = { Text("Interval minutes (1–1440)") })
                OutlinedTextField(enabled = !busy, value = keep, onValueChange = { if (it.length <= 3) keep = it }, label = { Text("Backups to retain (1–100)") })
            }
            if (invalid) SharedStatusMessage("Check the destination, matching nonempty passwords (exports only), portable-vault migration, interval and retention limits.")
            if (enabled) {
                Text("Encryption: ${if (vaultCopyEnabled) "vault recovery password (exact file copy)" else "backup password"}")
                Text("Destination: $initialFolder")
                Text("Periodic interval: $initialMinutes minutes. Retain up to $initialRetention automatic backups.")
                ForestTextAction("Back up now", enabled = !busy, onClick = onRunNow)

            }
            if (enabled || remembered) ForestTextAction("Disable and forget saved configuration", onClick = { clear(); onDisable() })
        } }, confirmButton = {
            if (!enabled) ForestTextAction("Enable and remember encrypted", enabled = !busy, onClick = {
                val interval = minutes.toIntOrNull(); val retention = keep.toIntOrNull()
                if (useSnapshots && onEnableSnapshots != null) {
                    invalid = interval == null || retention == null || interval !in 1..1440 || retention !in 1..100
                    if (!invalid) invalid = !onEnableSnapshots(folder, interval!!, retention!!)
                    clear()
                } else {
                    invalid = interval == null || retention == null || !PortableAutomaticBackupPolicy.valid(
                        interval, retention, password.length, password == confirmation)
                    if (!invalid) { invalid = !onEnable(folder, password, confirmation, interval!!, retention!!); clear() }
                }
            })
        }, dismissButton = { ForestTextAction("Close", onClick = { clear(); onDismiss() }) })
}
