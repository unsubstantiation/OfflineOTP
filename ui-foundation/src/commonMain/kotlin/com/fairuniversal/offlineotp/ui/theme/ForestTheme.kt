package com.fairuniversal.offlineotp.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/**
 * The shared Dark Forest look: one colour scheme and one type scale for Android, desktop and iOS.
 *
 * The palette is generated from `shared/theme/forest.json`, so a colour is written once and arrives
 * here, in the Android resource catalogue and in the native adapter together. This file is the only
 * place a colour, a text size or a corner radius is chosen; a component names [ForestPalette],
 * [ForestType] and [ForestShape] instead of picking a value of its own.
 */
object ForestType {
    /** Screen and app-bar titles, and a dialog's title. */
    val title = TextStyle(fontSize = ForestTypeScale.title.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.2.sp)

    /**
     * A heading inside a page that already has a [title]: the password section of the first-run
     * page, which carries the welcome text above it.
     */
    val section = TextStyle(fontSize = ForestTypeScale.section.sp, fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.2.sp)

    /**
     * Every action the user presses: a first-run step's Back and Next, a dialog's confirm and
     * dismiss.
     *
     * The wizard's pages have no app bar, so its two buttons are the only navigation on screen; a
     * dialog's buttons are read the same way. They are actions rather than the small-print [label] a
     * row uses.
     */
    val navAction = TextStyle(fontSize = ForestTypeScale.navAction.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.4.sp)

    /** The account name under the issuer. */
    val subtitle = TextStyle(fontSize = ForestTypeScale.subtitle.sp, fontWeight = FontWeight.Normal)

    /** Ordinary prose: empty states, hints, dialog copy, and the default for a bare `Text`. */
    val body = TextStyle(fontSize = ForestTypeScale.body.sp)

    /** One-time codes: monospaced so the digits do not shift as they change. */
    val code = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontSize = ForestTypeScale.code.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 2.sp
    )

    /** The previous step's code, shown smaller under the current one. */
    val previousCode = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontSize = ForestTypeScale.previousCode.sp,
        letterSpacing = 1.sp
    )

    /** Small caps-ish labels: tabs, chips, counters, seconds remaining. */
    val label = TextStyle(fontSize = ForestTypeScale.label.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.4.sp)

    /** Tab strip entries. */
    val tab = TextStyle(fontSize = ForestTypeScale.tab.sp, fontWeight = FontWeight.Medium)

    /** Fixed-width metadata such as an HOTP counter or an mOTP PIN prompt. */
    val mono = TextStyle(fontFamily = FontFamily.Monospace, fontSize = ForestTypeScale.mono.sp)
}

/**
 * Every Material 3 colour role, filled from the palette.
 *
 * A role left out of [darkColorScheme] keeps Material's own baseline value, which is a purple-grey
 * that belongs to no part of this app: a dialog, a dropdown, a text field's outline and a checkbox
 * would each paint themselves in it while the screen around them stayed green. Naming all of them
 * is what makes a Material component look like it was made here. The same is true of the light and
 * black schemes, so all three fill every role.
 */
internal val forestColorScheme = darkColorScheme(
    primary = ForestPalette.primary,
    onPrimary = ForestPalette.onPrimary,
    primaryContainer = ForestPalette.colorPrimaryVariant,
    onPrimaryContainer = ForestPalette.textPrimary,
    inversePrimary = ForestPalette.accent,
    secondary = ForestPalette.accent,
    onSecondary = ForestPalette.onPrimary,
    secondaryContainer = ForestPalette.surfaceVariant,
    onSecondaryContainer = ForestPalette.accent,
    tertiary = ForestPalette.accent,
    onTertiary = ForestPalette.onPrimary,
    tertiaryContainer = ForestPalette.surfaceElevated,
    onTertiaryContainer = ForestPalette.textPrimary,
    background = ForestPalette.background,
    onBackground = ForestPalette.textPrimary,
    surface = ForestPalette.surface,
    onSurface = ForestPalette.textPrimary,
    surfaceVariant = ForestPalette.surfaceVariant,
    onSurfaceVariant = ForestPalette.textSecondary,
    surfaceTint = ForestPalette.primary,
    inverseSurface = ForestPalette.thumbnailBackground,
    inverseOnSurface = ForestPalette.backgroundDeep,
    error = ForestPalette.warning,
    onError = ForestPalette.onPrimary,
    errorContainer = ForestPalette.warning,
    onErrorContainer = ForestPalette.onPrimary,
    outline = ForestPalette.divider,
    outlineVariant = ForestPalette.divider,
    scrim = ForestPalette.scrim,
    surfaceBright = ForestPalette.surfaceVariant,
    surfaceDim = ForestPalette.backgroundDeep,
    surfaceContainer = ForestPalette.surface,
    surfaceContainerHigh = ForestPalette.surfaceElevated,
    surfaceContainerHighest = ForestPalette.surfaceVariant,
    surfaceContainerLow = ForestPalette.background,
    surfaceContainerLowest = ForestPalette.backgroundDeep
)

/** The black scheme: the dark palette with every surface role taken to true black. */
internal val forestBlackColorScheme = forestColorScheme.copy(
    background = ForestBlackPalette.background,
    surface = ForestBlackPalette.surface,
    surfaceVariant = ForestBlackPalette.surfaceVariant,
    surfaceContainer = ForestBlackPalette.surface,
    surfaceContainerHigh = ForestBlackPalette.surfaceElevated,
    surfaceContainerHighest = ForestBlackPalette.surfaceVariant,
    surfaceContainerLow = ForestBlackPalette.background,
    surfaceContainerLowest = ForestBlackPalette.background,
    surfaceBright = ForestBlackPalette.surfaceVariant,
    surfaceDim = ForestBlackPalette.background,
    scrim = ForestBlackPalette.background
)

/**
 * The light scheme, mirroring every role the dark scheme fills so no Material baseline leaks
 * through in light mode either. The scrim keeps the dark treatment scaled for a light background.
 */
internal val forestLightColorScheme = lightColorScheme(
    primary = ForestLightPalette.primary,
    onPrimary = ForestLightPalette.onPrimary,
    primaryContainer = ForestLightPalette.surfaceVariant,
    onPrimaryContainer = ForestLightPalette.textPrimary,
    inversePrimary = ForestLightPalette.accent,
    secondary = ForestLightPalette.accent,
    onSecondary = ForestLightPalette.onPrimary,
    secondaryContainer = ForestLightPalette.surfaceElevated,
    onSecondaryContainer = ForestLightPalette.textPrimary,
    tertiary = ForestLightPalette.forest_earth_muted,
    onTertiary = ForestLightPalette.onPrimary,
    tertiaryContainer = ForestLightPalette.surfaceVariant,
    onTertiaryContainer = ForestLightPalette.textPrimary,
    background = ForestLightPalette.background,
    onBackground = ForestLightPalette.textPrimary,
    surface = ForestLightPalette.surface,
    onSurface = ForestLightPalette.textPrimary,
    surfaceVariant = ForestLightPalette.surfaceVariant,
    onSurfaceVariant = ForestLightPalette.textSecondary,
    surfaceTint = ForestLightPalette.primary,
    inverseSurface = ForestLightPalette.textPrimary,
    inverseOnSurface = ForestLightPalette.surface,
    error = ForestLightPalette.warning,
    onError = ForestLightPalette.onPrimary,
    errorContainer = ForestLightPalette.thumbnailBackground,
    onErrorContainer = ForestLightPalette.textPrimary,
    outline = ForestLightPalette.divider,
    outlineVariant = ForestLightPalette.thumbnailBackground,
    scrim = ForestLightPalette.scrim,
    surfaceBright = ForestLightPalette.surface,
    surfaceDim = ForestLightPalette.backgroundDeep,
    surfaceContainer = ForestLightPalette.surface,
    surfaceContainerHigh = ForestLightPalette.surfaceElevated,
    surfaceContainerHighest = ForestLightPalette.surfaceVariant,
    surfaceContainerLow = ForestLightPalette.background,
    surfaceContainerLowest = ForestLightPalette.backgroundDeep
)

/**
 * How the shared surfaces should paint themselves. Hosts that know the user's setting set this
 * before mounting content; entries left at [System] follow the system, matching the stored
 * `pref_theme_mode = auto` default.
 */
enum class ForestAppearance { System, Light, Dark, Black }

/**
 * The whole-app appearance, held as snapshot state so changing it recomposes every mounted
 * [ForestTheme] without the caller threading the value through sixty call sites. Hosts write
 * [ForestThemeState.appearance] once when their settings are read (and again when the setting
 * changes); leaving it at [ForestAppearance.System] follows the OS.
 */
object ForestThemeState {
    var appearance by mutableStateOf(ForestAppearance.System)
        private set

    fun select(appearance: ForestAppearance) {
        this.appearance = appearance
    }
}

/**
 * Mirrors the stored appearance values (`system`/`light`/`dark`/`black`), case-insensitively, with
 * the Android preference screen's `auto` as an alias for `system`. Anything unknown keeps the
 * safe default: follow the OS.
 */
fun forestAppearanceFrom(mode: String?): ForestAppearance = when (mode?.trim()?.lowercase()) {
    "light" -> ForestAppearance.Light
    "dark" -> ForestAppearance.Dark
    "black" -> ForestAppearance.Black
    else -> ForestAppearance.System
}

/**
 * The stored Android combination — `pref_theme_mode` (`auto`/`manual`), `pref_theme`
 * (`light`/`dark`/`black`) and `pref_theme_black_auto` — resolved through the OS appearance. Kept
 * here so the mapping the phone applies to its window theme and the mapping its Compose surfaces
 * apply cannot drift apart.
 */
fun forestAppearanceFor(mode: String?, theme: String?, blackAuto: Boolean, systemDark: Boolean): ForestAppearance =
    if (mode?.trim()?.lowercase() == "manual") {
        forestAppearanceFrom(theme)
    } else if (systemDark && blackAuto) {
        ForestAppearance.Black
    } else if (systemDark) {
        ForestAppearance.Dark
    } else {
        ForestAppearance.Light
    }

/**
 * The appearance the current selection resolves to, shared so a host can drive non-Compose chrome
 * (a window background, a title bar) from the same value the Compose surfaces use.
 */
val LocalForestAppearance = androidx.compose.runtime.compositionLocalOf { ForestAppearance.System }

/** The colour scheme an appearance selects. Public for hosts that theme non-Compose chrome. */
fun forestColorSchemeFor(appearance: ForestAppearance, systemDark: Boolean): androidx.compose.material3.ColorScheme =
    when (appearance) {
        ForestAppearance.Light -> forestLightColorScheme
        ForestAppearance.Dark -> forestColorScheme
        ForestAppearance.Black -> forestBlackColorScheme
        ForestAppearance.System -> if (systemDark) forestColorScheme else forestLightColorScheme
    }

/**
 * Material's type roles, each mapped onto a style in [ForestType].
 *
 * A Material component — a dialog's title, a confirm button, a text field's label, a checkbox's
 * text — resolves its own type from these roles. Leaving them at the defaults is what made a
 * dialog's title 24sp over 14sp copy while the same app wrote a screen title at 20sp.
 */
internal val forestTypography = Typography(
    displayLarge = ForestType.title,
    displayMedium = ForestType.title,
    displaySmall = ForestType.title,
    headlineLarge = ForestType.title,
    headlineMedium = ForestType.title,
    headlineSmall = ForestType.title,
    titleLarge = ForestType.title,
    titleMedium = ForestType.navAction,
    titleSmall = ForestType.section,
    bodyLarge = ForestType.body,
    bodyMedium = ForestType.body,
    bodySmall = ForestType.subtitle,
    labelLarge = ForestType.navAction,
    labelMedium = ForestType.label,
    labelSmall = ForestType.label
)

/** Material's corner roles, each mapped onto a radius in [ForestShape]. */
internal val forestShapes = Shapes(
    extraSmall = ForestShape.chip,
    small = ForestShape.chip,
    medium = ForestShape.card,
    large = ForestShape.card,
    extraLarge = ForestShape.dialog
)

/** The selection colour a text field paints a dragged-over range with; [light] swaps palette. */
private fun forestSelectionColorsFor(light: Boolean) = TextSelectionColors(
    handleColor = if (light) ForestLightPalette.accent else ForestPalette.accent,
    backgroundColor = if (light) ForestLightPalette.selection else ForestPalette.selection
)

/**
 * Wraps [content] in the shared theme. Call once per window or screen root.
 *
 * Three defaults are provided here, not just the colour scheme:
 * - `LocalTextStyle` is [ForestType.body], so a `Text` that names no style is the app's body copy
 *   (14sp) rather than Material's 16sp `bodyLarge`.
 * - `LocalContentColor` is the scheme's `onBackground`, so a screen that paints no surface of its
 *   own — the first-run wizard draws straight on the window's background — is not black on dark
 *   green.
 * - `LocalTextSelectionColors` uses the palette, so a selected range matches the accent.
 *
 * [appearance] picks the scheme; [ForestAppearance.System] follows the OS setting via
 * `isSystemInDarkTheme`. Callers that can read the stored `pref_theme_mode` should pass
 * `forestAppearanceFrom(mode)`.
 */
@Composable
fun ForestTheme(appearance: ForestAppearance = ForestThemeState.appearance, content: @Composable () -> Unit) {
    val scheme = forestColorSchemeFor(appearance, isSystemInDarkTheme())
    MaterialTheme(colorScheme = scheme, typography = forestTypography, shapes = forestShapes) {
        CompositionLocalProvider(
            LocalContentColor provides scheme.onBackground,
            LocalTextStyle provides ForestType.body,
            LocalTextSelectionColors provides forestSelectionColorsFor(scheme === forestLightColorScheme),
            LocalForestAppearance provides appearance,
            content = content
        )
    }
}
