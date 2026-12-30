// Compose Multiplatform dependency stub: androidx.compose.ui.draw.
package androidx.compose.ui.draw

import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope

fun Modifier.clip(shape: Shape): Modifier = this

fun Modifier.alpha(alpha: Float): Modifier = this

/** Compile-only: the real one draws [onDraw] behind the element's own content. */
fun Modifier.drawBehind(onDraw: DrawScope.() -> Unit): Modifier = this

/** Compile-only: the real one draws [onDraw] above the element's own content. */
fun Modifier.drawAbove(onDraw: DrawScope.() -> Unit): Modifier = this
