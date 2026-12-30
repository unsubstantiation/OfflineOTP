// Compose Multiplatform dependency stub: androidx.compose.ui.platform.LocalDensity.
package androidx.compose.ui.platform

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.Density

/** The active density, provided by `ForestTheme` as a scaled density. Compile-only approximation. */
val LocalDensity = staticCompositionLocalOf { Density(1f, 1f) }
