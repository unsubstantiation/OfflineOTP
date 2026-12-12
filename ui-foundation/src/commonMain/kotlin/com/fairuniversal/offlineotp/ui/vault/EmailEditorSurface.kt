package com.fairuniversal.offlineotp.ui.vault

import androidx.compose.runtime.Composable
import com.fairuniversal.offlineotp.ui.portable.*

/** Typed imported-email presentation. A request holds portable values and guarded effects,
 * never engine/session handles. Ordinary classes avoid credential-bearing generated diagnostics.
 * Credential and connection forms must not seed stored or staged passwords into the UI.
 */
sealed interface EmailEditorSurface {
    class Account(
        val inputKey: Any,
        val initial: PortableEmailEditDraft,
        val thumbnailNames: List<String>,
        val error: String?,
        val onSubmit: (PortableEmailEditDraft) -> Unit,
        val onDismiss: () -> Unit,
        val artwork: VaultArtwork? = null,
        val onManageTags: (() -> Unit)? = null,
        val onViewDetails: (() -> Unit)? = null,
        val onDelete: (() -> Unit)? = null,
        val busy: Boolean = false,
        val strings: EmailDialogStrings = EmailDialogStrings(),
        val pickerStrings: SharedThumbnailPickerStrings = SharedThumbnailPickerStrings()
    ) : EmailEditorSurface {
        val artworkAvailable: Boolean get() = thumbnailNames.isNotEmpty()
    }

    class Connections(
        val inputKey: Any,
        initial: PortableEmailSettingsDraft,
        val failed: Boolean,
        val errorText: String? = null,
        val busy: Boolean = false,
        val strings: EmailDialogStrings = EmailDialogStrings(),
        val onSubmit: (PortableEmailSettingsDraft) -> Unit,
        val onDismiss: () -> Unit
    ) : EmailEditorSurface {
        val initial = initial.withoutSecrets()
    }

    class Credentials(
        val inputKey: Any,
        initial: PortableEmailPasswordDraft,
        val failed: Boolean,
        val errorText: String? = null,
        val busy: Boolean = false,
        val strings: EmailDialogStrings = EmailDialogStrings(),
        val onSubmit: (PortableEmailPasswordDraft) -> Unit,
        val onDismiss: () -> Unit
    ) : EmailEditorSurface {
        val initial = initial.withoutSecrets()
    }
}

/** One renderer for comprehensive account fields, connection settings and credential-only forms. */
@Composable
fun EmailEditorSurfaceContent(surface: EmailEditorSurface) {
    when (surface) {
        is EmailEditorSurface.Account -> SharedEmailEditDialog(
            inputKey = surface.inputKey,
            initial = surface.initial,
            thumbnailNames = surface.thumbnailNames,
            error = surface.error,
            onSubmit = surface.onSubmit,
            onDismiss = surface.onDismiss,
            artwork = surface.artwork,
            onManageTags = surface.onManageTags,
            onViewDetails = surface.onViewDetails,
            onDelete = surface.onDelete,
            busy = surface.busy,
            strings = surface.strings,
            artworkPicker = if (!surface.artworkAvailable) null else { selected, onSelect, onCancel ->
                SharedThumbnailPickerContent(
                    selected = selected, catalogNames = surface.thumbnailNames, artwork = surface.artwork,
                    unchangedLabel = surface.strings.keepCurrentArtwork,
                    onSelect = onSelect, onCancel = onCancel, strings = surface.pickerStrings)
            }
        )
        is EmailEditorSurface.Connections -> SharedEmailSettingsDialog(
            inputKey = surface.inputKey,
            initial = surface.initial,
            failed = surface.failed,
            errorText = surface.errorText,
            busy = surface.busy,
            strings = surface.strings,
            onSubmit = surface.onSubmit,
            onDismiss = surface.onDismiss
        )
        is EmailEditorSurface.Credentials -> SharedEmailPasswordDialog(
            inputKey = surface.inputKey,
            initial = surface.initial,
            failed = surface.failed,
            errorText = surface.errorText,
            busy = surface.busy,
            strings = surface.strings,
            onSubmit = surface.onSubmit,
            onDismiss = surface.onDismiss
        )
    }
}
