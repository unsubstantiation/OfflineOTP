package com.fairuniversal.offlineotp.ui.vault

import androidx.compose.runtime.Composable
import com.fairuniversal.offlineotp.ui.portable.EntryEditKind

/** Lazy portable request projections, not alternate render slots. Only the selected projection
 * is evaluated, so unrelated credentials/drafts are never loaded to choose an editor. Native
 * callbacks retain request identity, reveal, lifetime and persistence authority. No draft is saved
 * or remembered by this router; each leaf retains its existing inputKey/draft lifetime.
 */
class EntryEditPresentation(
    val kind: EntryEditKind,
    private val manual: () -> EntryEditorSurface.Manual? = { null },
    private val password: () -> EntryEditorSurface.Password? = { null },
    private val account: () -> EmailEditorSurface.Account? = { null },
    private val connections: () -> EmailEditorSurface.Connections? = { null },
    private val credentials: () -> EmailEditorSurface.Credentials? = { null }
) {
    sealed class Request {
        class Entry(val surface: EntryEditorSurface) : Request()
        class Email(val surface: EmailEditorSurface) : Request()
        final override fun toString(): String = "EntryEditRequest(redacted)"
    }

    fun request(): Request? = when (kind) {
        EntryEditKind.MANUAL -> manual()?.let { Request.Entry(it) }
        EntryEditKind.PASSWORD -> password()?.let { Request.Entry(it) }
        EntryEditKind.EMAIL_ACCOUNT -> account()?.let { Request.Email(it) }
        EntryEditKind.EMAIL_CONNECTIONS -> connections()?.let { Request.Email(it) }
        EntryEditKind.EMAIL_CREDENTIALS -> credentials()?.let { Request.Email(it) }
    }
    override fun toString(): String = "EntryEditPresentation(redacted)"
}

/** The shared owner chooses one typed editor request; hosts supply no composable rendering slots. */
@Composable
fun EntryEditPresentationContent(presentation: EntryEditPresentation) {
    when (val request = presentation.request()) {
        is EntryEditPresentation.Request.Entry -> EntryEditorSurfaceContent(request.surface)
        is EntryEditPresentation.Request.Email -> EmailEditorSurfaceContent(request.surface)
        null -> Unit // An expired/unavailable native request must not mount any editor or fallback.
    }
}
