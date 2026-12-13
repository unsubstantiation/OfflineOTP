package com.fairuniversal.offlineotp.ui.vault

import androidx.compose.runtime.Composable

/** One select/consent/progress/result presentation owner for plaintext export families.
 * Projections are typed values/effects, not host composable slots. Non-selection phases never
 * evaluate candidates. Native callbacks retain live request, session, file and write authority.
 */
class PlaintextExportPresentation(
    val notice: PlaintextExportNotice?,
    private val selection: () -> Selection?
) {
    sealed class Selection {
        class Credentials(val request: CredentialExportSelection) : Selection()
        class Archive(val request: TransferSurface.Archive) : Selection()
        class Password(val request: TransferSurface.Password) : Selection()
        final override fun toString(): String = "PlaintextExportSelection(redacted)"
    }
    fun selectedForm(): Selection? = if (notice == null) selection() else null
    override fun toString(): String = "PlaintextExportPresentation(redacted)"
}

@Composable
fun PlaintextExportPresentationContent(presentation: PlaintextExportPresentation) {
    val notice = presentation.notice
    if (notice != null) PlaintextExportNoticeContent(notice)
    else when (val selection = presentation.selectedForm()) {
        is PlaintextExportPresentation.Selection.Credentials -> CredentialExportSelectionContent(selection.request)
        is PlaintextExportPresentation.Selection.Archive -> TransferSurfaceContent(selection.request)
        is PlaintextExportPresentation.Selection.Password -> TransferSurfaceContent(selection.request)
        null -> Unit // An expired native selection never falls back to an unrelated export form.
    }
}
