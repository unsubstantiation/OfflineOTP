package androidx.activity

import android.app.Activity
import android.view.View
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner

// Compile-only. Real lifecycle/Compose behavior must be tested on Android.
open class ComponentActivity : Activity(), LifecycleOwner {
    /** The real base class is a `LifecycleOwner`; see the FragmentActivity stub for why. */
    override val lifecycle: Lifecycle = Lifecycle()

    fun setContentView(view: View) { error("device-only compile stub") }
}
