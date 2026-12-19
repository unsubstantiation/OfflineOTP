package com.fairuniversal.offlineotp.ui

import android.content.Context
import com.fairuniversal.offlineotp.Utilities.Settings
import com.fairuniversal.offlineotp.Utilities.VaultSession
import com.fairuniversal.offlineotp.Utilities.applyPortableAppearance
import com.fairuniversal.offlineotp.Utilities.getPortableAppearanceBlackAuto
import com.fairuniversal.offlineotp.Utilities.getPortableAppearanceTheme
import com.fairuniversal.offlineotp.ui.portable.AppearanceFlow
import com.fairuniversal.offlineotp.ui.portable.AppearancePort

/**
 * The appearance row's flow: the one shared switch, over the portable `ui_theme` pair this build
 * now stores like the desktop and the iPhone. Storage conversion and session authority only.
 */
object AndroidAppearanceSettings {
    fun flow(context: Context, settings: Settings, isAuthorized: () -> Boolean): AppearanceFlow {
        val epoch = VaultSession.generation()
        fun live() = isAuthorized() && VaultSession.isCurrent(epoch) && VaultSession.getKey() != null
        val port = object : AppearancePort {
            override fun generation(): Long = VaultSession.generation()
            override fun authorized(): Boolean = live()
            override fun persist(values: Map<String, String>): Boolean =
                synchronized(VaultSession.MutationLock) {
                    if (!live()) return@synchronized false
                    val theme = values["theme"] ?: return@synchronized false
                    val blackInAuto = values["blackInAuto"] == "true"
                    // Publish the shared appearance state with the write, so every host's Compose
                    // surfaces repaint without recreating the window (the desktop does the same).
                    settings.applyPortableAppearance(context, theme, blackInAuto).also { persisted ->
                        if (persisted) settings.selectComposeAppearance()
                    }
                }
        }
        val theme = settings.getPortableAppearanceTheme(context)
        val blackInAuto = settings.getPortableAppearanceBlackAuto(context)
        return AppearanceFlow(port, theme, blackInAuto)
    }
}
