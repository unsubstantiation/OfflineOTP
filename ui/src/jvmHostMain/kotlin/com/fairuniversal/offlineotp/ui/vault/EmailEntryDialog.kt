package com.fairuniversal.offlineotp.ui.vault

import androidx.compose.runtime.Composable
import com.fairuniversal.offlineotp.Utilities.EmailMaterial
import com.fairuniversal.offlineotp.Utilities.InputPolicy
import com.fairuniversal.offlineotp.Utilities.ThumbnailCatalog
import com.fairuniversal.offlineotp.ui.portable.PortableEmailAccountDraft

/** Thin `:ui` adapter mapping [EmailEntryInput] onto common [EntryEditorSurface.Email] in `:ui-foundation`. */
@Composable
fun EmailEntryDialog(
    inputKey: Any,
    error: String?,
    onSubmit: (EmailEntryInput) -> Unit,
    onDismiss: () -> Unit,
    pickerStrings: SharedThumbnailPickerStrings = SharedThumbnailPickerStrings(),
    submitNotice: String? = null,
    artwork: VaultArtwork? = null,
    onSwitchToManual: (() -> Unit)? = null,
    onSwitchToPassword: (() -> Unit)? = null,
    onSwitchToUriImport: (() -> Unit)? = null,
    strings: SharedEmailAccountStrings = SharedEmailAccountStrings()
) {
    EntryEditorSurfaceContent(EntryEditorSurface.Email(
        inputKey = inputKey,
        error = error,
        submitNotice = submitNotice,
        maxTextChars = InputPolicy.MAX_TEXT_CHARS,
        maxCredentialChars = EmailMaterial.MAX_CREDENTIAL_CHARS,
        thumbnailNames = ThumbnailCatalog.NAMES,
        artwork = artwork,
        onSwitchToManual = onSwitchToManual,
        onSwitchToPassword = onSwitchToPassword,
        onSwitchToUriImport = onSwitchToUriImport,
        onSubmit = { draft -> onSubmit(draft.toEntryInput()) },
        onDismiss = onDismiss,
        strings = strings,
        pickerStrings = pickerStrings
    ))
}

/** Lossless portable-to-engine conversion shared by direct and routed forms. */
internal fun PortableEmailAccountDraft.toEntryInput(): EmailEntryInput = EmailEntryInput(
    name = name,
    address = address,
    protocol = protocol,
    incomingHost = incomingHost,
    incomingPort = incomingPort,
    incomingEncryption = incomingEncryption,
    incomingAuth = incomingAuth,
    incomingUser = incomingUser,
    incomingPassword = incomingPassword,
    outgoingHost = outgoingHost,
    outgoingPort = outgoingPort,
    outgoingEncryption = outgoingEncryption,
    outgoingAuth = outgoingAuth,
    outgoingUser = outgoingUser,
    outgoingPassword = outgoingPassword,
    tags = tags,
    thumbnailName = thumbnail.ifEmpty { null }
)
