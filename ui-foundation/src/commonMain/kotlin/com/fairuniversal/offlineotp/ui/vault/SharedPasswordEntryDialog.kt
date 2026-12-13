package com.fairuniversal.offlineotp.ui.vault

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import com.fairuniversal.offlineotp.ui.portable.PortableEmailField
import com.fairuniversal.offlineotp.ui.portable.PortableInputBounds
import com.fairuniversal.offlineotp.ui.portable.PortablePasswordEditDraft
import com.fairuniversal.offlineotp.ui.theme.ForestPalette

/**
 * Shared password / archive entry creation and editing form across Android, Desktop and iOS.
 *
 * Never preloads a stored password; clears any typed password from local Compose state before
 * invoking [onSubmit], [onDismiss], or mode-switch callbacks.
 */
@Composable
fun SharedPasswordEntryDialog(
    inputKey: Any,
    initial: PortablePasswordEditDraft,
    failed: Boolean,
    onSubmit: (PortablePasswordEditDraft) -> Unit,
    onDismiss: () -> Unit,
    editing: Boolean = true,
    submitNotice: String? = null,
    maxFieldChars: Int = PortableInputBounds.MAX_PASSWORD_FIELD_CHARS,
    errorText: String? = null,
    thumbnailNames: List<String> = emptyList(),
    artwork: VaultArtwork? = null,
    artworkPicker: (@Composable (selected: String, onSelect: (String) -> Unit, onCancel: () -> Unit) -> Unit)? = null,
    onSwitchToManual: (() -> Unit)? = null,
    onSwitchToEmail: (() -> Unit)? = null,
    onSwitchToUriImport: (() -> Unit)? = null,
    onManageTags: (() -> Unit)? = null,
    onViewDetails: (() -> Unit)? = null,
    onExportArchive: (() -> Unit)? = null,
    onDelete: (() -> Unit)? = null,
    busy: Boolean = false,
    strings: SharedPasswordEntryStrings = SharedPasswordEntryStrings()
) {
    var revealPassword by remember(inputKey) { mutableStateOf(false) }
    var pickingThumbnail by remember(inputKey) { mutableStateOf(false) }
    var input by remember(inputKey) { mutableStateOf(initial) }
    fun clearState() {
        pickingThumbnail = false
        input = PortablePasswordEditDraft()
        revealPassword = false
    }
    fun dismiss() {
        clearState()
        onDismiss()
    }
    val canCreate = !editing &&
        input.password.isNotEmpty() &&
        (input.issuer.isNotBlank() || input.url.isNotBlank() || input.username.isNotBlank())
    val failureMessage = errorText
        ?: if (failed) (if (editing) strings.updateFailed else strings.addFailed) else null
    SharedDialogFrame(
        title = when {
            !editing -> strings.addTitle
            input.archiveMode -> strings.editArchiveTitle
            else -> strings.editTitle
        },
        onDismiss = { dismiss() },
        confirmLabel = if (editing) strings.save else strings.add,
        onConfirm = {
            val submitted = input
            input = input.withoutPassword()
            revealPassword = false
            onSubmit(submitted)
        },
        confirmEnabled = !busy && !pickingThumbnail && (editing || canCreate),
        dismissLabel = strings.cancel,
        message = failureMessage ?: submitNotice,
        content = {
            if (pickingThumbnail && artworkPicker != null) {
                artworkPicker(
                    input.thumbnail,
                    { chosen ->
                        input = input.copy(thumbnail = if (editing) chosen.ifEmpty { initial.thumbnail } else chosen)
                        pickingThumbnail = false
                    },
                    { pickingThumbnail = false }
                )
            } else {
                Column {
                    if (!editing) {
                        if (onSwitchToManual != null && EntryEditorActionPolicy.creationNavigation(editing, busy)) {
                            ForestTextAction(
                                text = strings.switchToManual,
                                onClick = { if (EntryEditorActionPolicy.creationNavigation(editing, busy)) { clearState(); onSwitchToManual() } }
                            )
                        }
                        if (onSwitchToEmail != null && EntryEditorActionPolicy.creationNavigation(editing, busy)) {
                            ForestTextAction(
                                text = strings.switchToEmail,
                                onClick = { if (EntryEditorActionPolicy.creationNavigation(editing, busy)) { clearState(); onSwitchToEmail() } }
                            )
                        }
                        if (onSwitchToUriImport != null && EntryEditorActionPolicy.creationNavigation(editing, busy)) {
                            ForestTextAction(
                                text = strings.switchToUriImport,
                                onClick = { if (EntryEditorActionPolicy.creationNavigation(editing, busy)) { clearState(); onSwitchToUriImport() } }
                            )
                        }
                        OutlinedTextField(
                            enabled = !busy,
                            value = input.issuer,
                            onValueChange = { if (it.length <= PortableInputBounds.MAX_TEXT_CHARS) input = input.copy(issuer = it) },
                            label = { Text(text = strings.issuerField) }
                        )
                        OutlinedTextField(
                            enabled = !busy,
                            value = input.url,
                            onValueChange = { if (it.length <= maxFieldChars) input = input.copy(url = it) },
                            label = { Text(text = strings.urlField) }
                        )
                        OutlinedTextField(
                            enabled = !busy,
                            value = input.username,
                            onValueChange = { if (it.length <= maxFieldChars) input = input.copy(username = it) },
                            label = { Text(text = strings.usernameField) }
                        )
                        OutlinedTextField(
                            enabled = !busy,
                            value = input.password,
                            onValueChange = { if (it.length <= maxFieldChars) input = input.copy(password = it) },
                            label = { Text(text = strings.passwordField) },
                            visualTransformation = if (revealPassword) VisualTransformation.None else PasswordVisualTransformation()
                        )
                        ForestTextAction(
                            text = if (revealPassword) strings.hidePassword else strings.showPassword,
                            onClick = { revealPassword = !revealPassword }
                        )
                        OutlinedTextField(
                            enabled = !busy,
                            value = input.note,
                            onValueChange = { if (it.length <= maxFieldChars) input = input.copy(note = it) },
                            singleLine = false,
                            label = { Text(text = strings.noteField) }
                        )
                    } else if (input.archiveMode) {
                        Text(text = strings.archiveSize(input.archiveSizeBytes))
                        OutlinedTextField(
                            enabled = !busy,
                            value = input.issuer,
                            onValueChange = { if (it.length <= PortableInputBounds.MAX_TEXT_CHARS) input = input.copy(issuer = it) },
                            label = { Text(text = strings.issuerOnlyField) }
                        )
                        OutlinedTextField(
                            enabled = !busy,
                            value = input.label,
                            onValueChange = { if (it.length <= PortableInputBounds.MAX_TEXT_CHARS) input = input.copy(label = it) },
                            label = { Text(text = strings.accountField) }
                        )
                    } else if (input.customColumnsMode) {
                        Text(text = strings.blankFieldsNote)
                        OutlinedTextField(
                            enabled = !busy,
                            value = input.issuer,
                            onValueChange = { if (it.length <= PortableInputBounds.MAX_TEXT_CHARS) input = input.copy(issuer = it) },
                            label = { Text(text = strings.issuerOnlyField) }
                        )
                        OutlinedTextField(
                            enabled = !busy,
                            value = input.label,
                            onValueChange = { if (it.length <= PortableInputBounds.MAX_TEXT_CHARS) input = input.copy(label = it) },
                            label = { Text(text = strings.accountField) }
                        )
                        input.extraFields.forEachIndexed { idx, field ->
                            val isSecret = field.kind == PortableEmailField.KIND_SECRET
                            OutlinedTextField(
                                enabled = !busy,
                                value = field.value,
                                onValueChange = { next ->
                                    if (next.length <= maxFieldChars) {
                                        input = input.copy(
                                            extraFields = input.extraFields.mapIndexed { i, old ->
                                                if (i == idx) old.copy(value = next) else old
                                            }
                                        )
                                    }
                                },
                                label = {
                                    Text(text = if (isSecret) strings.secretFieldLabel(field.name) else field.name)
                                },
                                visualTransformation = if (isSecret && !revealPassword) {
                                    PasswordVisualTransformation()
                                } else {
                                    VisualTransformation.None
                                }
                            )
                        }
                        ForestTextAction(
                            text = if (revealPassword) strings.hidePassword else strings.showPassword,
                            onClick = { revealPassword = !revealPassword }
                        )
                    } else {
                        Text(text = strings.keepBlankNote)
                        OutlinedTextField(
                            enabled = !busy,
                            value = input.url,
                            onValueChange = { if (it.length <= maxFieldChars) input = input.copy(url = it) },
                            label = { Text(text = strings.urlField) }
                        )
                        OutlinedTextField(
                            enabled = !busy,
                            value = input.username,
                            onValueChange = { if (it.length <= maxFieldChars) input = input.copy(username = it) },
                            label = { Text(text = strings.usernameField) }
                        )
                        OutlinedTextField(
                            enabled = !busy,
                            value = input.password,
                            onValueChange = { if (it.length <= maxFieldChars) input = input.copy(password = it) },
                            label = { Text(text = strings.passwordKeepBlankField) },
                            visualTransformation = if (revealPassword) VisualTransformation.None else PasswordVisualTransformation()
                        )
                        ForestTextAction(
                            text = if (revealPassword) strings.hidePassword else strings.showPassword,
                            onClick = { revealPassword = !revealPassword }
                        )
                        input.extraFields.forEachIndexed { idx, field ->
                            val maskedExtra = field.name.trim().equals("otpauth", ignoreCase = true) && !revealPassword
                            OutlinedTextField(
                                enabled = !busy,
                                value = field.value,
                                onValueChange = { next ->
                                    if (next.length <= maxFieldChars) {
                                        input = input.copy(
                                            extraFields = input.extraFields.mapIndexed { i, old ->
                                                if (i == idx) old.copy(value = next) else old
                                            }
                                        )
                                    }
                                },
                                label = { Text(text = field.name) },
                                visualTransformation = if (maskedExtra) PasswordVisualTransformation() else VisualTransformation.None
                            )
                        }
                    }
                    OutlinedTextField(
                        enabled = !busy,
                        value = input.tags,
                        onValueChange = { next ->
                            if (next.length <= PortableInputBounds.MAX_TAGS * (PortableInputBounds.MAX_TAG_CHARS + 1)) {
                                input = input.copy(tags = next)
                            }
                        },
                        singleLine = false,
                        label = { Text(text = strings.tagsField) }
                    )
                    if (thumbnailNames.isNotEmpty() || artworkPicker != null) {
                        val artworkSummary = input.thumbnail.ifEmpty {
                            if (editing) strings.keepCurrent else strings.automaticFromIssuer
                        }
                        Text(text = strings.artworkLine(artworkSummary))
                        ForestTextAction(
                            text = strings.chooseArtwork,
                            onClick = { pickingThumbnail = true }
                        )
                    }
                    if (EntryEditorActionPolicy.editActions(editing, busy) && onManageTags != null) {
                        ForestTextAction(
                            text = strings.manageTags,
                            onClick = {
                                if (EntryEditorActionPolicy.editActions(editing, busy)) {
                                    input = PortablePasswordEditDraft()
                                    revealPassword = false
                                    onManageTags()
                                }
                            }
                        )
                    }
                    if (EntryEditorActionPolicy.passwordDetails(editing, input.archiveMode, busy) && onViewDetails != null) {
                        ForestTextAction(
                            text = strings.viewDetails,
                            onClick = {
                                if (EntryEditorActionPolicy.passwordDetails(editing, input.archiveMode, busy)) {
                                    input = PortablePasswordEditDraft()
                                    revealPassword = false
                                    onViewDetails()
                                }
                            }
                        )
                    }
                    if (EntryEditorActionPolicy.archiveExport(editing, input.archiveMode, busy) && onExportArchive != null) {
                        ForestTextAction(
                            text = strings.exportArchive,
                            onClick = {
                                if (EntryEditorActionPolicy.archiveExport(editing, input.archiveMode, busy)) {
                                    input = PortablePasswordEditDraft()
                                    revealPassword = false
                                    onExportArchive()
                                }
                            }
                        )
                    }
                    if (EntryEditorActionPolicy.editActions(editing, busy) && onDelete != null) {
                        ForestTextAction(
                            text = strings.delete,
                            color = ForestPalette.warning,
                            onClick = {
                                if (EntryEditorActionPolicy.editActions(editing, busy)) {
                                    input = PortablePasswordEditDraft()
                                    revealPassword = false
                                    onDelete()
                                }
                            }
                        )
                    }
                    if (busy) Text(text = strings.saving)
                }
            }
        }
    )
    SharedArtworkThumbnailPicker(
        visible = pickingThumbnail && artworkPicker == null && thumbnailNames.isNotEmpty(),
        selected = input.thumbnail,
        catalogNames = thumbnailNames,
        unchangedLabel = if (editing) strings.keepCurrentArtwork else strings.automaticFromIssuer,
        artwork = artwork,
        initial = initial.thumbnail,
        keepOnBlank = editing,
        onSelect = { thumbnail ->
            input = input.copy(thumbnail = thumbnail)
            pickingThumbnail = false
        },
        onDismiss = { pickingThumbnail = false }
    )
}
