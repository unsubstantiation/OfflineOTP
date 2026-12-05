package com.fairuniversal.offlineotp.ui.portable

/** Nonsecret candidate identity/projection. Indexes are operation-scoped, not persistence IDs. */
class PortableInterchangeCandidate(val index: Int, val kind: String, val label: String)

/** Complete shared LinSCP form definitions. Does not authorize exports or retain credential drafts. */
class VaultLinScpSurfaces {
    /**
     * Every word this screen shows. A host assigns its own [VaultLinScpStrings] to translate the forms;
     * the default is the English they have always produced.
     */
    var strings: VaultLinScpStrings = VaultLinScpStrings()

    fun importScreen(candidates: List<PortableInterchangeCandidate>, selected: List<String>,
                     keySelected: Boolean, password: String, message: String): PortableSurfaceState {
        val text = strings
        val rows = listOf(
            PortableRow("linScpPassword", text.password, value = password, kind = PortableRow.KIND_SECURE),
            PortableRow("linScpKey", text.masterKey, kind = PortableRow.KIND_INFO,
                detail = if (keySelected) text.keySelected else ""),
            PortableRow("linScpRead", text.readFile)
        ) + candidates.map { candidate -> candidateRow(candidate, "linScpSelect", selected) }
        return PortableSurfaceState("linScpImport", text.importTitle, listOf(PortableSection(
            text.importIntro, rows
        )), confirmLabel = text.importConfirm, showConfirm = candidates.isNotEmpty(), message = message)
    }

    fun exportScreen(candidates: List<PortableInterchangeCandidate>, selected: List<String>,
                     draft: Map<String, String>): PortableSurfaceState {
        val text = strings
        val plain = draft["linScpPlain"] == "true"
        val rows = candidates.filter { it.kind == "SSH_KEY" || it.kind == "PASSWORD" }
            .map { candidateRow(it, "linScpExportSelect", selected) } + listOf(
                PortableRow("linScpPlain", text.plain, kind = PortableRow.KIND_TOGGLE, checked = plain),
                PortableRow("info", text.plainWarning, kind = PortableRow.KIND_INFO)
            ) + if (plain) emptyList() else listOf(
                PortableRow("linScpExportPassword", text.exportPassword, value = draft["linScpExportPassword"].orEmpty(), kind = PortableRow.KIND_SECURE),
                PortableRow("linScpExportConfirm", text.exportConfirmPassword, value = draft["linScpExportConfirm"].orEmpty(), kind = PortableRow.KIND_SECURE)
            )
        return PortableSurfaceState("linScpExport", text.exportTitle, listOf(PortableSection(
            text.exportIntro, rows
        )), confirmLabel = text.exportConfirm)
    }

    private fun candidateRow(candidate: PortableInterchangeCandidate, prefix: String, selected: List<String>) =
        PortableRow("$prefix:${candidate.index}", strings.candidateLabel(candidate.kind, candidate.label),
            kind = PortableRow.KIND_TOGGLE, checked = candidate.index.toString() in selected)
}
