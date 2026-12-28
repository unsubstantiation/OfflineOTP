package com.fairuniversal.offlineotp.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.staticCompositionLocalOf

/**
 * Form factor buckets used by the standalone multi-OS [ForestTheme].
 * Breakpoints are width-based so the same layout adapts smoothly on phones,
 * foldables, tablets, laptops, and desktop windows without platform-specific forks.
 */
enum class ForestFormFactor {
    Phone,
    Foldable,
    Tablet,
    Desktop
}

/**
 * Responsive spacing, sizing, and UI-scale tokens for the active viewport.
 */
@Immutable
data class ForestLayoutMetrics(
    val formFactor: ForestFormFactor,
    val uiScale: Float,
    val horizontalPaddingDp: Int,
    val verticalPaddingDp: Int,
    val contentMaxWidthDp: Int,
    val cardSpacingDp: Int,
    val minTouchTargetDp: Int
)

/**
 * Corner roles for the standalone [ForestTheme], backed by [ForestShape].
 */
@Immutable
data class ForestShapes(
    val chip: RoundedCornerShape = ForestShape.chip,
    val card: RoundedCornerShape = ForestShape.card,
    val dialog: RoundedCornerShape = ForestShape.dialog
)

/**
 * Maps a viewport width (in dp) to its [ForestLayoutMetrics].
 */
fun forestLayoutMetricsFor(widthDp: Float, uiScale: Float = 1f): ForestLayoutMetrics {
    val safeScale = uiScale.coerceIn(0.75f, 2f)
    return when {
        widthDp >= 1200f -> ForestLayoutMetrics(
            formFactor = ForestFormFactor.Desktop,
            uiScale = safeScale,
            horizontalPaddingDp = 32,
            verticalPaddingDp = 24,
            contentMaxWidthDp = 960,
            cardSpacingDp = 16,
            minTouchTargetDp = 40
        )
        widthDp >= 840f -> ForestLayoutMetrics(
            formFactor = ForestFormFactor.Tablet,
            uiScale = safeScale,
            horizontalPaddingDp = 24,
            verticalPaddingDp = 20,
            contentMaxWidthDp = 760,
            cardSpacingDp = 14,
            minTouchTargetDp = 44
        )
        widthDp >= 600f -> ForestLayoutMetrics(
            formFactor = ForestFormFactor.Foldable,
            uiScale = safeScale,
            horizontalPaddingDp = 20,
            verticalPaddingDp = 16,
            contentMaxWidthDp = 640,
            cardSpacingDp = 12,
            minTouchTargetDp = 48
        )
        else -> ForestLayoutMetrics(
            formFactor = ForestFormFactor.Phone,
            uiScale = safeScale,
            horizontalPaddingDp = 16,
            verticalPaddingDp = 12,
            contentMaxWidthDp = 560,
            cardSpacingDp = 10,
            minTouchTargetDp = 48
        )
    }
}

val LocalForestLayout = staticCompositionLocalOf { forestLayoutMetricsFor(412f) }
val LocalForestUiScale = compositionLocalOf { 1f }
val LocalForestShapes = staticCompositionLocalOf { ForestShapes() }
val LocalForestType = staticCompositionLocalOf { ForestType }
