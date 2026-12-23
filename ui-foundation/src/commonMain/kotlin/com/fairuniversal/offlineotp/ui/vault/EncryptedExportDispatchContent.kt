package com.fairuniversal.offlineotp.ui.vault

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.fairuniversal.offlineotp.ui.portable.BackupExportAuthority
import com.fairuniversal.offlineotp.ui.portable.EncryptedBackupExportFailure
import com.fairuniversal.offlineotp.ui.portable.EncryptedBackupExportFlow
import com.fairuniversal.offlineotp.ui.portable.EncryptedExportInput
import com.fairuniversal.offlineotp.ui.portable.VaultControllerStrings

/** A form whose native effect transfers a confirmed export to a retained background task.
 * Handoff success is NOT a saved-file notice. The native task owns eventual storage completion.
 * Fields, validation, submission exclusion and safe error presentation stay common.
 */
@Composable
fun EncryptedExportDispatchContent(inputKey: Any, authorized: () -> Boolean,
    onConfirm: (String) -> String?, onDismiss: () -> Unit,
    onSnapshot: (() -> Unit)? = null, onMigrateAndSnapshot: ((String) -> Unit)? = null,
    strings: BackupDialogStrings = BackupDialogWording.of(), words: VaultControllerStrings = VaultControllerStrings()) {
    val flow = remember(inputKey) { EncryptedBackupExportFlow(0) }
    var revision by remember(inputKey) { mutableStateOf(0) }
    var error by remember(inputKey) { mutableStateOf<String?>(null) }
    DisposableEffect(flow) { onDispose { flow.close() } }
    val authority = object : BackupExportAuthority {
        override fun generation() = 0L // This exact form cannot acquire a later native request.
        override fun authorized() = authorized.invoke()
    }
    fun dispatch(password: String?, confirmation: String?, effect: () -> String?) {
        if (!flow.begin(authority)) return
        error = null
        val invalid = password?.let { EncryptedExportInput.validationError(it, confirmation.orEmpty(), words) }
        if (invalid != null) {
            if (flow.preparationFailed(authority, EncryptedBackupExportFailure.PASSWORD)) error = invalid
            revision++
            return
        }
        if (!flow.prepared(authority)) { revision++; return }
        revision++
        val nativeError = try { effect() } catch (_: Exception) { words.backupWriteFailed }
        if (flow.complete(authority, if (nativeError == null) null else EncryptedBackupExportFailure.EXPORT)) error = nativeError
        revision++
    }
    // Observe the common non-Compose owner without putting toolkit state in the contract.
    @Suppress("UNUSED_VARIABLE") val observedRevision = revision
    TransferSurfaceContent(TransferSurface.BackupExport(inputKey = inputKey, busy = flow.busy,
        error = error, strings = strings,
        onSubmit = { first, second -> dispatch(first, second) { onConfirm(first) } },
        onDismiss = { flow.close(); onDismiss() },
        onSnapshot = onSnapshot?.let { effect -> { dispatch(null, null) { effect(); null } } },
        onMigrateAndSnapshot = onMigrateAndSnapshot?.let { effect -> { password ->
            dispatch(password, password) { effect(password); null }
        } }))
}
