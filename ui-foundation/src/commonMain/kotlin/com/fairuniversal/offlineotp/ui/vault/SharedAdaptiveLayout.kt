package com.fairuniversal.offlineotp.ui.vault

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/**
 * How much of a wide window one column of content uses.
 *
 * The builds share one layout; the window is the only thing that differs. A phone-sized viewport
 * draws edge to edge, a tablet or a resized desktop window centres the same column at a readable
 * measure instead of stretching a single list across 1600 dp. No page asks which platform it is on:
 * it asks how wide it is.
 */
enum class SharedWindowWidth { COMPACT, MEDIUM, EXPANDED }

/** Breakpoints in dp, the same numbers Material uses so a host never invents its own. */
const val SHARED_MEDIUM_WIDTH_DP = 600f
const val SHARED_EXPANDED_WIDTH_DP = 840f

/** A single reading column never grows past this, however wide the window is. */
const val SHARED_CONTENT_MAX_WIDTH_DP = 720

/** The width class of a viewport measured in dp. Pure, so the breakpoints are testable. */
fun sharedWindowWidth(widthDp: Float): SharedWindowWidth = when {
    widthDp < SHARED_MEDIUM_WIDTH_DP -> SharedWindowWidth.COMPACT
    widthDp < SHARED_EXPANDED_WIDTH_DP -> SharedWindowWidth.MEDIUM
    else -> SharedWindowWidth.EXPANDED
}

/**
 * The one adaptive rule every page follows: draw [content] as a single column that fills a compact
 * viewport and is centred at [SHARED_CONTENT_MAX_WIDTH_DP] on a wider one.
 *
 * The host still owns the window edges — Android and iOS pad for system bars and the IME before this
 * frame is measured, and that padding stays: this only decides how wide the column inside those
 * insets is. A compact phone therefore sees no change, and no build gets a second layout.
 */
@Composable
fun SharedAdaptiveContent(
    modifier: Modifier = Modifier,
    horizontalAlignment: Alignment.Horizontal = Alignment.Start,
    content: @Composable ColumnScope.() -> Unit
) {
    BoxWithConstraints(modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        val wide = sharedWindowWidth(maxWidth.value) != SharedWindowWidth.COMPACT
        Column(
            modifier = if (wide) {
                Modifier.widthIn(max = SHARED_CONTENT_MAX_WIDTH_DP.dp).fillMaxSize()
            } else {
                Modifier.fillMaxSize()
            },
            horizontalAlignment = horizontalAlignment,
            content = content
        )
    }
}
