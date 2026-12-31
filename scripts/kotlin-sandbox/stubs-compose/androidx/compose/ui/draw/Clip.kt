// Compose Multiplatform dependency stub: androidx.compose.ui.draw.
package androidx.compose.ui.draw

import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope

fun Modifier.clip(shape: Shape): Modifier = this

fun Modifier.alpha(alpha: Float): Modifier = this

/** Compile-only: the real one draws [onDraw] behind the element's own content. */
fun Modifier.drawBehind(onDraw: DrawScope.() -> Unit): Modifier = this

/** Draw scope that exposes the element's own content via [drawContent]. */
interface ContentDrawScope : DrawScope {
    fun drawContent()
}

/** Compile-only: the real one draws [onDraw] with [drawContent] rendering the element's own content first. */
fun Modifier.drawWithContent(onDraw: ContentDrawScope.() -> Unit): Modifier = this
