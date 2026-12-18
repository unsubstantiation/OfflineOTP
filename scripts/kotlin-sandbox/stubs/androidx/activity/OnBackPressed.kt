// Sandbox-only stand-ins, see ../../../android/android_content.kt.
//
// The platform's back hand-off. The real dispatcher calls the most recently added *enabled*
// callback; this records the order so a check can drive a back press, not just read the
// registration, and `remove` is a no-op when the callback was never added.
package androidx.activity

abstract class OnBackPressedCallback(enabled: Boolean) {
    var isEnabled: Boolean = enabled

    internal var dispatcher: OnBackPressedDispatcher? = null

    fun remove() {
        dispatcher?.removeCallback(this)
        dispatcher = null
    }

    abstract fun handleOnBackPressed()
}

class OnBackPressedDispatcher {
    private val callbacks = ArrayList<OnBackPressedCallback>()

    fun addCallback(callback: OnBackPressedCallback) {
        callbacks.add(callback)
        callback.dispatcher = this
    }

    internal fun removeCallback(callback: OnBackPressedCallback) {
        callbacks.remove(callback)
    }

    fun hasEnabledCallbacks(): Boolean = callbacks.any { it.isEnabled }

    /** How many callbacks are registered, for checks that prove a host detaches its own. */
    fun registered(): Int = callbacks.size

    fun onBackPressed() {
        for (callback in callbacks.toList().asReversed()) {
            if (callback.isEnabled) {
                callback.handleOnBackPressed()
                return
            }
        }
    }
}
