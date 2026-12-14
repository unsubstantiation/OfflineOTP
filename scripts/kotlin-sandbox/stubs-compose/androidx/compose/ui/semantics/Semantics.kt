// Compile stub for Compose Multiplatform semantics; real semantics come from the Compose runtime.
package androidx.compose.ui.semantics

import androidx.compose.ui.Modifier

class SemanticsPropertyReceiver

inline fun Modifier.semantics(
    mergeDescendants: Boolean = false,
    crossinline properties: SemanticsPropertyReceiver.() -> Unit
): Modifier = this

var SemanticsPropertyReceiver.contentDescription: String
    get() = ""
    set(value) {}

class LiveRegionMode private constructor() {
    companion object { val Polite = LiveRegionMode() }
}
var SemanticsPropertyReceiver.liveRegion: LiveRegionMode
    get() = LiveRegionMode.Polite
    set(value) {}

var SemanticsPropertyReceiver.contentType: androidx.compose.ui.autofill.ContentType
    get() = androidx.compose.ui.autofill.ContentType.Password
    set(value) {}

fun SemanticsPropertyReceiver.onAutofillText(label: String? = null, action: ((androidx.compose.ui.text.AnnotatedString) -> Boolean)?) {}
fun SemanticsPropertyReceiver.onFillData(label: String? = null, action: ((androidx.compose.ui.autofill.FillableData) -> Boolean)?) {}

class Role private constructor() {
    companion object { val Checkbox = Role() }
}
