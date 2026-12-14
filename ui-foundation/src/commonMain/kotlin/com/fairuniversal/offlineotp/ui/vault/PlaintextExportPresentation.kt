package com.fairuniversal.offlineotp.ui.vault

import androidx.compose.runtime.Composable

/** One select/consent/progress/result presentation owner for plaintext export families.
 * Projections are typed values/effects, not host composable slots. Non-selection phases never
 * evaluate candidates. Native callbacks retain live request, session, file and write authority.
 */
class PlaintextExportPresentation private constructor(
    val notice: PlaintextExportNotice?,
    private val selection: () -> Selection?
) {
    constructor(
        phase: com.fairuniversal.offlineotp.ui.portable.PlaintextExportPhase,
        kind: PlaintextExportKind,
        onExport: () -> Unit,
        onDismiss: () -> Unit,
        count: Int = 0,
        selectedPosition: Int = 1,
        allAccounts: Boolean = false,
        strings: PlaintextExportNoticeStrings = PlaintextExportNoticeStrings(),
        selection: () -> Selection?
    ) : this(noticeFor(phase, kind, onExport, onDismiss, count, selectedPosition, allAccounts, strings), selection)

    companion object {
        fun defaultConsentSurface(consent: com.fairuniversal.offlineotp.ui.portable.PlaintextExportConsent?): com.fairuniversal.offlineotp.ui.portable.PortableSurfaceState =
            consentSurface(consent)

        fun consentSurface(consent: com.fairuniversal.offlineotp.ui.portable.PlaintextExportConsent?,
                           strings: PlaintextExportNoticeStrings = PlaintextExportNoticeStrings()): com.fairuniversal.offlineotp.ui.portable.PortableSurfaceState {
            if (consent == null) return com.fairuniversal.offlineotp.ui.portable.PortableSurfaceState(
                key = com.fairuniversal.offlineotp.ui.portable.VaultSurfaceKeys.PLAINTEXT_EXPORT_CONFIRM,
                title = "", sections = emptyList(), showConfirm = false)
            val notice = checkNotNull(noticeFor(consent.phase, consent.kind, {}, {}, consent.count,
                consent.selectedPosition, consent.allAccounts, strings))
            return com.fairuniversal.offlineotp.ui.portable.PortableSurfaceState(
                key = com.fairuniversal.offlineotp.ui.portable.VaultSurfaceKeys.PLAINTEXT_EXPORT_CONFIRM,
                title = strings.title(notice.kind), sections = emptyList(), message = strings.message(notice),
                confirmLabel = if (notice.phase == PlaintextExportPhase.CONFIRM) strings.exportSecrets else strings.close,
                dismissLabel = strings.cancel)
        }

        private fun noticeFor(phase: com.fairuniversal.offlineotp.ui.portable.PlaintextExportPhase,
                              kind: PlaintextExportKind, onExport: () -> Unit, onDismiss: () -> Unit,
                              count: Int, position: Int, all: Boolean, strings: PlaintextExportNoticeStrings): PlaintextExportNotice? {
            val noticePhase = when (phase) {
                com.fairuniversal.offlineotp.ui.portable.PlaintextExportPhase.SELECT -> return null
                com.fairuniversal.offlineotp.ui.portable.PlaintextExportPhase.CONFIRM -> PlaintextExportPhase.CONFIRM
                com.fairuniversal.offlineotp.ui.portable.PlaintextExportPhase.WRITING -> PlaintextExportPhase.WRITING
                com.fairuniversal.offlineotp.ui.portable.PlaintextExportPhase.SAVED -> PlaintextExportPhase.SAVED
                com.fairuniversal.offlineotp.ui.portable.PlaintextExportPhase.EXISTS -> PlaintextExportPhase.EXISTS
                com.fairuniversal.offlineotp.ui.portable.PlaintextExportPhase.FAILED -> PlaintextExportPhase.FAILED
            }
            return PlaintextExportNotice(kind, noticePhase, onExport, onDismiss, count, position, all, strings)
        }
    }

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
