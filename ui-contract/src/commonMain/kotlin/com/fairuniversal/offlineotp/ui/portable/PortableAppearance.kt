package com.fairuniversal.offlineotp.ui.portable

/**
 * The stored appearance vocabulary every host shares.
 *
 * The desktop and the iPhone keep one value in the vault file — `ui_theme`, one of
 * [SYSTEM]/[LIGHT]/[DARK]/[BLACK] — while the phone keeps a mode (`pref_theme_mode`, [AUTO] or [MANUAL])
 * beside a theme (`pref_theme`) and a `pref_theme_black_auto` flag. `forestAppearanceFrom` already treats
 * the phone's `auto` as an alias for [SYSTEM], and `forestAppearanceFor` resolves the phone's pair; this is
 * the vocabulary those rules, the settings page and the desktop's theme flows read, so "what mode is this
 * stored value?" is answered once instead of in each host. The desktop answered it twice
 * (`ComposeMain`'s settings snapshot and `DesktopSettingsFlows`' theme-mode row), and the page's mode also
 * decides which of the three theme rows are enabled.
 */
object PortableAppearance {
    /** Follow the OS appearance; the concrete theme is not used. */
    const val SYSTEM = "system"

    const val LIGHT = "light"
    const val DARK = "dark"
    const val BLACK = "black"

    /**
     * What a vault that has never chosen shows, on every build. It is a fixed theme rather than
     * [SYSTEM] so two builds of the same app look the same before anyone opens the settings page;
     * following the OS is a choice, and it is stored when it is made.
     */
    const val DEFAULT = DARK

    /** The phone's mode values: [AUTO] follows the OS, [MANUAL] uses the concrete theme. */
    const val AUTO = "auto"
    const val MANUAL = "manual"

    /** The three concrete themes; [SYSTEM] is not one of them. */
    val themes: List<String> = listOf(LIGHT, DARK, BLACK)

    /** The theme-mode choices, in the order the settings page offers them. */
    val modes: List<String> = listOf(AUTO, MANUAL)

    /**
     * The stored value, normalized the way the renderer reads it: case- and space-insensitive, with the
     * phone's `auto` as an alias for [SYSTEM]. Anything absent or unknown is [DEFAULT].
     */
    fun value(stored: String?): String = when (stored?.trim()?.lowercase()) {
        LIGHT -> LIGHT
        DARK -> DARK
        BLACK -> BLACK
        SYSTEM, AUTO -> SYSTEM
        else -> DEFAULT
    }

    /** The settings page's mode for a stored value: only [SYSTEM] follows the OS. */
    fun mode(stored: String?): String = if (value(stored) == SYSTEM) AUTO else MANUAL

    /** The concrete theme behind a stored value, or null while it follows the OS. */
    fun theme(stored: String?): String? = value(stored).takeIf { it in themes }
}
