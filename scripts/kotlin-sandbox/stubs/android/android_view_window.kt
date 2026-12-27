// Sandbox-only stand-ins, see android_content.kt.
package android.view

/**
 * Stand-in for the platform window.
 *
 * It only records what the converted activities did with their window: the navigation bar color,
 * the window flags and the insets controller. There is no window, insets or system bar behaviour
 * here, and the decor is a fixed view the checks hang the insets controller on; the one platform
 * fact modelled is that the window-level controller is built from the decor, so it throws until
 * `setContentView` has installed it.
 */
open class Window {
    /** The window's root view: the decor the platform places the activity content in. */
    open val decorView: View = View()

    /**
     * Whether [setContentView][android.app.Activity.setContentView] installed the decor. The platform
     * installs it with the content, and the window-level insets controller is built from it.
     */
    var decorInstalled: Boolean = false
    /** The navigation bar color that was set. */
    var navigationBarColor: Int = 0
        private set

    /** The flag calls that were made, in call order: the flags and the mask. */
    val flagCalls = ArrayList<Pair<Int, Int>>()

    /** The layout parameters of the window; `flags` tracks the last state the calls produced. */
    val attributes = WindowManager.LayoutParams()

    /** The soft input mode that was requested. */
    var softInputMode: Int = 0
        private set

    open fun setNavigationBarColor(color: Int) {
        navigationBarColor = color
    }

    /** Records the soft input mode; the platform applies it when the window is shown. */
    open fun setSoftInputMode(mode: Int) {
        softInputMode = mode
    }

    /** Records the flags; the platform turns the masked bits on or off. */
    open fun setFlags(flags: Int, mask: Int) {
        flagCalls.add(flags to mask)

        attributes.flags = (attributes.flags and mask.inv()) or flags
    }

    /** The flags that were cleared, in call order. */
    val clearedFlags = ArrayList<Int>()

    /** Records a clear; the platform turns these bits off. */
    open fun clearFlags(flags: Int) {
        clearedFlags.add(flags)

        attributes.flags = attributes.flags and flags.inv()
    }

    /**
     * The window-level controller of the system bars.
     *
     * The platform delegates to the decor view (`PhoneWindow.getInsetsController()` ->
     * `DecorView.getWindowInsetsController()`), so asking a window that has no content yet threw
     * `NullPointerException` on Android 15+ instead of returning null — the crash the converted
     * scanner avoids by asking [View.windowInsetsController] after `setContentView`. The stand-in
     * throws the same way, so a host that reaches for the window before its content exists fails here
     * rather than on a device.
     */
    open fun getInsetsController(): WindowInsetsController? {
        if (!decorInstalled) {
            throw NullPointerException(
                "Attempt to invoke virtual method 'android.view.WindowInsetsController " +
                    "DecorView.getWindowInsetsController()' on a null object reference")
        }
        return decorView.windowInsetsController
    }
}

/**
 * Stand-in for the window manager. Only the window flag constants are used; the platform class
 * also carries the layout parameters, the gravity and the pixel format.
 */
open class WindowManager {
    /** The window parameters; only the flag constants are used here. */
    class LayoutParams {
        /** The window flags; the platform keeps a mutable field of the same name. */
        var flags: Int = 0

        companion object {
            /** The platform's flag values. */
            const val FLAG_FULLSCREEN: Int = 0x00000400
            const val FLAG_SECURE: Int = 0x00002000
            const val FLAG_HARDWARE_ACCELERATED: Int = 0x01000000
            /** The soft input state constants the authenticate screen uses. */
            const val SOFT_INPUT_STATE_ALWAYS_VISIBLE: Int = 0x00000005
            const val SOFT_INPUT_STATE_HIDDEN: Int = 0x00000004
            /** The resize mode the settings/entry dialogs request (#805). */
            const val SOFT_INPUT_ADJUST_RESIZE: Int = 0x00000010
        }
    }
}
