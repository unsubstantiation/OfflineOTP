package com.fairuniversal.offlineotp.ui.vault

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import com.fairuniversal.offlineotp.ui.portable.PortableEntryDraft
import com.fairuniversal.offlineotp.ui.portable.PortableInputBounds
import com.fairuniversal.offlineotp.ui.theme.ForestPalette
import com.fairuniversal.offlineotp.ui.vault.ForestText
import com.fairuniversal.offlineotp.ui.vault.ForestTextField

private val PORTABLE_HASH_ALGORITHMS = listOf("SHA1", "SHA256", "SHA512")

/**
 * Shared Compose form for adding/editing OTP, Note, and SSH-key entries across Android, Desktop and iOS.
 *
 * Secrets stay inside composition only and are scrubbed from local state before [onSubmit] or
 * [onDismiss] runs.
 */
@Composable
fun SharedManualEntryDialog(
    inputKey: Any,
    initial: PortableEntryDraft,
    editing: Boolean,
    error: String?,
    onSubmit: (PortableEntryDraft) -> Unit,
    onDismiss: () -> Unit,
    onSwitchToPassword: (() -> Unit)? = null,
    onSwitchToEmail: (() -> Unit)? = null,
    submitNotice: String? = null,
    thumbnailNames: List<String> = emptyList(),
    artwork: VaultArtwork? = null,
    artworkPicker: (@Composable (selected: String, onSelect: (String) -> Unit, onCancel: () -> Unit) -> Unit)? = null,
    onShowQrCode: (() -> Unit)? = null,
    onShareKeystrokes: (() -> Unit)? = null,

    onViewDetails: (() -> Unit)? = null,
    onDelete: (() -> Unit)? = null,
    busy: Boolean = false,
    strings: SharedManualEntryStrings = SharedManualEntryStrings()
) {
    var input by remember(inputKey) { mutableStateOf(initial) }
    var pickingThumbnail by remember(inputKey) { mutableStateOf(false) }
    val canChooseArtwork = artworkPicker != null || thumbnailNames.isNotEmpty()
    val unchangedArtworkLabel = if (editing) strings.keepCurrentArtwork else strings.automaticFromIssuer
    fun dismiss() {
        pickingThumbnail = false
        input = PortableEntryDraft()
        onDismiss()
    }
    SharedDialogFrame(
        title = if (editing) strings.editTitle else strings.addTitle,
        onDismiss = { dismiss() },
        confirmLabel = if (busy) strings.saving else strings.save,
        onConfirm = {
            secretFormSubmit(input, PortableEntryDraft::withoutSecrets, { input = it }, onSubmit)
        },
        confirmEnabled = !busy && !pickingThumbnail,
        dismissLabel = strings.cancel,
        message = error ?: submitNotice,
        content = {
            if (pickingThumbnail && artworkPicker != null) {
                artworkPicker(
                    input.thumbnail,
                    { chosen -> input = input.copy(thumbnail = chosen); pickingThumbnail = false },
                    { pickingThumbnail = false }
                )
            } else Column {
                ForestText(text = strings.typeLine(if (input.kind == "SSH_KEY") strings.keysKind else input.kind))
                if (editing) {
                    ForestText(text = strings.editingNote)
                }
                if (!editing) {
                    // OTPs are added by QR codes only, so the add form carries no type picker: the
                    // entry type is whatever the QR payload declares. The family-switch rows below
                    // stay available either way. A category-specific add (notes, SSH keys) opens
                    // that category's own form.
                    if (onSwitchToPassword != null && EntryEditorActionPolicy.creationNavigation(editing, busy)) {
                        ForestTextAction(text = strings.switchToPassword, onClick = {
                            if (EntryEditorActionPolicy.creationNavigation(editing, busy)) {
                                input = PortableEntryDraft()
                                onSwitchToPassword()
                            }
                        })
                    }
                    if (onSwitchToEmail != null && EntryEditorActionPolicy.creationNavigation(editing, busy)) {
                        ForestTextAction(text = strings.switchToEmail, onClick = {
                            if (EntryEditorActionPolicy.creationNavigation(editing, busy)) {
                                input = PortableEntryDraft()
                                onSwitchToEmail()
                            }
                        })
                    }
                }
                // A note holds a name and a subtitle in the same two stored fields every other kind
                // labels as issuer and account; only the wording differs, never the value.
                val note = input.kind == "NOTE"
                EntryInputField(if (note) strings.nameField else strings.issuerField,
                    input.issuer, limit = PortableInputBounds.MAX_TEXT_CHARS) {
                    input = input.copy(issuer = it)
                }
                EntryInputField(if (note) strings.subtitleField else strings.accountField,
                    input.label, limit = PortableInputBounds.MAX_TEXT_CHARS) {
                    input = input.copy(label = it)
                }
                if (canChooseArtwork) {
                    val artworkSummary = input.thumbnail.ifEmpty {
                        if (editing) strings.keepCurrent else strings.automaticFromIssuer
                    }
                    ForestText(text = strings.artworkLine(artworkSummary))
                    ForestTextAction(text = strings.chooseArtwork, onClick = { pickingThumbnail = true })
                }
                val ssh = input.kind == "SSH_KEY"
                EntryInputField(
                    label = if (note) strings.hiddenNoteField else if (ssh) {
                        if (editing) strings.newPrivateKeyField else strings.privateKeyField
                    } else strings.secretField,
                    value = if (ssh) input.privateKey else input.secret,
                    masked = !note && (!editing || ssh),
                    multiline = note || ssh,
                    limit = if (note) PortableInputBounds.MAX_NOTE_CHARACTERS else PortableInputBounds.MAX_URI_CHARS
                ) { next ->
                    input = if (ssh) input.copy(privateKey = next) else input.copy(secret = next)
                }
                if (input.kind == "TOTP" || input.kind == "HOTP" || (editing && input.kind == "STEAM")) {
                    EntryInputField(strings.digitsField, input.digits, limit = 2) {
                        input = input.copy(digits = it)
                    }
                    if (input.kind == "HOTP") {
                        EntryInputField(strings.counterField, input.counter, limit = 20) {
                            input = input.copy(counter = it)
                        }
                    } else {
                        EntryInputField(strings.periodField, input.period, limit = 20) {
                            input = input.copy(period = it)
                        }
                    }
                    if (input.kind == "TOTP" || input.kind == "HOTP") {
                        ForestText(text = strings.algorithmLine(input.algorithm))
                        for (algorithm in PORTABLE_HASH_ALGORITHMS) {
                            ForestTextAction(
                                text = algorithm,
                                enabled = input.algorithm != algorithm,
                                onClick = { input = input.copy(algorithm = algorithm) }
                            )
                        }
                    }
                }
                if (input.kind == "MOTP") {
                    ForestText(text = strings.motpNote)
                }
                if (!note && !ssh) {
                    if (editing) {
                        ForestTextAction(
                            text = if (input.clearHiddenLabel) strings.undoRemovePassword else strings.removePassword,
                            onClick = { input = input.copy(hiddenLabel = "", clearHiddenLabel = !input.clearHiddenLabel) }
                        )
                    }
                    if (!input.clearHiddenLabel) EntryInputField(
                        strings.passwordField, input.hiddenLabel, masked = !editing, limit = PortableInputBounds.MAX_TEXT_CHARS
                    ) {
                        input = input.copy(hiddenLabel = it)
                    }
                }
                if (input.kind == "MOTP") {
                    if (editing) {
                        ForestTextAction(
                            text = if (input.clearPin) strings.undoRemovePin else strings.removePin,
                            onClick = { input = input.copy(pin = "", clearPin = !input.clearPin) }
                        )
                    }
                    if (!input.clearPin) EntryInputField(
                        strings.pinField, input.pin, masked = !editing, limit = PortableInputBounds.MAX_PIN_CHARS
                    ) {
                        input = input.copy(pin = it)
                    }
                }
                if (ssh) {
                    EntryInputField(strings.publicKeyField, input.publicKey, multiline = true) {
                        input = input.copy(publicKey = it)
                    }
                    EntryInputField(strings.sshHostField, input.sshHost, limit = PortableInputBounds.MAX_TEXT_CHARS) {
                        input = input.copy(sshHost = it)
                    }
                    EntryInputField(strings.sshPortField, input.sshPort, limit = 5) {
                        input = input.copy(sshPort = it)
                    }
                    EntryInputField(strings.sshUsernameField, input.sshUsername, limit = PortableInputBounds.MAX_TEXT_CHARS) {
                        input = input.copy(sshUsername = it)
                    }
                    if (editing) {
                        ForestTextAction(
                            text = if (input.clearSshPassword) strings.undoRemoveSshPassword else strings.removeSshPassword,
                            onClick = { input = input.copy(sshPassword = "", clearSshPassword = !input.clearSshPassword) }
                        )
                    }
                    if (!input.clearSshPassword) EntryInputField(
                        if (editing) strings.newSshPasswordField else strings.sshPasswordField,
                        input.sshPassword, masked = true, limit = PortableInputBounds.MAX_TEXT_CHARS
                    ) {
                        input = input.copy(sshPassword = it)
                    }
                }
                if (EntryEditorActionPolicy.editActions(editing, busy)) {

                    onShowQrCode?.let { showQr ->
                        ForestTextAction(text = strings.showQrCode, onClick = { if (EntryEditorActionPolicy.editActions(editing, busy)) showQr() })
                    }
                    onShareKeystrokes?.let { shareKeys ->
                        ForestTextAction(text = strings.shareKeystrokes, onClick = { if (EntryEditorActionPolicy.editActions(editing, busy)) shareKeys() })
                    }
                    onViewDetails?.takeIf { EntryEditorActionPolicy.manualDetails(editing, input.kind, busy) }?.let { viewDetails ->
                        ForestTextAction(text = strings.viewDetails, onClick = {
                            if (EntryEditorActionPolicy.manualDetails(editing, input.kind, busy)) viewDetails()
                        })
                    }
                    onDelete?.let { deleteEntry ->
                        ForestTextAction(
                            text = strings.delete,
                            color = ForestPalette.warning,
                            onClick = {
                                if (EntryEditorActionPolicy.editActions(editing, busy)) {
                                    input = PortableEntryDraft()
                                    deleteEntry()
                                }
                            }
                        )
                    }
                }
            }
        }
    )
    SharedArtworkThumbnailPicker(
        visible = pickingThumbnail && artworkPicker == null && thumbnailNames.isNotEmpty(),
        selected = input.thumbnail,
        catalogNames = thumbnailNames,
        unchangedLabel = unchangedArtworkLabel,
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
private fun EntryInputField(
    label: String,
    value: String,
    masked: Boolean = false,
    multiline: Boolean = false,
    limit: Int = PortableInputBounds.MAX_URI_CHARS,
    change: (String) -> Unit
) {
    ForestTextField(
        value = value,
        onValueChange = { if (it.length <= limit) change(it) },
        singleLine = !multiline,
        label = { ForestText(text = label) },
        visualTransformation = if (masked) PasswordVisualTransformation() else VisualTransformation.None
    )
}
