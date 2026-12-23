package com.fairuniversal.offlineotp.ui.vault

import com.fairuniversal.offlineotp.Utilities.EmailFieldInput
import com.fairuniversal.offlineotp.domain.ThumbnailCatalog
import com.fairuniversal.offlineotp.ui.portable.PortableEmailEditDraft
import com.fairuniversal.offlineotp.ui.portable.PortableEmailField
import com.fairuniversal.offlineotp.Utilities.EmailEditInput

private fun EmailFieldInput.toPortable(): PortableEmailField = PortableEmailField(
    name = name,
    value = value,
    kind = kind.name
)

private fun PortableEmailField.toModel(): EmailFieldInput = EmailFieldInput(
    name = name,
    value = value,
    kind = EmailFieldInput.Kind.values().firstOrNull { it.name == kind } ?: EmailFieldInput.Kind.TEXT
)

internal fun EmailEditInput.toPortable(): PortableEmailEditDraft = PortableEmailEditDraft(
    issuer = issuer,
    label = label,
    hiddenLabel = hiddenLabel,
    thumbnail = thumbnail,
    account = account.map { it.toPortable() },
    identities = identities.map { list -> list.map { it.toPortable() } }
)

internal fun PortableEmailEditDraft.toModel(): EmailEditInput = EmailEditInput(
    issuer = issuer,
    label = label,
    hiddenLabel = hiddenLabel,

    thumbnail = thumbnail,
    account = account.map { it.toModel() },
    identities = identities.map { list -> list.map { it.toModel() } }
)

/** Pure JVM value/effect projection; common code selects whether this request is needed. */
fun emailEditPresentation(
    inputKey: Any,
    initial: EmailEditInput,
    error: String?,
    onSubmit: (EmailEditInput) -> Unit,
    onDismiss: () -> Unit,
    pickerStrings: SharedThumbnailPickerStrings = SharedThumbnailPickerWording.of(),
    artwork: VaultArtwork? = null,

    onViewDetails: (() -> Unit)? = null,
    onDelete: (() -> Unit)? = null,
    strings: EmailDialogStrings = EmailDialogWording.of()
): EmailEditorSurface.Account {
    return EmailEditorSurface.Account(
        inputKey = inputKey,
        initial = initial.toPortable(),
        thumbnailNames = ThumbnailCatalog.names,
        artwork = artwork,
        pickerStrings = pickerStrings,
        error = error,
        onSubmit = { draft -> onSubmit(draft.toModel()) },
        onDismiss = onDismiss,

        onViewDetails = onViewDetails,
        onDelete = onDelete,
        strings = strings
    )
}
