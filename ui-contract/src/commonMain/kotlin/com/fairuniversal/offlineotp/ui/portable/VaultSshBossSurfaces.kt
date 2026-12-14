package com.fairuniversal.offlineotp.ui.portable

/** Nonsecret candidate identity/projection. Indexes are operation-scoped, not persistence IDs. */
class PortableInterchangeCandidate(val index: Int, val kind: String, val label: String)

/** Complete shared SSHBoss form definitions. Does not authorize exports or retain credential drafts. */
class VaultSshBossSurfaces {
    /**
     * Every word this screen shows. A host assigns its own [VaultSshBossStrings] to translate the forms;
     * the default is the English they have always produced.
     */
    var strings: VaultSshBossStrings = VaultSshBossStrings()

    fun importScreen(candidates: List<PortableInterchangeCandidate>, selected: List<String>,
                     keySelected: Boolean, password: String, message: String): PortableSurfaceState {
        val text = strings
        val rows = listOf(
            PortableRow("sshBossPassword", text.password, value = password, kind = PortableRow.KIND_SECURE),
            PortableRow("sshBossKey", text.masterKey, kind = PortableRow.KIND_INFO, checked = keySelected,
                detail = if (keySelected) text.keySelected else ""),
            PortableRow("sshBossRead", text.readFile)
        ) + candidates.map { candidate -> candidateRow(candidate, "sshBossSelect", selected) }
        return PortableSurfaceState("sshBossImport", text.importTitle, listOf(PortableSection(
            text.importIntro, rows
        )), confirmLabel = text.importConfirm, showConfirm = candidates.isNotEmpty(), message = message)
    }

    fun exportScreen(candidates: List<PortableInterchangeCandidate>, selected: List<String>,
                     draft: Map<String, String>): PortableSurfaceState {
        val text = strings
        val plain = draft["sshBossPlain"] == "true"
        val rows = candidates.filter { it.kind == "SSH_KEY" || it.kind == "PASSWORD" }
            .map { candidateRow(it, "sshBossExportSelect", selected) } + listOf(
                PortableRow("sshBossPlain", text.plain, kind = PortableRow.KIND_TOGGLE, checked = plain),
                PortableRow("info", text.plainWarning, kind = PortableRow.KIND_INFO)
            ) + if (plain) emptyList() else listOf(
                PortableRow("sshBossExportPassword", text.exportPassword, value = draft["sshBossExportPassword"].orEmpty(), kind = PortableRow.KIND_SECURE),
                PortableRow("sshBossExportConfirm", text.exportConfirmPassword, value = draft["sshBossExportConfirm"].orEmpty(), kind = PortableRow.KIND_SECURE)
            )
        return PortableSurfaceState("sshBossExport", text.exportTitle, listOf(PortableSection(
            text.exportIntro, rows
        )), confirmLabel = text.exportConfirm)
    }

    private fun candidateRow(candidate: PortableInterchangeCandidate, prefix: String, selected: List<String>) =
        PortableRow("$prefix:${candidate.index}", SshBossCandidatePresentation.label(candidate.kind, "", candidate.label, strings),
            kind = PortableRow.KIND_TOGGLE, checked = candidate.index.toString() in selected)
}
