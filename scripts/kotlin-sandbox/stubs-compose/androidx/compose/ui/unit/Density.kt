// Compose Multiplatform dependency stub: androidx.compose.ui.unit.Density.
package androidx.compose.ui.unit

import kotlin.math.roundToInt

/**
 * Compile-only approximation of Compose's density holder, mirroring the real API surface. The
 * real `Density` is an interface whose unit conversions (`toPx`, `toDp`, `toSp`, `roundToPx`)
 * are member extensions on the density receiver — they resolve only inside a `Density` scope
 * (`DrawScope`, `ContentDrawScope`, composition with `LocalDensity`, ...), never as plain
 * `density.toPx(value)` members. Keeping the shape faithful lets the local gate catch that class
 * of real-Compose-only compile error.
 */
interface Density {
    val density: Float
    val fontScale: Float

    fun Dp.toPx(): Float = value * density
    fun TextUnit.toPx(): Float = value * density * fontScale
    fun Dp.roundToPx(): Int = toPx().roundToInt()
    fun TextUnit.roundToPx(): Int = toPx().roundToInt()
    fun Float.toDp(): Dp = Dp(this / density)
    fun Int.toDp(): Dp = Dp(this.toFloat() / density)
    fun Float.toSp(): TextUnit = TextUnit(this / density / fontScale)
    fun Int.toSp(): TextUnit = TextUnit(this.toFloat() / density / fontScale)
}

class DensityImpl(override val density: Float, override val fontScale: Float) : Density

/** Factory mirroring the real `Density(density, fontScale)`; used by ForestTheme to build a scaled density. */
fun Density(density: Float, fontScale: Float = 1f): Density = DensityImpl(density, fontScale)
