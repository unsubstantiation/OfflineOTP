// Compose Multiplatform dependency stub: androidx.compose.foundation.shape.
package androidx.compose.foundation.shape

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp

data class RoundedCornerShape(val cornerRadius: CornerRadius) : Shape {
    constructor(percent: Int) : this(CornerRadius(percent.toFloat()))
    constructor(size: Dp) : this(CornerRadius(size.value))
    constructor(x: Dp, y: Dp) : this(CornerRadius(x.value, y.value))
    /** Per-corner radii: topStart, topEnd, bottomStart, bottomEnd. Compile-only; real Compose resolves each corner. */
    constructor(topStart: Dp, topEnd: Dp, bottomStart: Dp, bottomEnd: Dp)
        : this(CornerRadius(topStart.value))
}

val CircleShape: Shape = RoundedCornerShape(50)
