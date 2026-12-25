package com.fairuniversal.offlineotp.ui.portable

/**
 * The stored appearance vocabulary: every host keeps one `ui_theme` value ([SYSTEM]/[LIGHT]/[DARK]/[BLACK])
 * beside its `ui_theme_black_auto` flag.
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

    /** The three concrete themes; [SYSTEM] is not one of them. */
    val themes: List<String> = listOf(LIGHT, DARK, BLACK)

    /** Every value a host may store. */
    val values: List<String> = listOf(SYSTEM) + themes

    /** The stored value, case- and space-insensitive. Anything absent or unknown is [DEFAULT]. */
    fun value(stored: String?): String =
        stored?.trim()?.lowercase()?.takeIf { it in values } ?: DEFAULT
}
