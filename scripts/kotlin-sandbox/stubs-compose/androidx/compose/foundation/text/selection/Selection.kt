package androidx.compose.foundation.text.selection

import androidx.compose.ui.graphics.Color

/** Compile-only: the selection colours a text field paints a dragged-over range with. */
class TextSelectionColors(val handleColor: Color = Color.Unspecified, val backgroundColor: Color = Color.Unspecified)

val LocalTextSelectionColors: androidx.compose.runtime.ProvidableCompositionLocal<TextSelectionColors> =
    androidx.compose.runtime.ProvidableCompositionLocal { TextSelectionColors() }
