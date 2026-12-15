package com.fairuniversal.offlineotp.ui.vault

import com.fairuniversal.offlineotp.ui.portable.ComposeLocales

/** Locale-resolved wording for the archive-export chooser. */
object ArchiveExportWording {
    fun of(locale: String?): ArchiveExportStrings {
        val d = ArchiveExportStrings()
        fun t(key: String, fallback: String) = ComposeLocales.of(locale, key) ?: fallback
        return ArchiveExportStrings(
            title = t("compose_archive_export_title", d.title),
            note = t("compose_archive_export_note", d.note),
            empty = t("compose_archive_export_empty", d.empty),
            archiveLine = { index, label ->
                val p = ComposeLocales.of(locale, "compose_archive_export_line")
                if (p != null) p.replace("%1$d", index.toString()).replace("%2\$s", label)
                else d.archiveLine(index, label)
            },
            cancel = t("compose_cancel", d.cancel)
        )
    }
}
