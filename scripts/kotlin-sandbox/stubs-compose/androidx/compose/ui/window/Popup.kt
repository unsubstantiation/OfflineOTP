// Compose Multiplatform dependency stub: androidx.compose.ui.window.Popup.
//
// The app's own ForestDropdownMenu opens through this ui-window primitive (not Material 3). The real
// signature carries more parameters with defaults (offset, properties); a call site that passes
// named arguments for the subset declared here compiles against the artifact as well.
package androidx.compose.ui.window

import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment

@Composable
fun Popup(
    alignment: Alignment = Alignment.TopStart,
    onDismissRequest: (() -> Unit)? = null,
    content: @Composable () -> Unit
) {
}
