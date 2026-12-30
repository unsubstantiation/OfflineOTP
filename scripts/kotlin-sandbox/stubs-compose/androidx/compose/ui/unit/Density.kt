// Compose Multiplatform dependency stub: androidx.compose.ui.unit.Density.
package androidx.compose.ui.unit

/**
 * Compile-only approximation of Compose's density holder. The real `Density` is an interface
 * backed by `DensityImpl`; this stub exposes the two properties the shared theme reads and the
 * (density, fontScale) construction the theme uses to build a scaled density.
 */
class Density(
    val density: Float,
    val fontScale: Float
) {
    fun toPx(value: Dp): Float = value.value * density
    fun toDp(value: Float): Dp = Dp(value / density)
}
