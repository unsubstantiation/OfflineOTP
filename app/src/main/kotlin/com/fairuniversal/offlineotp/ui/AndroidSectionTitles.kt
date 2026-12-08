package com.fairuniversal.offlineotp.ui

import android.content.Context
import com.fairuniversal.offlineotp.R
import com.fairuniversal.offlineotp.ui.portable.VaultSurfaceCatalogue

/**
 * The Android words for one section of a shared secondary page.
 *
 * The sections themselves are the page body's (`VaultPageBody`): which ones a page draws, and in
 * what order, is the contract's decision. This is only the `when` that turns a section constant into
 * a localized heading. Settings and backups draw sections of the same catalogue, so both read their
 * headings here instead of keeping a `when` each — a section that gains a heading gains it on both
 * pages, and a section without one fails `test_page_section_titles.py` rather than rendering blank.
 */
object AndroidSectionTitles {

    /** The localized heading for [section], or "" for a section this build has no words for. */
    fun of(context: Context, section: String): String = when (section) {
        VaultSurfaceCatalogue.SECURITY -> context.getString(R.string.settings_category_title_security)
        VaultSurfaceCatalogue.VAULT -> context.getString(R.string.settings_category_title_vault)
        VaultSurfaceCatalogue.HARDWARE -> context.getString(R.string.hardware_title)
        VaultSurfaceCatalogue.PREFERENCES -> context.getString(R.string.settings_category_title_preferences)
        VaultSurfaceCatalogue.APPEARANCE -> context.getString(R.string.settings_category_title_ui)
        VaultSurfaceCatalogue.BACKUP_POLICY -> context.getString(R.string.settings_category_title_backup)
        VaultSurfaceCatalogue.SPECIAL -> context.getString(R.string.about_title_special_features)
        // The encrypted-backup rows sit under the same "Backup" word the settings page uses for its
        // own backup policy; the phone has one word for the category and states it once.
        VaultSurfaceCatalogue.BACKUP -> context.getString(R.string.settings_category_title_backup)
        VaultSurfaceCatalogue.TRANSFER -> context.getString(R.string.backups_section_other_formats)
        VaultSurfaceCatalogue.EMAIL_CLIENTS -> context.getString(R.string.backups_section_email_clients)
        VaultSurfaceCatalogue.LINKS -> context.getString(R.string.backups_section_links)
        else -> ""
    }
}
