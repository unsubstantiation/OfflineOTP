package com.fairuniversal.offlineotp.ui.vault

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import com.fairuniversal.offlineotp.ui.theme.ForestPalette
import com.fairuniversal.offlineotp.ui.theme.ForestShape
import com.fairuniversal.offlineotp.ui.theme.ForestType
import com.fairuniversal.offlineotp.ui.theme.LocalContentColor
import com.fairuniversal.offlineotp.ui.theme.LocalTextStyle

/**
 * The app's own text element, replacing Material 3's `Text`.
 *
 * Renders through the foundation [BasicText] primitive and reads its default colour and style from
 * the theme's own [LocalContentColor] and [LocalTextStyle] — both provided by [ForestTheme] — so a
 * call site that passes only `text` and `style` still paints in the active appearance's bright text
 * colour with no Material involvement. An explicit [color] overrides the style's colour, exactly as
 * Material 3's `Text` did; an explicit [fontSize] is merged into the style.
 */
@Composable
fun ForestText(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = LocalContentColor.current,
    fontSize: TextUnit = TextUnit.Unspecified,
    style: TextStyle = LocalTextStyle.current,
    maxLines: Int = Int.MAX_VALUE,
    overflow: TextOverflow = TextOverflow.Clip
) {
    val mergedStyle = if (fontSize != TextUnit.Unspecified) style.copy(fontSize = fontSize) else style
    val effectiveColor = if (color != Color.Unspecified) color else LocalContentColor.current
    BasicText(
        text = text,
        modifier = modifier,
        style = mergedStyle.copy(color = effectiveColor),
        maxLines = maxLines,
        overflow = overflow
    )
}

/**
 * The app's own outlined text field, replacing Material 3's `OutlinedTextField`.
 *
 * Renders through the foundation [BasicTextField] primitive and draws its own chrome — the surface
 * background, the divider border and the label/placeholder — in the theme's colours, so typed text
 * inherits [LocalContentColor] (the bright `textPrimary`) with no Material involvement. The
 * [shape] defaults to the theme's card radius.
 */
@Composable
fun ForestTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    readOnly: Boolean = false,
    singleLine: Boolean = false,
    label: (@Composable () -> Unit)? = null,
    placeholder: (@Composable () -> Unit)? = null,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    keyboardOptions: KeyboardOptions = KeyboardOptions(),
    keyboardActions: KeyboardActions = KeyboardActions(),
    shape: Shape = ForestShape.card
) {
    val interactionSource = remember { MutableInteractionSource() }
    val borderColor = ForestPalette.divider
    val fieldColor = ForestPalette.textPrimary
    val labelColor = ForestPalette.accent
    val placeholderColor = ForestPalette.textHint
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier,
        enabled = enabled,
        readOnly = readOnly,
        textStyle = ForestType.body.copy(color = fieldColor),
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        singleLine = singleLine,
        visualTransformation = visualTransformation,
        interactionSource = interactionSource,
        decorationBox = { innerTextField ->
            Column(
                modifier = Modifier
                    .background(ForestPalette.surfaceVariant, shape)
                    .border(1.dp, borderColor, shape)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (label != null) {
                    CompositionLocalProvider(LocalContentColor provides labelColor) {
                        label()
                    }
                }
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.TopStart
                ) {
                    innerTextField()
                    if (value.isEmpty() && placeholder != null) {
                        Box(modifier = Modifier.align(Alignment.TopStart)) {
                            CompositionLocalProvider(LocalContentColor provides placeholderColor) {
                                placeholder()
                            }
                        }
                    }
                }
            }
        }
    )
}

/** The colours one [ForestButton] paints with, in its enabled and disabled states. */
class ForestButtonColors(
    val containerColor: Color,
    val contentColor: Color,
    val disabledContainerColor: Color,
    val disabledContentColor: Color
)

/** Factory for [ForestButtonColors], the app's own replacement for Material 3's `ForestButtonDefaults`. */
object ForestButtonDefaults {
    @Composable
    fun buttonColors(
        containerColor: Color = ForestPalette.surfaceVariant,
        contentColor: Color = ForestPalette.textPrimary,
        disabledContainerColor: Color = ForestPalette.surfaceVariant,
        disabledContentColor: Color = ForestPalette.textHint
    ) = ForestButtonColors(containerColor, contentColor, disabledContainerColor, disabledContentColor)
}

/**
 * The app's own filled button, replacing Material 3's `Button`.
 *
 * Draws a clipped, surface-toned chip with the shared hover affordance and a centred content row,
 * painting the content in the button's content colour (or the dim hint colour when disabled).
 */
@Composable
fun ForestButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    colors: ForestButtonColors = ForestButtonDefaults.buttonColors(),
    content: @Composable RowScope.() -> Unit
) {
    val hover = rememberForestHover()
    val containerColor = if (enabled) colors.containerColor else colors.disabledContainerColor
    val contentColor = if (enabled) colors.contentColor else colors.disabledContentColor
    Row(
        modifier = modifier
            .clip(ForestShape.chip)
            .background(containerColor)
            .forestHover(hover, enabled = enabled)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        CompositionLocalProvider(LocalContentColor provides contentColor) {
            content()
        }
    }
}

/**
 * The app's own outlined button, replacing Material 3's `OutlinedButton`.
 *
 * Draws a bordered, surface-toned chip with the shared hover affordance; the content paints in the
 * primary text colour, or the dim hint colour when disabled.
 */
@Composable
fun ForestOutlinedButton(
    onClick: () -> Unit,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit
) {
    val hover = rememberForestHover()
    val contentColor = if (enabled) ForestPalette.textPrimary else ForestPalette.textHint
    Row(
        modifier = Modifier
            .clip(ForestShape.chip)
            .border(1.dp, ForestPalette.divider, ForestShape.chip)
            .background(ForestPalette.surface)
            .forestHover(hover, enabled = enabled)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        CompositionLocalProvider(LocalContentColor provides contentColor) {
            content()
        }
    }
}

/**
 * The app's own checkbox, replacing Material 3's `Checkbox`.
 *
 * Draws a small rounded tile that fills with the accent colour and paints a checkmark when
 * [checked]. Passing a non-null [onCheckedChange] makes the tile itself toggleable; the call sites
 * that wrap the tile in a `toggleable` row pass `null` and rely on the row, which is the pattern
 * Material 3's `Checkbox` also supported.
 */
@Composable
fun ForestCheckbox(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val hover = rememberForestHover()
    val boxColor = if (checked) ForestPalette.accent else ForestPalette.surfaceVariant
    val checkColor = ForestPalette.onPrimary
    Box(
        modifier = modifier
            .size(20.dp)
            .clip(ForestShape.chip)
            .background(boxColor)
            .border(1.dp, ForestPalette.divider, ForestShape.chip)
            .forestHover(hover, enabled = enabled)
            .then(
                if (onCheckedChange != null && enabled) {
                    Modifier.clickable { onCheckedChange(!checked) }
                } else Modifier
            ),
        contentAlignment = Alignment.Center
    ) {
        if (checked) {
            Canvas(modifier = Modifier.size(14.dp)) {
                drawLine(
                    color = checkColor,
                    start = Offset(2.dp.value, 7.dp.value),
                    end = Offset(5.dp.value, 10.dp.value),
                    strokeWidth = 1.5.dp.value
                )
                drawLine(
                    color = checkColor,
                    start = Offset(5.dp.value, 10.dp.value),
                    end = Offset(11.dp.value, 3.dp.value),
                    strokeWidth = 1.5.dp.value
                )
            }
        }
    }
}

/**
 * The app's own dropdown menu, replacing Material 3's `DropdownMenu`.
 *
 * Opens a [Popup] positioned at the top-start of its anchor and lays the rows out in a surface
 * card; the popup dismisses itself through [onDismissRequest], exactly as Material 3's menu did.
 */
@Composable
fun ForestDropdownMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    if (expanded) {
        Popup(
            alignment = Alignment.TopStart,
            onDismissRequest = onDismissRequest
        ) {
            Column(
                modifier = Modifier
                    .background(ForestPalette.surfaceElevated, ForestShape.card)
                    .padding(4.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                content()
            }
        }
    }
}

/**
 * The app's own dropdown row, replacing Material 3's `DropdownMenuItem`.
 *
 * A full-width clickable row with the shared hover affordance that runs [onClick] when enabled.
 */
@Composable
fun ForestDropdownMenuItem(
    text: @Composable () -> Unit,
    onClick: () -> Unit,
    enabled: Boolean = true
) {
    val hover = rememberForestHover()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .forestHover(hover, enabled = enabled)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        text()
    }
}

/**
 * The app's own indeterminate progress indicator, replacing Material 3's `LinearProgressIndicator`.
 *
 * Draws a thin track in the surface-variant colour with a shorter accent segment, signalling a busy
 * operation without any animation dependency.
 */
@Composable
fun ForestLinearProgressIndicator(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(4.dp)
            .clip(ForestShape.pill)
            .background(ForestPalette.surfaceVariant),
        contentAlignment = Alignment.CenterStart
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(0.4f)
                .height(4.dp)
                .clip(ForestShape.pill)
                .background(ForestPalette.accent)
        )
    }
}
