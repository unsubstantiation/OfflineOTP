// Compose Multiplatform dependency stub: androidx.compose.foundation.text.BasicText.
//
// The app's own ForestText renders through this foundation primitive (not Material 3). The real
// signature carries more parameters with defaults (onTextLayout, softWrap, minLines, color,
// autoSize); a call site that passes named arguments for the subset declared here compiles against
// the artifact as well.
package androidx.compose.foundation.text

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow

@Composable
fun BasicText(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = TextStyle(),
    maxLines: Int = Int.MAX_VALUE,
    overflow: TextOverflow = TextOverflow.Clip
) {
}
