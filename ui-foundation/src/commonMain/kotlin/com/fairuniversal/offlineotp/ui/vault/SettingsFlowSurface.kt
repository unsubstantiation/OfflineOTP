package com.fairuniversal.offlineotp.ui.vault

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import com.fairuniversal.offlineotp.ui.portable.*

/** One open settings dialog: its flow/form plus the single close that retires it. */
sealed interface SettingsFlowDialog {
    class BooleanSettings(val flow: BooleanSettingsFlow) : SettingsFlowDialog
    class Choice(val flow: ChoiceSettingsFlow) : SettingsFlowDialog
    class BackupPassword(val form: BackupPasswordForm) : SettingsFlowDialog
    class BackupSource(val flow: BackupSourceFlow) : SettingsFlowDialog

    fun close() {
        when (this) {
            is BooleanSettings -> flow.close()
            is Choice -> flow.close()
            is BackupPassword -> form.close()
            is BackupSource -> flow.close()
        }
    }
}

/** Typed post-save effects. Hosts own permissions, storage and window recreation. */
sealed interface SettingsCompletion {
    object Saved : SettingsCompletion
    class BooleanSaved(val effects: BooleanSettingsEffects) : SettingsCompletion
    class ChoiceSaved(val recreateWindow: Boolean) : SettingsCompletion
}

/**
 * Saves [dialog] with the options in [selected] (the one chosen, or every one ticked) and returns what
 * the host still has to do, or null when nothing was saved and the dialog stays open.
 */
fun settingsFlowSubmit(dialog: SettingsFlowDialog, selected: Set<Int>): SettingsCompletion? = when (dialog) {
    is SettingsFlowDialog.BooleanSettings ->
        if (dialog.flow.confirmSelection(selected)) SettingsCompletion.BooleanSaved(dialog.flow.effectsOnSave) else null
    is SettingsFlowDialog.Choice ->
        if (dialog.flow.submit(selected.singleOrNull() ?: -1)) SettingsCompletion.ChoiceSaved(dialog.flow.recreateWindowOnSave) else null
    is SettingsFlowDialog.BackupPassword -> if (dialog.form.confirm()) SettingsCompletion.Saved else null
    is SettingsFlowDialog.BackupSource ->
        if (dialog.flow.submit(selected.singleOrNull() ?: -1)) SettingsCompletion.Saved else null
}

/** The dialog a settings row opens, or null when the row is not one of the shared dialogs. */
fun SettingsFlows.dialogFor(key: String): SettingsFlowDialog? =
    BooleanSettingsKind.fromRoute(key)?.let { SettingsFlowDialog.BooleanSettings(booleans(it)) }
        ?: ChoiceSettingsKind.fromRoute(key)?.let { SettingsFlowDialog.Choice(choice(it)) }
        ?: when (key) {
            "separateBackupPassword" -> SettingsFlowDialog.BackupPassword(BackupPasswordForm(backupPassword()))
            "backupPasswordSource" -> SettingsFlowDialog.BackupSource(backupSource())
            else -> null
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
        is SettingsFlowDialog.BackupPassword -> BackupPasswordFlowContent(dialog.form, saved, onDismiss,
            protectedFields ?: { BackupPasswordFields(dialog.form, saved) })
        is SettingsFlowDialog.BackupSource -> {
            DisposableEffect(dialog.flow) { onDispose { dialog.flow.close() } }
            BackupSourceFlowContent(dialog.flow, saved, onDismiss)
        }
    }
}
