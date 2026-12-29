package com.fairuniversal.offlineotp.ui.unlock

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.fairuniversal.offlineotp.ui.theme.ForestPalette

/** The numbers every screen shown before a vault is open draws with. */
object PreVaultMetrics {
    /** The card's maximum width: a phone fills it, a desktop window keeps a readable column. */
    const val CARD_MAX_WIDTH_DP = 380

    /** Inside the card, and therefore the inset every line of it shares. */
    const val CARD_PADDING_DP = 24

    /** The vertical half of [CARD_PADDING_DP], so the card wastes less height. */
    const val CARD_VERTICAL_PADDING_DP = 12

    /** Between one card element and the next. */
    const val CONTENT_SPACING_DP = 6
}

/**
 * The one frame for a screen shown before a vault is open: unlock, and the first-run wizard.
 *
 * Unlock spelled this out — the deep background, the centred column, the 380 dp cap, the scroll, the
 * 24 dp inset, the 12 dp rhythm — and the wizard drew none of it: no background at all, a full-width
 * column at a 16 dp inset with its step counter and its Back/Next row inside the flow. On a phone the
 * window happened to be deep already, so the missing background was invisible; on the desktop and the
 * iPhone it is the difference between a screen and a panel floating on whatever the host painted.
 * Worse, the two screens ask the same thing of the user — type the vault password — and drew it two
 * ways.
 *
 * A host adds no layout: it supplies the words, the state and the actions, and [SharedUnlockScreen] or
 * [SharedSetupWizardScreen] decides how a pre-vault screen looks.
 */
@Composable
fun SharedPreVaultFrame(
    modifier: Modifier = Modifier,
    /** Unlock centres its card's contents; the wizard's form reads from the left. */
    horizontalAlignment: Alignment.Horizontal = Alignment.Start,
    // `@Composable` is not decoration here: without it the lambda is a plain function type, `Column`'s
    // slot is `ComposableFunction1`, and the Android target fails to compile while every Kotlin
    // source compiled against the stubs — which have no Compose compiler plugin to transform the
    // lambda — passes. The iOS target compiled it too; only a real Compose build sees the difference.
    content: @Composable ColumnScope.() -> Unit
) {
    Box(modifier = modifier.fillMaxSize().background(ForestPalette.backgroundDeep)) {
        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .widthIn(max = PreVaultMetrics.CARD_MAX_WIDTH_DP.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = PreVaultMetrics.CARD_PADDING_DP.dp,
                    vertical = PreVaultMetrics.CARD_VERTICAL_PADDING_DP.dp),
            horizontalAlignment = horizontalAlignment,
            verticalArrangement = Arrangement.spacedBy(PreVaultMetrics.CONTENT_SPACING_DP.dp),
            content = content
        )
    }
}
