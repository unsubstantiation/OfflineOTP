package com.fairuniversal.offlineotp.ui.vault

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.fairuniversal.offlineotp.ui.portable.PortableEntryDraft
import com.fairuniversal.offlineotp.ui.portable.PortablePasswordEditDraft
import com.fairuniversal.offlineotp.ui.portable.PortableEmailAccountDraft

enum class EntryCreationMode { MANUAL, PASSWORD, EMAIL }

/** Credential-free routing state. Epochs revoke callbacks from a form removed by a mode switch. */
class EntryCreationNavigation(
    initial: EntryCreationMode,
    private val editing: Boolean,
    private val passwordAvailable: Boolean,
    private val emailAvailable: Boolean
) {
    private fun available(mode: EntryCreationMode): Boolean = when (mode) {
        EntryCreationMode.MANUAL -> true
        EntryCreationMode.PASSWORD -> !editing && passwordAvailable
        EntryCreationMode.EMAIL -> !editing && emailAvailable
    }
    var mode by mutableStateOf(if (available(initial)) initial else EntryCreationMode.MANUAL)
        private set
    var epoch by mutableStateOf(0L)
        private set

    fun switchTo(next: EntryCreationMode, expectedEpoch: Long): Boolean {
        if (expectedEpoch != epoch || editing || !available(next) || next == mode) return false
        mode = next
        epoch++
        return true
    }
}

/** Common editor-family selection, switch lifetime and artwork-picker assembly.
 * Drafts remain inside the leaf forms and are cleared there before switching or submission.
 * Hosts supply only portable initial values, catalog data and guarded effect callbacks.
 */
@Composable
fun SharedEntryEditorDialog(
    inputKey: Any,
    error: String?,
    onSubmit: (PortableEntryDraft) -> Unit,
    onDismiss: () -> Unit,
    pickerStrings: SharedThumbnailPickerStrings = SharedThumbnailPickerStrings(),
    initial: PortableEntryDraft = PortableEntryDraft(),
    thumbnailNames: List<String> = emptyList(),
    editing: Boolean = false,
    initialCreationMode: EntryCreationMode = EntryCreationMode.MANUAL,
    artwork: VaultArtwork? = null,
    onPasswordSubmit: ((PortablePasswordEditDraft) -> Unit)? = null,
    onEmailSubmit: ((PortableEmailAccountDraft) -> Unit)? = null,
    onSwitchToUriImport: (() -> Unit)? = null,
    onModeChanged: (() -> Unit)? = null,
    submitNotice: String? = null,
    onShowQrCode: (() -> Unit)? = null,
    onShareKeystrokes: (() -> Unit)? = null,
    onManageTags: (() -> Unit)? = null,
    onViewDetails: (() -> Unit)? = null,
    onDelete: (() -> Unit)? = null
) {
    val navigation = remember(inputKey, editing, onPasswordSubmit != null, onEmailSubmit != null) {
        EntryCreationNavigation(initialCreationMode, editing, onPasswordSubmit != null, onEmailSubmit != null)
    }
    val mode = navigation.mode
    val switchEpoch = navigation.epoch
    fun switchMode(next: EntryCreationMode) {
        if (navigation.switchTo(next, switchEpoch)) onModeChanged?.invoke()
    }
    if (mode == EntryCreationMode.EMAIL && !editing && onEmailSubmit != null) {
        EntryEditorSurfaceContent(EntryEditorSurface.Email(
            inputKey = inputKey to switchEpoch,
            error = error,
            onSubmit = onEmailSubmit,
            onDismiss = onDismiss,
            submitNotice = submitNotice,
            artwork = artwork,
            thumbnailNames = thumbnailNames,
            onSwitchToManual = { switchMode(EntryCreationMode.MANUAL) },
            onSwitchToPassword = if (onPasswordSubmit != null) {
                { switchMode(EntryCreationMode.PASSWORD) }
            } else null,
            onSwitchToUriImport = onSwitchToUriImport,
            pickerStrings = pickerStrings
        ))
        return
    }
    if (mode == EntryCreationMode.PASSWORD && !editing && onPasswordSubmit != null) {
        EntryEditorSurfaceContent(EntryEditorSurface.Password(
            inputKey = inputKey to switchEpoch,
            initial = PortablePasswordEditDraft(),
            failed = error != null,
            errorText = error,
            editing = false,
            submitNotice = submitNotice,
            artwork = artwork,
            thumbnailNames = thumbnailNames,
            onSwitchToManual = { switchMode(EntryCreationMode.MANUAL) },
            onSwitchToEmail = if (onEmailSubmit != null) {
                { switchMode(EntryCreationMode.EMAIL) }
            } else null,
            onSwitchToUriImport = onSwitchToUriImport,
            onSubmit = onPasswordSubmit,
            onDismiss = onDismiss,
            pickerStrings = pickerStrings
        ))
        return
    }
    EntryEditorSurfaceContent(EntryEditorSurface.Manual(
        inputKey = inputKey to switchEpoch,
        initial = initial,
        editing = editing,
        error = error,
        submitNotice = submitNotice,
        thumbnailNames = thumbnailNames,
        artwork = artwork,
        onSwitchToPassword = if (!editing && onPasswordSubmit != null) {
            { switchMode(EntryCreationMode.PASSWORD) }
        } else null,
        onSwitchToEmail = if (!editing && onEmailSubmit != null) {
            { switchMode(EntryCreationMode.EMAIL) }
        } else null,
        onSwitchToUriImport = if (!editing) onSwitchToUriImport else null,
        onShowQrCode = onShowQrCode,
        onShareKeystrokes = onShareKeystrokes,
        onManageTags = if (editing) onManageTags else null,
        onViewDetails = if (editing) onViewDetails else null,
        onDelete = onDelete,
        onSubmit = onSubmit,
        onDismiss = onDismiss,
        pickerStrings = pickerStrings
    ))
}
