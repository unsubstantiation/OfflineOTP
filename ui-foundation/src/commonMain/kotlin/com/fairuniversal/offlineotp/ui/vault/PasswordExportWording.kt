package com.fairuniversal.offlineotp.ui.vault

import com.fairuniversal.offlineotp.ui.portable.ComposeLocales

/** Locale-resolved wording for the browser-password export chooser. */
object PasswordExportWording {
    fun of(locale: String?): PasswordExportStrings {
        val d = PasswordExportStrings()
        fun t(key: String, fallback: String) = ComposeLocales.of(locale, key) ?: fallback
        return PasswordExportStrings(
            title = t("compose_password_export_title", d.title),
            note = t("compose_password_export_note", d.note),
            excludedLine = { records, archives ->
                val p = ComposeLocales.of(locale, "compose_password_export_excluded")
                if (p != null) p.replace("%1$d", records.toString()).replace("%2$d", archives.toString())
                else d.excludedLine(records, archives)
            },
            empty = t("compose_password_export_empty", d.empty),
            groupLabel = { number, browser, records ->
                val p = ComposeLocales.of(locale, "compose_password_export_group")
                if (p != null) p.replace("%1$d", number.toString()).replace("%2\$s", browser).replace("%3$d", records.toString())
                else d.groupLabel(number, browser, records)
            },
            cancel = t("compose_cancel", d.cancel)
        )
    }
}
