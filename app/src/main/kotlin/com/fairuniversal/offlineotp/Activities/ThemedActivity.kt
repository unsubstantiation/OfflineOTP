/*
 * Copyright (C) 2017-2020 Jakob Nixdorf
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be included in all
 * copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
 * LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
 * OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
 * SOFTWARE.
 */

package com.fairuniversal.offlineotp.Activities

import android.content.Context
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity

import com.fairuniversal.offlineotp.Utilities.CrashGuard
import com.fairuniversal.offlineotp.Utilities.LocaleContextHelper
import com.fairuniversal.offlineotp.Utilities.Settings

import java.util.Locale

/** Base activity that applies the configured theme and locale. */
abstract class ThemedActivity : AppCompatActivity() {
    /** Activity-scoped settings instance, initialized in [onCreate]. */
    @JvmField
    var settings: Settings? = null

    override fun attachBaseContext(newBase: Context) {
        val locale = Settings(newBase).getLocale()
        super.attachBaseContext(LocaleContextHelper.createLocalizedContext(newBase, locale))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        // First app code on every screen: a signed build has no readable log, so the only chance
        // to keep a fatal trace is before anything here can fail.
        CrashGuard.install(this)
        val current = Settings(this)
        settings = current

        setTheme(current.getTheme())
        // The shared Compose surfaces paint the same scheme the window theme does; they read it
        // from the shared snapshot state, so select it before any Compose host mounts. The
        // follow-the-OS case publishes System + the black-in-auto flag, not a pre-resolved scheme.
        current.selectComposeAppearance()
        // Likewise the language: shared dialogs opened without explicit words read it from here.
        com.fairuniversal.offlineotp.ui.vault.SharedWordingLocale.publish(
            com.fairuniversal.offlineotp.ui.AndroidLocale.of(this))

        // System bars are owned by the theme and the edge-to-edge inset host below.
        // Do not call deprecated Window color setters (ignored on newer Android releases).
        super.onCreate(savedInstanceState)
        com.fairuniversal.offlineotp.Utilities.ActivityContentInsets.install(this)
    }

    public override fun onResume() {
        super.onResume()
        setLocale()
    }

    /** Recreates this activity when the selected language changed while it was backgrounded. */
    public fun setLocale() {
        val locale: Locale = settings!!.getLocale()
        Locale.setDefault(locale)
        if (!LocaleContextHelper.isLocaleApplied(this, locale))
            recreate()
    }
}
