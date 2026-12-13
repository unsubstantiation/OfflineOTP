package com.fairuniversal.offlineotp.ui.vault

import androidx.compose.runtime.Composable
import com.fairuniversal.offlineotp.Utilities.BrowserPasswordCsv
import com.fairuniversal.offlineotp.Utilities.ThumbnailCatalog
import com.fairuniversal.offlineotp.ui.portable.PortablePasswordEditDraft

/** Thin `:ui` adapter mapping [PasswordEntryInput] onto common [EntryEditorSurface.Password] in `:ui-foundation`. */
@Composable
fun PasswordEntryDialog(
    inputKey: Any,
    initial: PasswordEntryInput,
    failed: Boolean,
    onSubmit: (PasswordEntryInput) -> Unit,
    onDismiss: () -> Unit,
    pickerStrings: SharedThumbnailPickerStrings = SharedThumbnailPickerStrings(),
    editing: Boolean = true,
    errorText: String? = null,
    submitNotice: String? = null,
    artwork: VaultArtwork? = null,
    onSwitchToManual: (() -> Unit)? = null,
    onSwitchToEmail: (() -> Unit)? = null,
    onSwitchToUriImport: (() -> Unit)? = null,
    onManageTags: (() -> Unit)? = null,
    onViewDetails: (() -> Unit)? = null,
    onExportArchive: (() -> Unit)? = null,
    onDelete: (() -> Unit)? = null
) {
    EntryEditorSurfaceContent(passwordEntryPresentation(
        inputKey = inputKey,
        initial = initial,
        failed = failed,
        onSubmit = onSubmit,
        onDismiss = onDismiss,
        pickerStrings = pickerStrings,
        editing = editing,
        errorText = errorText,
        submitNotice = submitNotice,
        artwork = artwork,
        onSwitchToManual = onSwitchToManual,
        onSwitchToEmail = onSwitchToEmail,
        onSwitchToUriImport = onSwitchToUriImport,
        onManageTags = onManageTags,
        onViewDetails = onViewDetails,
        onExportArchive = onExportArchive,
        onDelete = onDelete
    ))
}

/** Lossless portable-to-engine conversion shared by direct and routed forms. */
internal fun PortablePasswordEditDraft.toEntryInput(): PasswordEntryInput = PasswordEntryInput(
    url = url,
    username = username,
    password = password,
    issuer = issuer,
    label = label,
    tags = tags,
    thumbnail = thumbnail.ifEmpty { null },
    extraFields = extraFields,
    customColumnsMode = customColumnsMode,
    archiveMode = archiveMode,
    archiveSizeBytes = archiveSizeBytes,
    note = note
)

/** Pure JVM value/effect projection; common code selects whether this request is needed. */
fun passwordEntryPresentation(
    inputKey: Any,
    initial: PasswordEntryInput,
    failed: Boolean,
    onSubmit: (PasswordEntryInput) -> Unit,
    onDismiss: () -> Unit,
    pickerStrings: SharedThumbnailPickerStrings = SharedThumbnailPickerStrings(),
    editing: Boolean = true,
    errorText: String? = null,
    submitNotice: String? = null,
    artwork: VaultArtwork? = null,
    onSwitchToManual: (() -> Unit)? = null,
    onSwitchToEmail: (() -> Unit)? = null,
    onSwitchToUriImport: (() -> Unit)? = null,
    onManageTags: (() -> Unit)? = null,
    onViewDetails: (() -> Unit)? = null,
    onExportArchive: (() -> Unit)? = null,
    onDelete: (() -> Unit)? = null
): EntryEditorSurface.Password {
    return EntryEditorSurface.Password(
        inputKey = inputKey,
        initial = PortablePasswordEditDraft(
            url = initial.url,
            username = initial.username,
            password = initial.password,
            issuer = initial.issuer,
            label = initial.label,
            tags = initial.tags.orEmpty(),
            thumbnail = initial.thumbnail.orEmpty(),
            extraFields = initial.extraFields.orEmpty(),
            customColumnsMode = initial.customColumnsMode,
            archiveMode = initial.archiveMode,
            archiveSizeBytes = initial.archiveSizeBytes,
            note = initial.note
        ),
        failed = failed,
        editing = editing,
        submitNotice = submitNotice,
        maxFieldChars = BrowserPasswordCsv.MAX_FIELD_CHARS,
        errorText = errorText,
        thumbnailNames = ThumbnailCatalog.NAMES,
        artwork = artwork,
        onSwitchToManual = onSwitchToManual,
        onSwitchToEmail = onSwitchToEmail,
        onSwitchToUriImport = onSwitchToUriImport,
        onManageTags = onManageTags,
        onViewDetails = onViewDetails,
        onExportArchive = onExportArchive,
        onDelete = onDelete,
        onSubmit = { draft -> onSubmit(draft.toEntryInput()) },
        onDismiss = onDismiss,
        pickerStrings = pickerStrings
    )
}
