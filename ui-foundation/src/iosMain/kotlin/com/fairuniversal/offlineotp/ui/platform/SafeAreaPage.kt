package com.fairuniversal.offlineotp.ui.platform

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.fairuniversal.offlineotp.ui.theme.ForestPalette

/**
 * Keeps a shared page clear of the status bar, the notch and the home indicator.
 *
 * The shared screens draw no insets of their own. Android's Activities apply them
 * (`ActivityContentInsets`) and a desktop window has none, so without this the iPhone alone drew its
 * top bar under the clock. The page colour still reaches the edges. Dialogs stay outside: their
 * scrim covers the whole window.
 */
@Composable
internal fun SafeAreaPage(content: @Composable () -> Unit) {
    Box(
        Modifier
            .fillMaxSize()
            .background(ForestPalette.background)
            .windowInsetsPadding(WindowInsets.systemBars.union(WindowInsets.displayCutout))
    ) { content() }
}
