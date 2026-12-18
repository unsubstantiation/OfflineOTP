// Compose Multiplatform dependency stub: androidx.activity (Android artifacts).
//
// Compile-only stand-ins for the back-handling surface `:ui`'s androidMain dialog host uses. The
// shared dialog frame draws its own scrim and card inside the Activity window instead of opening a
// Material `AlertDialog` window, and a dialog window is what used to answer the back button, so the
// host registers a callback on the Activity's dispatcher. The real dispatcher calls the most
// recently added enabled callback; nothing here runs.
package androidx.activity

import android.app.Activity

open class ComponentActivity : Activity() {
    val onBackPressedDispatcher = OnBackPressedDispatcher()
}

class OnBackPressedDispatcher {
    private val callbacks = ArrayList<OnBackPressedCallback>()

    fun addCallback(callback: OnBackPressedCallback) {
        callbacks.add(callback)
    }

    internal fun removeCallback(callback: OnBackPressedCallback) {
        callbacks.remove(callback)
    }

    fun hasEnabledCallbacks(): Boolean = callbacks.any { it.isEnabled }
}

abstract class OnBackPressedCallback(enabled: Boolean) {
    var isEnabled: Boolean = enabled

    fun remove() {}

    abstract fun handleOnBackPressed()
}
