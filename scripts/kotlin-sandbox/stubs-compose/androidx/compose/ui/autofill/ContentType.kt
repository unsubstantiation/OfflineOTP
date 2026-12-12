// Compile-only subset; does not emulate platform autofill behavior.
package androidx.compose.ui.autofill

class ContentType private constructor() {
    companion object { val Password = ContentType() }
}

interface FillableData { val textValue: CharSequence? get() = null }
