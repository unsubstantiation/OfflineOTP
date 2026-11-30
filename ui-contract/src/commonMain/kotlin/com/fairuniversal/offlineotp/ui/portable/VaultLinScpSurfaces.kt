package com.fairuniversal.offlineotp.ui.portable

/** Nonsecret candidate identity/projection. Indexes are operation-scoped, not persistence IDs. */
class PortableInterchangeCandidate(val index: Int, val kind: String, val label: String)

/** Complete shared LinSCP form definitions. Does not authorize exports or retain credential drafts. */
class VaultLinScpSurfaces {
    fun importScreen(candidates: List<PortableInterchangeCandidate>, selected: List<String>,
                     keySelected: Boolean, password: String, message: String): PortableSurfaceState {
        val rows = listOf(
            PortableRow("linScpPassword", "Backup password or base64 sessions.key", value = password, kind = PortableRow.KIND_SECURE),
            PortableRow("linScpKey", "Master key file", kind = PortableRow.KIND_INFO, detail = if (keySelected) "Key selected" else ""),
            PortableRow("linScpRead", "Read file")
        ) + candidates.map { candidate -> candidateRow(candidate, "linScpSelect", selected) }
        return PortableSurfaceState("linScpImport", "Import LinSCP Key/Sessions", listOf(PortableSection(
            "Choose keys and sessions. Select referenced keys too if the session needs them. Imports merge; existing entries are not replaced.", rows
        )), confirmLabel = "Import", showConfirm = candidates.isNotEmpty(), message = message)
    }

    fun exportScreen(candidates: List<PortableInterchangeCandidate>, selected: List<String>,
                     draft: Map<String, String>): PortableSurfaceState {
        val plain = draft["linScpPlain"] == "true"
        val rows = candidates.filter { it.kind == "SSH_KEY" || it.kind == "PASSWORD" }
            .map { candidateRow(it, "linScpExportSelect", selected) } + listOf(
                PortableRow("linScpPlain", "Export without a password (plain text)", kind = PortableRow.KIND_TOGGLE, checked = plain),
                PortableRow("info", "Warning: Exported secrets will be accessible by software on your device.", kind = PortableRow.KIND_INFO)
            ) + if (plain) emptyList() else listOf(
                PortableRow("linScpExportPassword", "Export password", value = draft["linScpExportPassword"].orEmpty(), kind = PortableRow.KIND_SECURE),
                PortableRow("linScpExportConfirm", "Confirm password", value = draft["linScpExportConfirm"].orEmpty(), kind = PortableRow.KIND_SECURE)
            )
        return PortableSurfaceState("linScpExport", "Export LinSCP Key/Sessions", listOf(PortableSection(
            "Choose keys and sessions. Select referenced keys too if the session needs them.", rows
        )), confirmLabel = "Export")
    }

    private fun candidateRow(candidate: PortableInterchangeCandidate, prefix: String, selected: List<String>) =
        PortableRow("$prefix:${candidate.index}", "[${if (candidate.kind == "SSH_KEY") "Key" else "Session"}] ${candidate.label}",
            kind = PortableRow.KIND_TOGGLE, checked = candidate.index.toString() in selected)
}
