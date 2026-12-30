package com.fairuniversal.offlineotp.ui.vault

import androidx.compose.runtime.*
import androidx.compose.ui.text.input.PasswordVisualTransformation
import com.fairuniversal.offlineotp.ui.portable.PortableInputBounds
import com.fairuniversal.offlineotp.ui.portable.SshBossExportInput
import com.fairuniversal.offlineotp.ui.portable.UnicodeWellFormed
import com.fairuniversal.offlineotp.ui.vault.ForestText
import com.fairuniversal.offlineotp.ui.vault.ForestTextField

@Composable
fun SshBossChoices(choices: List<String>, selected: Set<Int>, enabled: Boolean,
                  strings: SshBossExportStrings = SshBossExportWording.of(), change: (Set<Int>) -> Unit) {
    ForestText(strings.choicesNote)
    choices.forEachIndexed { index, label ->
        SharedToggleRow(
            label = label,
            checked = index in selected,
            enabled = enabled,
            onCheckedChange = { checked -> change(if (checked) selected + index else selected - index) }
        )
    }
}

@Composable
fun SshBossExportDialog(inputKey: Any, choices: List<String>, busy: Boolean, error: String?,
                      onSubmit: (Set<Int>, Boolean, String, String) -> Unit, onDismiss: () -> Unit,
                      strings: SshBossExportStrings = SshBossExportWording.of()) {
    var selected by remember(inputKey) { mutableStateOf<Set<Int>>(emptySet()) }
    var plainText by remember(inputKey) { mutableStateOf(false) }
    var password by remember(inputKey) { mutableStateOf("") }
    var confirmation by remember(inputKey) { mutableStateOf("") }
    fun dismiss() { password = ""; confirmation = ""; onDismiss() }
    // An unpaired surrogate in the export password collapses to U+FFFD inside the Argon2id KDF, so
    // two different typed passwords could derive the same SSHBoss vault key: refuse it here rather
    // than seal an export the person never meant to create.
    val passwordBroken = !plainText && UnicodeWellFormed.hasUnpairedSurrogates(password)
    SharedDialogFrame(
        title = strings.title,
        onDismiss = { dismiss() },
        confirmLabel = strings.exportAction,
        onConfirm = {
            val first = password; val second = confirmation; password = ""; confirmation = ""
            if (!busy && SshBossExportInput.validationError(selected.toList(), choices.indices.toSet(),
                    plainText, first, second) == null) onSubmit(selected, plainText, first, second)
        },
        confirmEnabled = !busy && SshBossExportInput.validationError(selected.toList(), choices.indices.toSet(),
            plainText, password, confirmation) == null,
        dismissLabel = strings.cancel,
        message = error ?: if (passwordBroken) strings.passwordBrokenCharacter else null,
        content = {
            if (choices.isEmpty()) ForestText(strings.nothingToExport)
            SshBossChoices(choices, selected, !busy, strings = strings) { selected = it }
            SharedToggleRow(
                label = strings.plainTextOption,
                checked = plainText,
                enabled = !busy,
                onCheckedChange = { plainText = it; password = ""; confirmation = "" }
            )
            ForestText(strings.plainWarning)
            ForestText(if (plainText) strings.plainWriteNote else strings.encryptedWriteNote)
            if (!plainText) {
                ForestTextField(value = password, onValueChange = { if (it.length <= PortableInputBounds.MAX_TEXT_CHARS) password = it }, enabled = !busy,
                    label = { ForestText(strings.exportPasswordField) }, visualTransformation = PasswordVisualTransformation())
                ForestTextField(value = confirmation, onValueChange = { if (it.length <= PortableInputBounds.MAX_TEXT_CHARS) confirmation = it }, enabled = !busy,
                    label = { ForestText(strings.confirmPasswordField) }, visualTransformation = PasswordVisualTransformation())
            }
            if (busy) ForestText(strings.working)
        }
    )
}
