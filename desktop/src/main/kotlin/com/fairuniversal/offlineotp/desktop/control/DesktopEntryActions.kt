package com.fairuniversal.offlineotp.desktop.control

import com.fairuniversal.offlineotp.Database.Entry
import com.fairuniversal.offlineotp.Utilities.EntryMetadataDetails
import com.fairuniversal.offlineotp.Utilities.SshBossCredentials
import com.fairuniversal.offlineotp.Utilities.ThumbnailCatalog
import com.fairuniversal.offlineotp.domain.CounterAdvance
import com.fairuniversal.offlineotp.desktop.qr.QrCodeImage
import com.fairuniversal.offlineotp.ui.portable.PortableEntryActionKind as Surface
import com.fairuniversal.offlineotp.ui.portable.VaultSentences

/**
 * Headless entry sub-dialog owner for the desktop Compose client (QR code display from Edit,
 * HOTP counter editor, artwork selection, and OTP/SSH/password metadata details),
 * enforcing live session and reveal checks before disclosing secrets or persisting mutations.
 */
class DesktopEntryActions(
    private val state: DesktopVaultState,
    private val persist: (ArrayList<Entry>) -> Boolean,
    private val changed: () -> Unit
) {

    class Request internal constructor(
        val entryId: Long,
        val surface: Surface,
        val title: String = "",
        val qrMatrix: QrCodeImage.Matrix? = null,
        val selectedThumbnail: String = ThumbnailCatalog.DEFAULT_NAME,
        val initialCounter: String = "0",
        val detailsText: String? = null
    )

    var pending: Request? = null
        private set
    private var closed = false

    private fun permitsModal(action: String, entry: Entry, revealed: Boolean, hasQr: Boolean = false): Boolean =
        com.fairuniversal.offlineotp.ui.portable.EntryModalPresentation.plan(action,
            state.entries().indexOf(entry).toLong(), entry.getType().name, revealed, hasQr, false,
            !closed && !state.isLocked, false) != null

    /** Opens the scannable `otpauth://` QR dialog for a revealed OTP entry (from Edit). */
    fun openQr(entryId: Long, revealed: Boolean, active: () -> Boolean): Boolean {
        if (closed || state.isLocked || !revealed || !active()) return false
        val entry = liveEntry(entryId) ?: return false
        val payload = QrCodeImage.payloadFor(entry) ?: return false
        if (!permitsModal("qr", entry, revealed, true)) return false
        val matrix = runCatching { QrCodeImage.matrixFor(payload) }.getOrNull() ?: return false
        pending = Request(
            entryId = entryId,
            surface = Surface.QR,
            title = title(Surface.QR, entry),
            qrMatrix = matrix
        )
        changed()
        return true
    }

    /** Opens the HOTP counter dialog directly (e.g. from long-clicking `Step`). */
    fun openCounter(entryId: Long, revealed: Boolean, active: () -> Boolean): Boolean {
        if (closed || state.isLocked || !revealed || !active()) return false
        val entry = liveEntry(entryId) ?: return false
        if (!permitsModal("counter", entry, revealed)) return false
        pending = Request(
            entryId = entryId,
            surface = Surface.COUNTER,
            title = title(Surface.COUNTER, entry),
            initialCounter = entry.getCounter().toString()
        )
        changed()
        return true
    }

    /** Opens formatted password column/connection details for a revealed password entry. */
    fun openPasswordDetails(entryId: Long, revealed: Boolean, active: () -> Boolean): Boolean {
        if (closed || state.isLocked || !revealed || !active()) return false
        val entry = liveEntry(entryId) ?: return false
        if (!permitsModal("details", entry, revealed)) return false
        if (!entry.isPassword()) return false
        val details = runCatching {
            SshBossCredentials.formatPasswordDetails(entry.getPasswordFields())
        }.getOrNull()?.takeIf { it.isNotBlank() } ?: return false
        pending = Request(
            entryId = entryId,
            surface = Surface.PASSWORD_DETAILS,
            title = title(Surface.PASSWORD_DETAILS, entry),
            detailsText = details
        )
        changed()
        return true
    }

    /** Opens non-secret metadata details for a revealed OTP or SSH-key entry. */
    fun openEntryDetails(entryId: Long, revealed: Boolean, active: () -> Boolean): Boolean {
        if (closed || state.isLocked || !revealed || !active()) return false
        val entry = liveEntry(entryId) ?: return false
        if (!permitsModal("details", entry, revealed)) return false
        val details = EntryMetadataDetails.format(entry) ?: return false
        pending = Request(
            entryId = entryId,
            surface = Surface.ENTRY_DETAILS,
            title = title(Surface.ENTRY_DETAILS, entry),
            detailsText = details
        )
        changed()
        return true
    }

    /** Opens the artwork picker for [entryId]. */
    fun openThumbnail(entryId: Long, active: () -> Boolean): Boolean {
        if (closed || state.isLocked || !active()) return false
        val entry = liveEntry(entryId) ?: return false
        if (!permitsModal("thumbnail", entry, false)) return false
        pending = Request(
            entryId = entryId,
            surface = Surface.THUMBNAIL,
            title = title(Surface.THUMBNAIL, entry),
            selectedThumbnail = entry.getThumbnailName()
        )
        changed()
        return true
    }

    fun submitThumbnail(request: Request, chosen: String?, active: () -> Boolean): Boolean {
        if (!current(request) || request.surface != Surface.THUMBNAIL || !active()) return false
        val resolved = chosen ?: ThumbnailCatalog.DEFAULT_NAME
        val ok = state.setThumbnail(request.entryId, resolved, persist)
        dismiss(request)
        return ok
    }

    fun submitCounter(request: Request, counterText: String, revealed: Boolean, active: () -> Boolean): Boolean {
        if (!current(request) || request.surface != Surface.COUNTER || !revealed || !active()) return false
        val parsed = counterText.trim().toLongOrNull() ?: return false
        if (!CounterAdvance.isValidValue(parsed)) return false
        val ok = state.setCounter(request.entryId, parsed, persist)
        dismiss(request)
        return ok
    }

    fun dismiss(request: Request) {
        if (pending !== request) return
        pending = null
        changed()
    }

    fun close() {
        closed = true
        pending = null
    }

    private fun current(request: Request): Boolean =
        !closed && !state.isLocked && pending === request

    private fun liveEntry(id: Long): Entry? =
        state.entries().firstOrNull { it.getListId() == id }

    private fun title(surface: Surface, entry: Entry): String =
        com.fairuniversal.offlineotp.ui.portable.EntryModalPresentation.title(surface,
            entry.getIssuer().ifBlank { entry.getLabel() }, VaultSentences.operations)

    companion object {
        /**
         * Whether [text] may be saved as an HOTP counter: [CounterAdvance.isValidText], the same
         * function the phone asks. This used to be a second copy of the rule with its own trimming
         * and ceiling.
         */
        fun isValidCounter(text: String): Boolean = CounterAdvance.isValidText(text)

    }
}
