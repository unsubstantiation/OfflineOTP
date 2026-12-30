package com.fairuniversal.offlineotp.ui.vault

import androidx.compose.runtime.*
import com.fairuniversal.offlineotp.ui.portable.BackupPasswordFlow
import com.fairuniversal.offlineotp.ui.portable.BackupPasswordPolicy
import com.fairuniversal.offlineotp.ui.portable.BackupPasswordText
import com.fairuniversal.offlineotp.ui.unlock.CredentialPairState
import com.fairuniversal.offlineotp.ui.unlock.SharedCredentialPair
import com.fairuniversal.offlineotp.ui.vault.ForestText

/** Common form owner, including transient fields, retry guidance and completion cleanup. */
class BackupPasswordForm(val flow: BackupPasswordFlow) {
    val input = CredentialPairState(BackupPasswordPolicy::valid)
    var revision by mutableStateOf(0)
        private set
    fun confirm(): Boolean {
        if (input.closed) return false
        val saved = flow.submit(input.password, input.confirmation)
        revision++
        if (saved) input.close()
        return saved
    }
    fun close() { flow.close(); input.close() }
}

@Composable
fun BackupPasswordFields(form: BackupPasswordForm, onSaved: () -> Unit) {
    val flow = form.flow
    SharedCredentialPair(form.input, flow.text(BackupPasswordText.PASSWORD),
        flow.text(BackupPasswordText.CONFIRMATION), flow.text(BackupPasswordText.SHOW),
        flow.text(BackupPasswordText.HIDE), { if (form.confirm()) onSaved() })
}

/** Native hosts may wrap the common fields with OS accessibility/autofill protection only. */
@Composable
fun BackupPasswordFlowContent(form: BackupPasswordForm, onSaved: () -> Unit, onDismiss: () -> Unit,
                              protectedFields: @Composable () -> Unit = { BackupPasswordFields(form, onSaved) }) {
    val flow = form.flow
    @Suppress("UNUSED_VARIABLE") val observed = form.revision
    DisposableEffect(form) { onDispose { form.close() } }
    SharedDialogFrame(title = flow.text(BackupPasswordText.TITLE),
        onDismiss = { form.close(); onDismiss() }, confirmLabel = flow.text(BackupPasswordText.SAVE),
        onConfirm = { if (form.confirm()) onSaved() },
        confirmEnabled = form.input.valid && !flow.submitting,
        dismissLabel = flow.text(BackupPasswordText.CANCEL), content = {
            ForestText(flow.text(BackupPasswordText.DESCRIPTION))
            protectedFields()
            if (flow.error.isNotEmpty()) ForestText(flow.error)
        })
}
