 /*
 * Copyright (c) 2026 unsubstantiation (fairuniversal.com)
 *
 * A plain window for the device tests that need one.
 *
 * The About page used to be this activity: it was the only screen that neither required an unlocked
 * vault nor started a flow of its own, so `AuthenticationFlowDeviceTest` used it to cover the frame
 * and `ObscuredTouchDeviceTest` used it to dispatch taps. About is a page inside the vault frame now
 * and does not exist as an activity, so those tests get this host instead. It ships in debug builds
 * only: it is declared in the debug manifest and never in a release APK.
 */
package com.fairuniversal.offlineotp

import android.app.Activity

class TestHostActivity : Activity()
