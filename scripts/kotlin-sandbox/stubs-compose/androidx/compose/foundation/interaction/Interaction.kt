// Compile-only Compose signature subset: hover observation the shared mouse affordance reads.
// The real interaction source carries press and hover events; the sandbox only needs the types.
package androidx.compose.foundation.interaction

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf

/** The source a click or hover modifier emits its interactions into. */
interface InteractionSource

/** The mutable half the shared components remember. */
interface MutableInteractionSource : InteractionSource

/** Matches the factory function every shared component calls inside `remember { … }`. */
fun MutableInteractionSource(): MutableInteractionSource = object : MutableInteractionSource {}

/** The real one maps HoverInteraction.Enter/Exit from `hoverable` onto a Boolean state. */
@Composable
fun InteractionSource.collectIsHoveredAsState(): State<Boolean> = mutableStateOf(false)
