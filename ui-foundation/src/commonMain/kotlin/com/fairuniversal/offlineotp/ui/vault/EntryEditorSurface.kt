package com.fairuniversal.offlineotp.ui.vault

import androidx.compose.runtime.Composable
import com.fairuniversal.offlineotp.ui.portable.*

/** Ephemeral portable editor presentation, never serialized or logged as a draft. Native hosts
 * project data and guarded effects; the common owner chooses forms, switches and artwork UI.
 * Classes deliberately do not generate credential-bearing diagnostic strings.
 */
sealed interface EntryEditorSurface {
    val editing: Boolean
    val busy: Boolean
    val thumbnailNames: List<String>
    val artwork: VaultArtwork?
    val pickerStrings: SharedThumbnailPickerStrings
    val switchesEnabled: Boolean get() = EntryEditorActionPolicy.creationNavigation(editing, busy)
    val editActionsEnabled: Boolean get() = EntryEditorActionPolicy.editActions(editing, busy)
    val artworkAvailable: Boolean get() = thumbnailNames.isNotEmpty()
    val artworkCaption: String get() = if (editing) pickerStrings.keepCurrentArtwork
        else if (this is Email) strings.automatic else pickerStrings.automatic

    class Manual(
        val inputKey: Any,
        val initial: PortableEntryDraft,
        override val editing: Boolean,
        val error: String?,
        val onSubmit: (PortableEntryDraft) -> Unit,
        val onDismiss: () -> Unit,
        val onSwitchToPassword: (() -> Unit)? = null,
        val onSwitchToEmail: (() -> Unit)? = null,
        val onSwitchToUriImport: (() -> Unit)? = null,
        val submitNotice: String? = null,
        override val thumbnailNames: List<String> = emptyList(),
        override val artwork: VaultArtwork? = null,
        val onShowQrCode: (() -> Unit)? = null,
        val onShareKeystrokes: (() -> Unit)? = null,
        val onManageTags: (() -> Unit)? = null,
        val onViewDetails: (() -> Unit)? = null,
        val onDelete: (() -> Unit)? = null,
        override val busy: Boolean = false,
        val strings: SharedManualEntryStrings = SharedManualEntryStrings(),
        override val pickerStrings: SharedThumbnailPickerStrings = SharedThumbnailPickerStrings()
    ) : EntryEditorSurface

    class Password(
        val inputKey: Any,
        val initial: PortablePasswordEditDraft,
        val failed: Boolean,
        val onSubmit: (PortablePasswordEditDraft) -> Unit,
        val onDismiss: () -> Unit,
        override val editing: Boolean = true,
        val submitNotice: String? = null,
        val maxFieldChars: Int = PortableInputBounds.MAX_PASSWORD_FIELD_CHARS,
        val errorText: String? = null,
        override val thumbnailNames: List<String> = emptyList(),
        override val artwork: VaultArtwork? = null,
        val onSwitchToManual: (() -> Unit)? = null,
        val onSwitchToEmail: (() -> Unit)? = null,
        val onSwitchToUriImport: (() -> Unit)? = null,
        val onManageTags: (() -> Unit)? = null,
        val onViewDetails: (() -> Unit)? = null,
        val onExportArchive: (() -> Unit)? = null,
        val onDelete: (() -> Unit)? = null,
        override val busy: Boolean = false,
        val strings: SharedPasswordEntryStrings = SharedPasswordEntryStrings(),
        override val pickerStrings: SharedThumbnailPickerStrings = SharedThumbnailPickerStrings()
    ) : EntryEditorSurface

    class Email(
        val inputKey: Any,
        val error: String?,
        val onSubmit: (PortableEmailAccountDraft) -> Unit,
        val onDismiss: () -> Unit,
        val initial: PortableEmailAccountDraft = PortableEmailAccountDraft(),
        override val editing: Boolean = false,
        val showAuthFields: Boolean = true,
        val submitNotice: String? = null,
        val maxTextChars: Int = PortableInputBounds.MAX_TEXT_CHARS,
        val maxCredentialChars: Int = PortableInputBounds.MAX_EMAIL_CREDENTIAL_CHARS,
        override val thumbnailNames: List<String> = emptyList(),
        override val artwork: VaultArtwork? = null,
        val onSwitchToManual: (() -> Unit)? = null,
        val onSwitchToPassword: (() -> Unit)? = null,
        val onSwitchToUriImport: (() -> Unit)? = null,
        override val busy: Boolean = false,
        val strings: SharedEmailAccountStrings = SharedEmailAccountStrings(),
        override val pickerStrings: SharedThumbnailPickerStrings = SharedThumbnailPickerStrings()
    ) : EntryEditorSurface
}

/** One entry-family leaf dispatcher used by portable/Apple and JVM creation/edit adapters. */
@Composable
fun EntryEditorSurfaceContent(surface: EntryEditorSurface) {
    when (surface) {
        is EntryEditorSurface.Manual -> SharedManualEntryDialog(
            inputKey = surface.inputKey,
            initial = surface.initial,
            editing = surface.editing,
            error = surface.error,
            onSubmit = surface.onSubmit,
            onDismiss = surface.onDismiss,
            onSwitchToPassword = if (surface.switchesEnabled) surface.onSwitchToPassword else null,
            onSwitchToEmail = if (surface.switchesEnabled) surface.onSwitchToEmail else null,
            onSwitchToUriImport = if (surface.switchesEnabled) surface.onSwitchToUriImport else null,
            submitNotice = surface.submitNotice,
            thumbnailNames = surface.thumbnailNames,
            artwork = surface.artwork,
            onShowQrCode = if (surface.editActionsEnabled) surface.onShowQrCode else null,
            onShareKeystrokes = if (surface.editActionsEnabled) surface.onShareKeystrokes else null,
            onManageTags = if (surface.editActionsEnabled) surface.onManageTags else null,
            onViewDetails = if (EntryEditorActionPolicy.manualDetails(surface.editing, surface.initial.kind, surface.busy))
                surface.onViewDetails else null,
            onDelete = if (surface.editActionsEnabled) surface.onDelete else null,
            busy = surface.busy,
            strings = surface.strings,
            artworkPicker = if (!surface.artworkAvailable) null else { selected, onSelect, onCancel ->
                EntryEditorArtworkPicker(surface, selected, onSelect, onCancel)
            }
        )
        is EntryEditorSurface.Password -> SharedPasswordEntryDialog(
            inputKey = surface.inputKey,
            initial = surface.initial,
            failed = surface.failed,
            onSubmit = surface.onSubmit,
            onDismiss = surface.onDismiss,
            editing = surface.editing,
            submitNotice = surface.submitNotice,
            maxFieldChars = surface.maxFieldChars,
            errorText = surface.errorText,
            thumbnailNames = surface.thumbnailNames,
            artwork = surface.artwork,
            onSwitchToManual = if (surface.switchesEnabled) surface.onSwitchToManual else null,
            onSwitchToEmail = if (surface.switchesEnabled) surface.onSwitchToEmail else null,
            onSwitchToUriImport = if (surface.switchesEnabled) surface.onSwitchToUriImport else null,
            onManageTags = if (surface.editActionsEnabled) surface.onManageTags else null,
            onViewDetails = if (EntryEditorActionPolicy.passwordDetails(surface.editing, surface.initial.archiveMode, surface.busy))
                surface.onViewDetails else null,
            onExportArchive = if (EntryEditorActionPolicy.archiveExport(surface.editing, surface.initial.archiveMode, surface.busy))
                surface.onExportArchive else null,
            onDelete = if (surface.editActionsEnabled) surface.onDelete else null,
            busy = surface.busy,
            strings = surface.strings,
            artworkPicker = if (!surface.artworkAvailable) null else { selected, onSelect, onCancel ->
                EntryEditorArtworkPicker(surface, selected, onSelect, onCancel)
            }
        )
        is EntryEditorSurface.Email -> SharedEmailAccountDialog(
            inputKey = surface.inputKey,
            error = surface.error,
            onSubmit = surface.onSubmit,
            onDismiss = surface.onDismiss,
            initial = surface.initial,
            editing = surface.editing,
            showAuthFields = surface.showAuthFields,
            submitNotice = surface.submitNotice,
            maxTextChars = surface.maxTextChars,
            maxCredentialChars = surface.maxCredentialChars,
            thumbnailNames = surface.thumbnailNames,
            artwork = surface.artwork,
            onSwitchToManual = if (surface.switchesEnabled) surface.onSwitchToManual else null,
            onSwitchToPassword = if (surface.switchesEnabled) surface.onSwitchToPassword else null,
            onSwitchToUriImport = if (surface.switchesEnabled) surface.onSwitchToUriImport else null,
            busy = surface.busy,
            strings = surface.strings,
            artworkPicker = if (!surface.artworkAvailable) null else { selected, onSelect, onCancel ->
                EntryEditorArtworkPicker(surface, selected, onSelect, onCancel)
            }
        )
    }
}

/** Shared embedded picker assembly; no platform-specific modal or native picker alternative. */
@Composable
private fun EntryEditorArtworkPicker(surface: EntryEditorSurface, selected: String,
                                     onSelect: (String) -> Unit, onCancel: () -> Unit) {
    SharedThumbnailPickerContent(
        selected = selected, catalogNames = surface.thumbnailNames, artwork = surface.artwork,
        unchangedLabel = surface.artworkCaption, onSelect = onSelect, onCancel = onCancel,
        strings = surface.pickerStrings)
}
