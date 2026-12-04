package com.fairuniversal.offlineotp.ui

import android.content.Context
import com.fairuniversal.offlineotp.R
import com.fairuniversal.offlineotp.ui.vault.AboutStrings

/**
 * The Android face of the shared About screen.
 *
 * The About content is generated (`shared/about/content.json` → `AboutInfo` and `strings_about.xml`), and
 * Android has shipped it translated in each locale's `strings_about.xml` for as long as the native About
 * activity has existed. So this face maps five fields to names that are **already translated** —
 * `about_tab_about`, `about_tab_libraries`, `about_description`, `about_title_authors`,
 * `about_title_thumbnail_disclaimer` — plus the four disclaimer paragraphs
 * (`about_thumbnails_disclaimer_no1..4`). That is unusual for the values in this migration: the other
 * faces point at new `compose_*` names that fall back to English, while these pick up thirty-two
 * locales that were written years ago and were only reachable from the native screen.
 *
 * The eleven `compose_about_*` names cover the chrome the shared screen owns — the four label:value lines
 * and their values, the link-failure line, the two notes and the title — and `close` reuses
 * `compose_close_tools`, which is the same word the OATH dialogs close with.
 *
 * Parity is checked by `scripts/tests/test_about_strings.py`.
 */
object AndroidAboutStrings {
    fun of(context: Context): AboutStrings {
        val res = context.resources
        return AboutStrings(
            title = res.getString(R.string.compose_about_title),
            aboutTab = res.getString(R.string.about_tab_about),
            librariesTab = res.getString(R.string.about_tab_libraries),
            description = res.getString(R.string.about_description),

            cryptographyValue = res.getString(R.string.compose_about_cryptography_value),
            cryptographyLine = { value -> res.getString(R.string.compose_about_cryptography_line, value) },
            networkValue = res.getString(R.string.compose_about_network_value),
            networkLine = { value -> res.getString(R.string.compose_about_network_line, value) },
            versionLine = { version -> res.getString(R.string.compose_about_version_line, version) },
            buildTimeValue = res.getString(R.string.compose_about_build_time_value),
            buildTimeLine = { value -> res.getString(R.string.compose_about_build_time_line, value) },

            credits = res.getString(R.string.about_title_authors),
            linkFailed = { url -> res.getString(R.string.compose_about_link_failed, url) },

            thumbnailDisclaimerHeading = res.getString(R.string.about_title_thumbnail_disclaimer),
            thumbnailDisclaimer = listOf(
                res.getString(R.string.about_thumbnails_disclaimer_no1),
                res.getString(R.string.about_thumbnails_disclaimer_no2),
                res.getString(R.string.about_thumbnails_disclaimer_no3),
                res.getString(R.string.about_thumbnails_disclaimer_no4)
            ),

            thirdPartyNote = res.getString(R.string.compose_about_third_party_note),
            librariesIntro = res.getString(R.string.compose_about_libraries_intro),
            close = res.getString(R.string.compose_close_tools)
        )
    }
}
