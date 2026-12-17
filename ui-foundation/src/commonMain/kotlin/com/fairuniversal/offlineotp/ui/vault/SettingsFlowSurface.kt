package com.fairuniversal.offlineotp.ui.vault

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import com.fairuniversal.offlineotp.ui.portable.*

/** One open settings dialog: its flow/form plus the single close that retires it. */
sealed interface SettingsFlowDialog {
    class BooleanSettings(val flow: BooleanSettingsFlow) : SettingsFlowDialog
    class Choice(val flow: ChoiceSettingsFlow) : SettingsFlowDialog
    class Numeric(val flow: NumericSettingsFlow) : SettingsFlowDialog
    class Authentication(val flow: AuthenticationSelectionFlow) : SettingsFlowDialog
    class Encryption(val flow: EncryptionSelectionFlow) : SettingsFlowDialog
    class BackupPassword(val form: BackupPasswordForm) : SettingsFlowDialog
    class BackupSource(val flow: BackupSourceFlow) : SettingsFlowDialog
    class KeyStoreReset(val flow: KeyStoreResetFlow) : SettingsFlowDialog

    fun close() {
        when (this) {
            is BooleanSettings -> flow.close()
            is Choice -> flow.close()
            is Numeric -> flow.close()
            is Authentication -> flow.close()
            is Encryption -> flow.close()
            is BackupPassword -> form.close()
            is BackupSource -> flow.close()
            is KeyStoreReset -> flow.close()
        }
    }
}

/** Typed post-save effects. Hosts own permissions, storage and window recreation. */
sealed interface SettingsCompletion {
    object Saved : SettingsCompletion
    class BooleanSaved(val effects: BooleanSettingsEffects) : SettingsCompletion
    class ChoiceSaved(val recreateWindow: Boolean) : SettingsCompletion
    class Authentication(val action: AuthenticationSelectionAction) : SettingsCompletion
    class Encryption(val action: EncryptionSelectionAction) : SettingsCompletion
}

/** A native credential container may wrap the common password fields, never the dialog. */
@Composable
fun SettingsFlowDialogContent(
    dialog: SettingsFlowDialog,
    onComplete: (SettingsCompletion) -> Unit,
    onDismiss: () -> Unit,
    protectedFields: (@Composable () -> Unit)? = null
) {
    val saved = { onComplete(SettingsCompletion.Saved) }
    when (dialog) {
        is SettingsFlowDialog.BooleanSettings -> {
            DisposableEffect(dialog.flow) { onDispose { dialog.flow.close() } }
            BooleanSettingsFlowContent(dialog.flow, { onComplete(SettingsCompletion.BooleanSaved(it)) }, onDismiss)
        }
        is SettingsFlowDialog.Choice -> {
            DisposableEffect(dialog.flow) { onDispose { dialog.flow.close() } }
            ChoiceSettingsFlowContent(dialog.flow, { onComplete(SettingsCompletion.ChoiceSaved(it)) }, onDismiss)
        }
        is SettingsFlowDialog.Numeric -> {
            DisposableEffect(dialog.flow) { onDispose { dialog.flow.close() } }
            NumericSettingsFlowContent(dialog.flow, saved, onDismiss)
        }
        is SettingsFlowDialog.Authentication -> AuthenticationSelectionFlowContent(dialog.flow,
            { onComplete(SettingsCompletion.Authentication(it)) }, onDismiss)
        is SettingsFlowDialog.Encryption -> EncryptionSelectionFlowContent(dialog.flow,
            { onComplete(SettingsCompletion.Encryption(it)) }, onDismiss)
        is SettingsFlowDialog.BackupPassword -> BackupPasswordFlowContent(dialog.form, saved, onDismiss,
            protectedFields ?: { BackupPasswordFields(dialog.form, saved) })
        is SettingsFlowDialog.BackupSource -> {
            DisposableEffect(dialog.flow) { onDispose { dialog.flow.close() } }
            BackupSourceFlowContent(dialog.flow, saved, onDismiss)
        }
        is SettingsFlowDialog.KeyStoreReset -> KeyStoreResetFlowContent(dialog.flow, saved, onDismiss)
    }
}
