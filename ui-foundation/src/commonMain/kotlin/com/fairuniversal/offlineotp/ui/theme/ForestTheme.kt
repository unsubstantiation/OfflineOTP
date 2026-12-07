package com.fairuniversal.offlineotp.ui.theme

import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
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
 * is what makes a Material component look like it was made here.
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

/** The selection colour a text field paints a dragged-over range with. */
private val forestSelectionColors = TextSelectionColors(
    handleColor = ForestPalette.accent,
    backgroundColor = ForestPalette.selection
)

/**
 * Wraps [content] in the shared theme. Call once per window or screen root.
 *
 * Three defaults are provided here, not just the colour scheme:
 * - `LocalTextStyle` is [ForestType.body], so a `Text` that names no style is the app's body copy
 *   (14sp) rather than Material's 16sp `bodyLarge`.
 * - `LocalContentColor` is [ForestPalette.textPrimary], so a screen that paints no surface of its
 *   own — the first-run wizard draws straight on the window's dark background — is not black on
 *   dark green.
 * - `LocalTextSelectionColors` uses the palette, so a selected range matches the accent.
 */
@Composable
fun ForestTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = forestColorScheme, typography = forestTypography, shapes = forestShapes) {
        CompositionLocalProvider(
            LocalContentColor provides ForestPalette.textPrimary,
            LocalTextStyle provides ForestType.body,
            LocalTextSelectionColors provides forestSelectionColors,
            content = content
        )
    }
}
