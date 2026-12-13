package com.fairuniversal.offlineotp.ui.vault

import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import com.fairuniversal.offlineotp.ui.portable.PortableEmailAccountDraft
import com.fairuniversal.offlineotp.ui.portable.PortableInputBounds

/**
 * Shared ephemeral email account form across Desktop, Android and iOS.
 *
 * Uses no saveable state and performs no network account verification; password fields are cleared
 * from local Compose state before invoking [onSubmit] or [onDismiss].
 */
@Composable
fun SharedEmailAccountDialog(
    inputKey: Any,
    error: String?,
    onSubmit: (PortableEmailAccountDraft) -> Unit,
    onDismiss: () -> Unit,
    initial: PortableEmailAccountDraft = PortableEmailAccountDraft(),
    editing: Boolean = false,
    showAuthFields: Boolean = true,
    submitNotice: String? = null,
    maxTextChars: Int = PortableInputBounds.MAX_TEXT_CHARS,
    maxCredentialChars: Int = PortableInputBounds.MAX_EMAIL_CREDENTIAL_CHARS,
    thumbnailNames: List<String> = emptyList(),
    artwork: VaultArtwork? = null,
    artworkPicker: (@Composable (selected: String, onSelect: (String) -> Unit, onCancel: () -> Unit) -> Unit)? = null,
    onSwitchToManual: (() -> Unit)? = null,
    onSwitchToPassword: (() -> Unit)? = null,
    onSwitchToUriImport: (() -> Unit)? = null,
    busy: Boolean = false,
    strings: SharedEmailAccountStrings = SharedEmailAccountStrings()
) {
    var input by remember(inputKey) { mutableStateOf(initial) }
    var pickingThumbnail by remember(inputKey) { mutableStateOf(false) }
    fun clearState() {
        pickingThumbnail = false
        input = PortableEmailAccountDraft()
    }
    fun dismiss() {
        clearState()
        onDismiss()
    }
    SharedDialogFrame(
        title = if (editing) strings.editTitle else strings.addTitle,
        onDismiss = { dismiss() },
        confirmLabel = if (busy) strings.saving else strings.save,
        onConfirm = {
            secretFormSubmit(input, PortableEmailAccountDraft::withoutSecrets, { input = it }, onSubmit)
        },
        confirmEnabled = !busy && !pickingThumbnail,
        dismissLabel = strings.cancel,
        message = submitNotice,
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
                if (!editing) {
                    if (onSwitchToManual != null && EntryEditorActionPolicy.creationNavigation(editing, busy)) {
                        ForestTextAction(text = strings.switchManual, enabled = !busy, onClick = { if (EntryEditorActionPolicy.creationNavigation(editing, busy)) { clearState(); onSwitchToManual() } })
                    }
                    if (onSwitchToPassword != null && EntryEditorActionPolicy.creationNavigation(editing, busy)) {
                        ForestTextAction(text = strings.switchPassword, enabled = !busy, onClick = { if (EntryEditorActionPolicy.creationNavigation(editing, busy)) { clearState(); onSwitchToPassword() } })
                    }
                    if (onSwitchToUriImport != null && EntryEditorActionPolicy.creationNavigation(editing, busy)) {
                        ForestTextAction(text = strings.switchUriImport, enabled = !busy, onClick = { if (EntryEditorActionPolicy.creationNavigation(editing, busy)) { clearState(); onSwitchToUriImport() } })
                    }
                }
                Text(text = strings.warning)
                SharedEmailField(strings.nameField, input.name, enabled = !busy, limit = maxTextChars) {
                    input = input.copy(name = it)
                }
                SharedEmailField(strings.addressField, input.address, enabled = !busy, limit = maxTextChars) {
                    input = input.copy(address = it)
                }
                EmailChoiceField(strings.protocolField, input.protocol.toString(), EMAIL_PROTOCOL_OPTIONS, enabled = !busy,
                    line = strings.choiceLine, unknown = strings.unknownChoice) {
                    input = input.copy(protocol = it.toInt())
                }
                SharedEmailField(strings.incomingHost, input.incomingHost, enabled = !busy, limit = maxTextChars) {
                    input = input.copy(incomingHost = it)
                }
                SharedEmailField(strings.incomingPort, input.incomingPort, enabled = !busy, limit = 5) {
                    input = input.copy(incomingPort = it)
                }
                SharedEmailEncryption(strings, strings.sectionIncoming, input.incomingEncryption, !busy) {
                    input = input.copy(incomingEncryption = it)
                }
                if (showAuthFields) {
                    SharedEmailField(strings.incomingAuth, input.incomingAuth, enabled = !busy, limit = 10) {
                        input = input.copy(incomingAuth = it)
                    }
                }
                SharedEmailField(strings.incomingUser, input.incomingUser, enabled = !busy, limit = maxCredentialChars) {
                    input = input.copy(incomingUser = it)
                }
                SharedEmailField(if (editing) strings.incomingPasswordStored else strings.incomingPassword, input.incomingPassword, secret = true, enabled = !busy, limit = maxCredentialChars) {
                    input = input.copy(incomingPassword = it)
                }
                SharedEmailField(strings.outgoingHost, input.outgoingHost, enabled = !busy, limit = maxTextChars) {
                    input = input.copy(outgoingHost = it)
                }
                SharedEmailField(strings.outgoingPort, input.outgoingPort, enabled = !busy, limit = 5) {
                    input = input.copy(outgoingPort = it)
                }
                SharedEmailEncryption(strings, strings.sectionOutgoing, input.outgoingEncryption, !busy) {
                    input = input.copy(outgoingEncryption = it)
                }
                if (showAuthFields) {
                    SharedEmailField(strings.outgoingAuth, input.outgoingAuth, enabled = !busy, limit = 10) {
                        input = input.copy(outgoingAuth = it)
                    }
                }
                SharedEmailField(strings.outgoingUser, input.outgoingUser, enabled = !busy, limit = maxCredentialChars) {
                    input = input.copy(outgoingUser = it)
                }
                SharedEmailField(if (editing) strings.outgoingPasswordStored else strings.outgoingPassword, input.outgoingPassword, secret = true, enabled = !busy, limit = maxCredentialChars) {
                    input = input.copy(outgoingPassword = it)
                }
                SharedEmailField(
                    label = strings.tagsField,
                    value = input.tags,
                    enabled = !busy, limit = PortableInputBounds.MAX_TAGS * (PortableInputBounds.MAX_TAG_CHARS + 1),
                    multiline = true
                ) {
                    input = input.copy(tags = it)
                }
                if (thumbnailNames.isNotEmpty() || artworkPicker != null) {
                    val artworkSummary = input.thumbnail.ifEmpty {
                        if (editing) strings.keepCurrent else strings.automatic
                    }
                    Text(text = strings.artworkLine(artworkSummary))
                    ForestTextAction(text = strings.chooseArtwork, enabled = !busy, onClick = { pickingThumbnail = true })
                }
                SharedStatusMessage(error)
            }
        }
    )
    SharedArtworkThumbnailPicker(
        visible = pickingThumbnail && artworkPicker == null && thumbnailNames.isNotEmpty(),
        selected = input.thumbnail,
        catalogNames = thumbnailNames,
        unchangedLabel = if (editing) strings.keepCurrentArtwork else strings.automatic,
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

@Composable
private fun SharedEmailEncryption(strings: SharedEmailAccountStrings, section: String, selected: Int,
                                 enabled: Boolean, change: (Int) -> Unit) {
    EmailChoiceField(strings.encryptionLine(section), selected.toString(),
        emailEncryptionOptions(strings.noneUnencrypted), enabled = enabled,
        line = strings.choiceLine, unknown = strings.unknownChoice) {
        change(it.toInt())
    }
}

@Composable
private fun SharedEmailField(
    label: String,
    value: String,
    secret: Boolean = false,
    limit: Int = PortableInputBounds.MAX_TEXT_CHARS,
    multiline: Boolean = false,
    enabled: Boolean = true,
    change: (String) -> Unit
) {
    OutlinedTextField(
        enabled = enabled,
        value = value,
        onValueChange = { if (it.length <= limit) change(it) },
        singleLine = !multiline,
        label = { Text(text = label) },
        visualTransformation = if (secret) PasswordVisualTransformation() else VisualTransformation.None
    )
}
