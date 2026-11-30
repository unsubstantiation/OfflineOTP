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
import com.fairuniversal.offlineotp.ui.portable.PortableEmailEditDraft
import com.fairuniversal.offlineotp.ui.portable.PortableEmailField
import com.fairuniversal.offlineotp.ui.portable.PortableInputBounds
import com.fairuniversal.offlineotp.ui.theme.ForestPalette

/**
 * Shared comprehensive multi-identity email editor across Android, Desktop and iOS.
 *
 * Exposes issuer, label, Hidden Label, newline-separated tags, artwork, every stored incoming
 * account field, and every stored SMTP identity field (`#1..#N`), including imported FairEmail
 * extensions. Credentials are never stored in UI restoration state (`rememberSaveable`).
 */
@Composable
fun SharedEmailEditDialog(
    inputKey: Any,
    initial: PortableEmailEditDraft,
    thumbnailNames: List<String>,
    error: String?,
    onSubmit: (PortableEmailEditDraft) -> Unit,
    onDismiss: () -> Unit,
    artwork: VaultArtwork? = null,
    artworkPicker: (@Composable (selected: String, onSelect: (String) -> Unit, onCancel: () -> Unit) -> Unit)? = null,
    onManageTags: (() -> Unit)? = null,
    onViewDetails: (() -> Unit)? = null,
    onDelete: (() -> Unit)? = null,
    busy: Boolean = false
) {
    var input by remember(inputKey) { mutableStateOf(initial) }
    var pickingThumbnail by remember(inputKey) { mutableStateOf(false) }
    val canChooseArtwork = artworkPicker != null || thumbnailNames.isNotEmpty()
    fun dismiss() {
        pickingThumbnail = false
        input = PortableEmailEditDraft()
        onDismiss()
    }
    AlertDialog(
        onDismissRequest = { dismiss() },
        title = { Text("Edit email entry") },
        text = {
            if (pickingThumbnail && artworkPicker != null) {
                artworkPicker(
                    input.thumbnail,
                    { chosen ->
                        if (!busy) input = input.copy(thumbnail = chosen.ifEmpty { initial.thumbnail })
                        pickingThumbnail = false
                    },
                    { pickingThumbnail = false }
                )
            } else Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(PortableInputBounds.EMAIL_EDIT_WARNING)
                SharedEmailEditText("Issuer", input.issuer, !busy) { if (!busy) input = input.copy(issuer = it) }
                SharedEmailEditText("Account", input.label, !busy) { if (!busy) input = input.copy(label = it) }
                SharedEmailEditText("Password", input.hiddenLabel, !busy) { if (!busy) input = input.copy(hiddenLabel = it) }
                SharedEmailEditText("Tags (one per line)", input.tags, !busy) { if (!busy) input = input.copy(tags = it) }
                if (canChooseArtwork) {
                    Text("Artwork: ${input.thumbnail.ifEmpty { "Keep current" }}")
                    ForestTextAction("Choose artwork", enabled = !busy, onClick = { pickingThumbnail = true })
                }
                SharedEmailRecordFields("Incoming account", input.account, !busy) {
                    if (!busy) input = input.copy(account = it)
                }
                input.identities.forEachIndexed { index, fields ->
                    SharedEmailRecordFields("SMTP identity #${index + 1}", fields, !busy) { updated ->
                        if (!busy) input = input.copy(
                            identities = input.identities.mapIndexed { i, old ->
                                if (i == index) updated else old
                            }
                        )
                    }
                }
                if (onManageTags != null) {
                    ForestTextAction(
                        text = "Manage tags",
                        enabled = !busy,
                        onClick = {
                            input = PortableEmailEditDraft()
                            onManageTags()
                        }
                    )
                }
                if (onViewDetails != null) {
                    ForestTextAction(
                        text = "View details",
                        enabled = !busy,
                        onClick = {
                            input = PortableEmailEditDraft()
                            onViewDetails()
                        }
                    )
                }
                if (onDelete != null) {
                    ForestTextAction(
                        text = "Delete",
                        enabled = !busy,
                        color = ForestPalette.warning,
                        onClick = {
                            input = PortableEmailEditDraft()
                            onDelete()
                        }
                    )
                }
                SharedStatusMessage(error)
            }
        },
        confirmButton = {
            ForestTextAction(if (busy) "Saving…" else "Save", enabled = !busy && !pickingThumbnail, onClick = {
                val submitted = input
                input = input.withoutSecrets()
                onSubmit(submitted)
            })
        },
        dismissButton = {
            ForestTextAction("Cancel", onClick = { dismiss() })
        }
    )
    if (pickingThumbnail && artworkPicker == null && thumbnailNames.isNotEmpty()) {
        SharedThumbnailPickerDialog(
            selected = input.thumbnail,
            catalogNames = thumbnailNames,
            unchangedLabel = "Keep current artwork",
            artwork = artwork,
            onSelect = { chosen ->
                if (!busy) input = input.copy(thumbnail = chosen.ifEmpty { initial.thumbnail })
                pickingThumbnail = false
            },
            onDismiss = { pickingThumbnail = false }
        )
    }
}

@Composable
private fun SharedEmailRecordFields(
    title: String,
    fields: List<PortableEmailField>,
    enabled: Boolean,
    change: (List<PortableEmailField>) -> Unit
) {
    Text(title)
    fields.forEachIndexed { index, field ->
        fun update(value: String) {
            change(PortableEmailField.updated(fields, index, value))
        }
        when {
            field.name == "encryption" -> EmailChoiceField("Encryption", field.value, EMAIL_ENCRYPTION_OPTIONS, enabled, ::update)
            field.name == "protocol" -> EmailChoiceField("Protocol", field.value, EMAIL_PROTOCOL_OPTIONS, enabled, ::update)
            field.kind == PortableEmailField.KIND_BOOLEAN -> EmailChoiceField(
                field.name,
                field.value,
                listOf("true" to "Yes", "false" to "No"),
                enabled,
                ::update
            )
            field.name == "password" -> {
                var show by remember { mutableStateOf(false) }
                if (show) {
                    SharedEmailEditText("Password / token", field.value, enabled, ::update)
                } else {
                    OutlinedTextField(
                        enabled = enabled,
                        value = field.value,
                        onValueChange = { if (it.length <= PortableInputBounds.MAX_EMAIL_BYTES) update(it) },
                        label = { Text("Password / token") },
                        visualTransformation = PasswordVisualTransformation()
                    )
                }
                ForestTextAction(
                    if (show) "Hide password" else "Show password",
                    enabled = enabled,
                    onClick = { show = !show }
                )
            }
            else -> SharedEmailEditText(field.name, field.value, enabled, ::update)
        }
    }
}

@Composable
private fun SharedEmailEditText(label: String, value: String, enabled: Boolean, change: (String) -> Unit) {
    OutlinedTextField(
        enabled = enabled,
        value = value,
        onValueChange = { if (it.length <= PortableInputBounds.MAX_EMAIL_BYTES) change(it) },
        label = { Text(label) }
    )
}
