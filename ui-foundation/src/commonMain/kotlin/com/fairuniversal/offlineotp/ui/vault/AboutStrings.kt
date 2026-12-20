package com.fairuniversal.offlineotp.ui.vault

/**
 * Wording for the shared About screen.
 *
 * Same rule as the other shared wording values: `:ui-foundation` may not depend on `:jvm-adapters`, so the
 * messages sit beside the dialog with the English text as the default, and a host that has translations
 * resolves them. This one is different from its siblings in one way worth the paragraph: the About
 * content is *generated* (`AboutInfo`, from `shared/about/content.json`) and Android already ships it as
 * translated resources (`about_description`, `about_tab_*`, `about_title_authors`,
 * `about_title_thumbnail_disclaimer`, `about_thumbnails_disclaimer_no1..4`). The Android face therefore
 * maps those fields to the existing names, so the shared screen picks up translations that were already
 * written; only the chrome this dialog owns (the four label:value lines, the link-failure line, the two
 * notes and the title) needed new `compose_about_*` names.
 *
 * The four label:value lines are formatters rather than `label + ": " + value`, because a translation may
 * not put the colon there at all.
 */
data class AboutStrings(
    val title: String = "About OfflineOTP",
    val aboutTab: String = "About",
    val librariesTab: String = "Libraries",
    val description: String = AboutInfo.description,

    /** @param cipher the algorithms named on the screen. */
    val cryptographyValue: String = "Argon2id + AES-256-GCM",
    /** @param value [cryptographyValue]. */
    val cryptographyLine: (String) -> String = { value -> "Cryptography: $value" },

    /** @param state what the app does with the network. */
    val networkValue: String = "None (100% offline)",
    /** @param value [networkValue]. */
    val networkLine: (String) -> String = { value -> "Network access: $value" },

    /** @param version the embedded build version. */
    val versionLine: (String) -> String = { version -> "Version: $version" },

    /** @param zone the build-time zone label. */
    val buildTimeValue: String = "AKST (UTC−09:00)",
    /** @param value [buildTimeValue]. */
    val buildTimeLine: (String) -> String = { value -> "Build time: $value" },

    val credits: String = "Credits",
    /** @param url the link the host could not hand to a browser. */
    val linkFailed: (String) -> String = { url -> "Could not open the external browser. Link: $url" },

    val thumbnailDisclaimerHeading: String = "Thumbnail disclaimer",
    val thumbnailDisclaimer: List<String> = AboutInfo.thumbnailDisclaimer,

    val thirdPartyNote: String = "Third-party libraries retain their own licenses. Switch to the Libraries tab above for open-source dependency notices; exact native artifacts vary by platform.",
    val librariesIntro: String = "Open-source components and license notices across OfflineOTP:",
    val close: String = "Close"
)
