// Compile-only Compose signature subset. No gestures or layout execute in the sandbox.
package androidx.compose.ui.input.pointer
import androidx.compose.ui.Modifier
interface PointerInputScope
class PointerInputChange { fun consume() {} }
fun Modifier.pointerInput(key1: Any?, block: suspend PointerInputScope.() -> Unit): Modifier = this

/** Compile-only cursor handle: the real one wraps the OS pointer icon. */
class PointerIcon private constructor() {
    companion object {
        /** The normal arrow. */
        val Default: PointerIcon = PointerIcon()
        /** The hand every shared click target swaps to on hover. */
        val Hand: PointerIcon = PointerIcon()
        /** Crosshair for camera frames. */
        val Crosshair: PointerIcon = PointerIcon()
    }
}

/** Compile-only: the real one swaps the OS cursor while the pointer rests inside the element. */
fun Modifier.pointerHoverIcon(icon: PointerIcon, overrideDescendants: Boolean = false): Modifier = this
