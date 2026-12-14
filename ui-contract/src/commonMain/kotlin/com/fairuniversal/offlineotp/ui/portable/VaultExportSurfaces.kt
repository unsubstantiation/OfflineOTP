package com.fairuniversal.offlineotp.ui.portable

/**
 * The four export surfaces that were built in Swift: the preferences export and import prompts, the
 * plaintext browser-password export and the password-archive export.
 *
 * The counting, the file inspection and the naming stay with the host — it owns the store and the
 * file those numbers come from. What is here is the row set, the order, the words and which keys the
 * host's dispatch already answers.
 */
class VaultExportSurfaces {
    var strings: VaultExportStrings = VaultExportStrings()

    fun preferencesExport(): PortableSurfaceState {
        val text = strings
        return PortableSurfaceState("prefsExportConfirm", text.preferencesExportTitle, emptyList(),
            confirmLabel = text.preferencesExportAction, dismissLabel = text.cancel, showConfirm = true)
    }

    fun preferencesImport(summary: PortableExportSummary): PortableSurfaceState {
        val text = strings
        val rows = mutableListOf(PortableRow("info", text.preferencesNeverIncluded, kind = PortableRow.KIND_INFO))
        val error = when (summary.preferencesFailure) {
            null -> ""
            PreferencesImportFailure.INVALID -> text.preferencesUnreadable
            PreferencesImportFailure.WRONG_PLATFORM -> text.preferencesWrongPlatform(
                summary.preferencesSourcePlatform, summary.preferencesTargetPlatform)
        }
        if (summary.preferencesFailure == null) {
            rows += PortableRow("count", text.settingsCount, value = summary.preferencesApplied.toString(),
                kind = PortableRow.KIND_INFO)
            rows += PortableRow("skipped", text.skippedCount, value = summary.preferencesSkipped.toString(),
                kind = PortableRow.KIND_INFO)
        }
        return PortableSurfaceState("prefsConfirm", text.preferencesImportTitle,
            listOf(PortableSection(text.preferencesSection, rows)),
            confirmLabel = text.applyAction, dismissLabel = text.cancel, showConfirm = summary.preferencesFailure == null,
            message = error)
    }

    fun passwords(summary: PortableExportSummary): PortableSurfaceState {
        val text = strings
        val rows = mutableListOf(
            PortableRow("foreign", text.foreign, value = summary.foreignPasswords.toString(),
                kind = PortableRow.KIND_INFO),
            PortableRow("archives", text.archives, value = summary.archives.toString(),
                kind = PortableRow.KIND_INFO))
        summary.passwordGroups.forEachIndexed { index, group ->
            rows += PortableRow("pwGroup:$index", text.group(index + 1, group.dialect, group.records))
        }
        return PortableSurfaceState("passwordExport", text.passwordsTitle, listOf(PortableSection("", rows)),
            confirmLabel = text.exportAction, dismissLabel = text.cancel, showConfirm = false)
    }

    fun archives(summary: PortableExportSummary): PortableSurfaceState {
        val text = strings
        val rows = summary.archiveCandidates.map { candidate ->
            PortableRow("archiveExportSelect:${candidate.index}", candidate.name)
        }
        return PortableSurfaceState("archiveExport", text.archivesTitle, listOf(PortableSection("", rows)),
            confirmLabel = text.exportAction, dismissLabel = text.cancel, showConfirm = false)
    }
}
