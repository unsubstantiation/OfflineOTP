package com.fairuniversal.offlineotp.ui.vault

import androidx.compose.foundation.background
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import com.fairuniversal.offlineotp.ui.theme.ForestPalette

/**
 * Hover tracking for one interactive element: the [interactionSource] the element's `hoverable`
 * writes Enter/Exit into, plus the state a recomposing caller reads back through [hovered].
 *
 * Android, iOS and desktop all run this same code. A touch-only device never emits hover, so
 * [hovered] simply stays false there and the affordance below costs one remembered source.
 */
class ForestHover internal constructor(
    internal val interactionSource: MutableInteractionSource,
    private val hoveredState: State<Boolean>
) {
    /** True while a mouse or trackpad pointer rests inside the element; always false on touch. */
    val hovered: Boolean get() = hoveredState.value
}

/**
 * Remembers [ForestHover] for one element. Call unconditionally at the top of the owning
 * composable and pass the result to [Modifier.forestHover]; the state read happens inside
 * [Modifier.forestHover] during that composable's composition, so hovering recomposes the owner.
 */
@Composable
fun rememberForestHover(): ForestHover {
    val interactionSource = remember { MutableInteractionSource() }
    return ForestHover(interactionSource, interactionSource.collectIsHoveredAsState())
}

/**
 * The one shared mouse affordance every clickable surface in this package applies: a [tint]
 * wash while the pointer rests inside, `hoverable` tracking for the state itself, and the hand
 * cursor so a desktop user can see what a touch user feels. Place it after [background] (so the
 * wash stacks on the surface colour) and before the click modifier (so the wash sits under the
 * ripple and the cursor covers the padded hit area). With [enabled] false the element is inert:
 * no wash, no cursor, no hover state — a disabled control must not advertise itself.
 *
 * The tint defaults to [ForestPalette.selection], the translucent accent every surface already
 * borrows for highlights, so the wash reads the same over a card, a tab or a dialog chip.
 */
@Composable
fun Modifier.forestHover(
    hover: ForestHover,
    enabled: Boolean = true,
    tint: Color = ForestPalette.selection
): Modifier = this
    .then(if (enabled && hover.hovered) Modifier.background(tint) else Modifier)
    .hoverable(hover.interactionSource, enabled)
    .then(if (enabled) Modifier.pointerHoverIcon(PointerIcon.Hand) else Modifier)
