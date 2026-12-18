// Sandbox-only stand-ins, see ../../../android/android_content.kt.
//
// The AndroidX activity base class. `FragmentActivity` extends it (as it does on the platform), and
// it owns the back dispatcher the dialog host registers on, because the shared dialog frame draws
// its chrome in this window rather than opening a window that answers back.
package androidx.activity

import android.app.Activity
import android.view.View
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner

open class ComponentActivity : Activity(), LifecycleOwner {
    /** The real base class is a `LifecycleOwner`; see the FragmentActivity stub for why. */
    override val lifecycle: Lifecycle = Lifecycle()

    val onBackPressedDispatcher = OnBackPressedDispatcher()

    fun setContentView(view: View) { error("device-only compile stub") }
}
