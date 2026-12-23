package com.fairuniversal.offlineotp.ui.vault

import androidx.compose.runtime.Composable
import com.fairuniversal.offlineotp.Database.Entry
import com.fairuniversal.offlineotp.domain.ThumbnailCatalog
import com.fairuniversal.offlineotp.Utilities.TokenCalculator
import com.fairuniversal.offlineotp.ui.portable.PortableEntryDraft

/** JVM value/effect adapter for the common editor-family dispatcher. */
@Composable
fun ManualEntryDialog(
    inputKey: Any,
    error: String?,
    onSubmit: (ManualEntryInput) -> Unit,
    onDismiss: () -> Unit,
    pickerStrings: SharedThumbnailPickerStrings = SharedThumbnailPickerWording.of(),
    initial: ManualEntryInput = ManualEntryInput(),
    editing: Boolean = false,
    initialCreationMode: EntryCreationMode = EntryCreationMode.MANUAL,
    artwork: VaultArtwork? = null,
    onPasswordSubmit: ((PasswordEntryInput) -> Unit)? = null,
    onEmailSubmit: ((EmailEntryInput) -> Unit)? = null,
    onSwitchToUriImport: (() -> Unit)? = null,
    onModeChanged: (() -> Unit)? = null,
    submitNotice: String? = null,
    onShowQrCode: (() -> Unit)? = null,
    onShareKeystrokes: (() -> Unit)? = null,

    onViewDetails: (() -> Unit)? = null,
    onDelete: (() -> Unit)? = null
) {
    SharedEntryEditorDialog(
        inputKey = inputKey, error = error, onSubmit = { onSubmit(it.toModel()) }, onDismiss = onDismiss,
        pickerStrings = pickerStrings, initial = initial.toPortable(), thumbnailNames = ThumbnailCatalog.names,
        editing = editing, initialCreationMode = initialCreationMode, artwork = artwork,
        onPasswordSubmit = onPasswordSubmit?.let { submit -> { draft -> submit(draft.toEntryInput()) } },
        onEmailSubmit = onEmailSubmit?.let { submit -> { draft -> submit(draft.toEntryInput()) } },
        onSwitchToUriImport = onSwitchToUriImport, onModeChanged = onModeChanged,
        submitNotice = submitNotice, onShowQrCode = onShowQrCode, onShareKeystrokes = onShareKeystrokes,
         onViewDetails = onViewDetails, onDelete = onDelete
    )
}

private fun ManualEntryInput.toPortable(): PortableEntryDraft = PortableEntryDraft(
    kind = type.name,
    issuer = issuer,
    label = label,
    hiddenLabel = hiddenLabel,
    secret = if (type == Entry.OTPType.SSH_KEY) "" else secret,
    digits = digits,
    period = if (type == Entry.OTPType.HOTP) "30" else timing,
    counter = if (type == Entry.OTPType.HOTP) timing else "0",
    algorithm = algorithm.name,
    pin = pin,
    publicKey = publicKey,
    privateKey = if (type == Entry.OTPType.SSH_KEY) secret else "",
    sshHost = sshHost,
    sshPort = sshPort,
    sshUsername = sshUser,
    sshPassword = sshPassword,
    thumbnail = thumbnailName.orEmpty(),
    clearHiddenLabel = clearHiddenLabel,
    clearPin = clearPin,
    clearSshPassword = clearSshPassword
)

private fun PortableEntryDraft.toModel(): ManualEntryInput {
    val resolvedType = Entry.OTPType.values().firstOrNull { it.name == kind } ?: Entry.OTPType.TOTP
    val resolvedAlgorithm = TokenCalculator.HashAlgorithm.values().firstOrNull { it.name == algorithm }
        ?: TokenCalculator.HashAlgorithm.SHA1
    return ManualEntryInput(
        type = resolvedType,
        issuer = issuer,
        label = label,
        secret = if (resolvedType == Entry.OTPType.SSH_KEY) privateKey else secret,
        digits = digits,
        timing = if (resolvedType == Entry.OTPType.HOTP) counter else period,
        algorithm = resolvedAlgorithm,
        pin = pin,
        publicKey = publicKey,
        hiddenLabel = hiddenLabel,

        sshHost = sshHost,
        sshPort = sshPort,
        sshUser = sshUsername,
        sshPassword = sshPassword,
        thumbnailName = thumbnail.ifEmpty { null },
        clearPin = clearPin,
        clearSshPassword = clearSshPassword,
        clearHiddenLabel = clearHiddenLabel
    )
}

/** Pure edit projection; creation/navigation stays in the common creation owner. */
fun manualEditPresentation(
    inputKey: Any,
    initial: ManualEntryInput,
    error: String?,
    onSubmit: (ManualEntryInput) -> Unit,
    onDismiss: () -> Unit,
    artwork: VaultArtwork? = null,
    onShowQrCode: (() -> Unit)? = null,

    onViewDetails: (() -> Unit)? = null,
    onDelete: (() -> Unit)? = null,
    onShareKeystrokes: (() -> Unit)? = null,
    pickerStrings: SharedThumbnailPickerStrings = SharedThumbnailPickerWording.of()
): EntryEditorSurface.Manual = EntryEditorSurface.Manual(
    inputKey = inputKey, initial = initial.toPortable(), editing = true, error = error,
    onSubmit = { onSubmit(it.toModel()) }, onDismiss = onDismiss,
    thumbnailNames = ThumbnailCatalog.names, artwork = artwork,
    onShowQrCode = onShowQrCode, onShareKeystrokes = onShareKeystrokes, pickerStrings = pickerStrings,
    onViewDetails = onViewDetails, onDelete = onDelete
)
