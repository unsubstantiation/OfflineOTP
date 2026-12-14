// Compile-only API stand-in. No semantics or click behavior is simulated here.
package androidx.compose.foundation.selection

import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role

fun Modifier.toggleable(value: Boolean, enabled: Boolean = true, role: Role? = null,
                        onValueChange: (Boolean) -> Unit): Modifier = this
