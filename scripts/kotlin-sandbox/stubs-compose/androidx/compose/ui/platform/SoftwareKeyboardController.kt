// Compile-only common API subset. No keyboard exists in this sandbox.
package androidx.compose.ui.platform

interface SoftwareKeyboardController { fun show() }
object LocalSoftwareKeyboardController { val current: SoftwareKeyboardController? get() = null }
