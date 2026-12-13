package com.fairuniversal.offlineotp.ui.vault

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.ImageBitmap
import com.fairuniversal.offlineotp.ui.portable.PortableInputBounds
import com.fairuniversal.offlineotp.ui.portable.PortableEntryActionKind

/** Ephemeral entry-action presentation. Native callbacks retain entry/reveal/session authority.
 * Requests are presentation-thread confined, never saved, serialized or used as engine records.
 */
sealed class EntryActionSurface(private val onDismiss: () -> Unit) {
    protected var active = true
    fun dismiss() { if (active) { active = false; onDismiss() } }
    final override fun toString(): String = "EntryActionSurface(redacted)"

    class Pin(
        val entryId: Long, val title: String, val inputLabel: String,
        val confirmLabel: String, val dismissLabel: String, maxLength: Int,
        private val onSubmit: (String) -> Unit, onDismiss: () -> Unit,
        val initialValue: String = "", val error: String? = null,
        val inputKey: Any = entryId, val busy: Boolean = false,
        val strings: SharedProgressStrings = SharedProgressStrings()
    ) : EntryActionSurface(onDismiss) {
        val maxLength = maxLength.coerceIn(1, PortableInputBounds.MAX_TAG_CHARS)
        fun submit(value: String) {
            if (active && !busy && value.isNotEmpty() && value.length <= maxLength) onSubmit(value)
        }
    }

    /** Also used for bounded numeric preferences; the effect host supplies its model validator. */
    class Number(
        val inputKey: Any, val initialCounter: String, val title: String, val inputLabel: String,
        val confirmLabel: String, val dismissLabel: String,
        private val isValid: (String) -> Boolean, private val onSubmit: (String) -> Unit,
        onDismiss: () -> Unit, val busy: Boolean = false, val error: String? = null,
        val strings: SharedProgressStrings = SharedProgressStrings()
    ) : EntryActionSurface(onDismiss) {
        fun valid(value: String): Boolean = value.length <= 20 && isValid(value)
        fun submit(value: String) { if (active && !busy && valid(value)) onSubmit(value) }
    }

    class Tags(
        val inputKey: Any, initialStates: Map<String, Boolean>,
        private val onTagCreated: (String) -> Unit,
        private val onSelectionConfirmed: (Map<String, Boolean>) -> Unit,
        onDismiss: () -> Unit, val title: String = "Tags", val newTagLabel: String = "New tag",
        val addTagLabel: String = "Add tag", val confirmLabel: String = "OK", val dismissLabel: String = "Cancel",
        maxTagChars: Int = PortableInputBounds.MAX_TAG_CHARS, tagCounts: Map<String, Int> = emptyMap(),
        val errorText: String? = null, val dismissOnConfirm: Boolean = true, val busy: Boolean = false
    ) : EntryActionSurface(onDismiss) {
        val initialStates = initialStates.toMap()
        val tagCounts = tagCounts.toMap()
        val maxTagChars = maxTagChars.coerceIn(1, PortableInputBounds.MAX_TAG_CHARS)
        private fun validNewTag(tag: String): Boolean = tag.isNotBlank() && tag == tag.trim() && tag.length <= maxTagChars
        fun create(tag: String) { if (active && !busy && validNewTag(tag)) onTagCreated(tag) }
        fun submit(states: Map<String, Boolean>) {
            if (!active || busy || states.keys.any { it !in initialStates && !validNewTag(it) }) return
            // Keep legacy stored tags intact; the native metadata writer decides whether it can save them.
            onSelectionConfirmed(states.toMap())
        }
    }

    class Artwork(
        val title: String? = null, val selected: String = "", catalogNames: List<String>,
        val unchangedLabel: String? = null, private val onSelect: (String) -> Unit,
        onDismiss: () -> Unit, val dismissLabel: String? = null, val artwork: VaultArtwork? = null,
        val busy: Boolean = false, val message: String = "",
        val iconContent: (@Composable (String) -> Unit)? = null,
        val strings: SharedThumbnailPickerStrings = SharedThumbnailPickerStrings()
    ) : EntryActionSurface(onDismiss) {
        val catalogNames = catalogNames.distinct()
        fun select(name: String) {
            if (active && !busy && (name.isEmpty() || name in catalogNames)) onSelect(name)
        }
    }

    class Details(
        val title: String, val body: String, val confirmLabel: String, onDismiss: () -> Unit,
        actions: List<String> = emptyList(), private val onAction: ((Int) -> Unit)? = null,
        val busy: Boolean = false
    ) : EntryActionSurface(onDismiss) {
        val actions = actions.toList()
        val actionsAvailable: Boolean get() = active && !busy && onAction != null
        fun select(index: Int) { if (actionsAvailable && index in actions.indices) onAction?.invoke(index) }
    }

    class QrBitmap(val title: String, val qrBitmap: ImageBitmap, val confirmLabel: String,
                   onDismiss: () -> Unit) : EntryActionSurface(onDismiss)

    class QrMatrix(val title: String, val matrixSize: Int, val matrixBits: String,
                   val confirmLabel: String, onDismiss: () -> Unit,
                   val unavailableMessage: String = "") : EntryActionSurface(onDismiss) {
        // Bound before multiplication/iteration; do not let malformed host metadata overflow Int.
        val valid: Boolean get() = matrixSize in 1..1024 && matrixBits.length <= 1024 * 1024 &&
            matrixBits.length.toLong() >= matrixSize.toLong() * matrixSize && matrixBits.all { it == '0' || it == '1' }
    }
}

/** Sole standalone entry-action leaf selector and callback assembly point. */
@Composable
fun EntryActionSurfaceContent(surface: EntryActionSurface) {
    when (surface) {
        is EntryActionSurface.Pin -> SharedEntryPinDialog(
            entryId = surface.entryId, inputKey = surface.inputKey, title = surface.title,
            inputLabel = surface.inputLabel, confirmLabel = surface.confirmLabel, dismissLabel = surface.dismissLabel,
            maxLength = surface.maxLength, initialValue = surface.initialValue, error = surface.error,
            busy = surface.busy, strings = surface.strings, onSubmit = surface::submit, onDismiss = surface::dismiss)
        is EntryActionSurface.Number -> EntryCounterDialog(
            inputKey = surface.inputKey, initialCounter = surface.initialCounter, title = surface.title,
            inputLabel = surface.inputLabel, confirmLabel = surface.confirmLabel, dismissLabel = surface.dismissLabel,
            busy = surface.busy, error = surface.error, strings = surface.strings,
            isValid = surface::valid, onSubmit = surface::submit, onDismiss = surface::dismiss)
        is EntryActionSurface.Tags -> TagsDialog(
            inputKey = surface.inputKey, initialStates = surface.initialStates, tagCounts = surface.tagCounts,
            title = surface.title, newTagLabel = surface.newTagLabel, addTagLabel = surface.addTagLabel,
            confirmLabel = surface.confirmLabel, dismissLabel = surface.dismissLabel, maxTagChars = surface.maxTagChars,
            errorText = surface.errorText, dismissOnConfirm = surface.dismissOnConfirm, busy = surface.busy,
            onTagCreated = surface::create, onSelectionConfirmed = surface::submit, onDismiss = surface::dismiss)
        is EntryActionSurface.Artwork -> SharedThumbnailPickerDialog(
            title = surface.title, selected = surface.selected, catalogNames = surface.catalogNames,
            unchangedLabel = surface.unchangedLabel, dismissLabel = surface.dismissLabel, artwork = surface.artwork,
            busy = surface.busy, message = surface.message, iconContent = surface.iconContent, strings = surface.strings,
            onSelect = surface::select, onDismiss = surface::dismiss)
        is EntryActionSurface.Details -> EntryDetailsDialog(
            title = surface.title, body = surface.body, confirmLabel = surface.confirmLabel,
            actions = surface.actions, onAction = if (surface.actionsAvailable) surface::select else null,
            onDismiss = surface::dismiss)
        is EntryActionSurface.QrBitmap -> QrCodeDialog(title = surface.title, qrBitmap = surface.qrBitmap,
            confirmLabel = surface.confirmLabel, onDismiss = surface::dismiss)
        is EntryActionSurface.QrMatrix -> if (surface.valid) {
            QrCodeDialog(title = surface.title, matrixSize = surface.matrixSize, matrixBits = surface.matrixBits,
                confirmLabel = surface.confirmLabel, onDismiss = surface::dismiss)
        } else {
            EntryDetailsDialog(title = surface.title, body = surface.unavailableMessage,
                confirmLabel = surface.confirmLabel, onDismiss = surface::dismiss)
        }
    }
}

/** Common entry-tool selection. Adapters supply an operation, portable values and guarded effects,
 * not a platform-local switch choosing dialogs. Secrets must already be filtered by the host's
 * current reveal authority before entering these values.
 */
class EntryActionPresentation(
    val kind: PortableEntryActionKind,
    val inputKey: Any,
    private val title: String,
    private val onDismiss: () -> Unit,
    private val onTags: (Map<String, Boolean>) -> Unit,
    private val onArtwork: (String?) -> Unit,
    private val onCounter: (String) -> Unit,
    private val isCounterValid: (String) -> Boolean,
    private val matrixSize: Int = 0,
    private val matrixBits: String = "",
    tagStates: Map<String, Boolean> = emptyMap(),
    tagCounts: Map<String, Int> = emptyMap(),
    private val selectedThumbnail: String = "",
    private val initialCounter: String = "0",
    private val detailsText: String? = null,
    catalogNames: List<String> = emptyList(),
    private val artwork: VaultArtwork? = null,
    private val unchangedLabel: String? = null,
    private val closeLabel: String = "Close",
    private val saveLabel: String = "Save",
    private val cancelLabel: String = "Cancel",
    private val counterLabel: String = "Counter"
) {
    private val tagStates = tagStates.toMap()
    private val tagCounts = tagCounts.toMap()
    private val catalogNames = catalogNames.toList()
    fun request(): EntryActionSurface? = when (kind) {
        PortableEntryActionKind.QR ->
            EntryActionSurface.QrMatrix(title, matrixSize, matrixBits, closeLabel, onDismiss).takeIf { it.valid }
        PortableEntryActionKind.TAGS -> EntryActionSurface.Tags(
            inputKey, tagStates, {}, onTags, onDismiss, title = title, tagCounts = tagCounts)
        PortableEntryActionKind.THUMBNAIL -> EntryActionSurface.Artwork(
            title = title, selected = selectedThumbnail, catalogNames = catalogNames, artwork = artwork,
            unchangedLabel = unchangedLabel, onSelect = { onArtwork(it.ifEmpty { null }) }, onDismiss = onDismiss)
        PortableEntryActionKind.COUNTER -> EntryActionSurface.Number(
            inputKey, initialCounter, title, counterLabel, saveLabel, cancelLabel, isCounterValid, onCounter, onDismiss)
        PortableEntryActionKind.PASSWORD_DETAILS,
        PortableEntryActionKind.ENTRY_DETAILS -> detailsText?.let {
            EntryActionSurface.Details(title, it, closeLabel, onDismiss)
        }
    }
    fun dismissUnavailable() = onDismiss()
    override fun toString(): String = "EntryActionPresentation(redacted)"
}

@Composable
fun EntryActionPresentationContent(presentation: EntryActionPresentation) {
    val request = presentation.request()
    if (request != null) EntryActionSurfaceContent(request)
    else androidx.compose.runtime.LaunchedEffect(presentation.inputKey) { presentation.dismissUnavailable() }
}
