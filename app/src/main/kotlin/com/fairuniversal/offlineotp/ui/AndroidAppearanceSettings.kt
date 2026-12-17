package com.fairuniversal.offlineotp.ui

import android.content.Context
import com.fairuniversal.offlineotp.Utilities.AppearancePreference
import com.fairuniversal.offlineotp.Utilities.Settings
import com.fairuniversal.offlineotp.Utilities.VaultSession
import com.fairuniversal.offlineotp.Utilities.applyAppearanceValue
import com.fairuniversal.offlineotp.Utilities.currentAppearanceValue
import com.fairuniversal.offlineotp.ui.portable.AppearanceFlow
import com.fairuniversal.offlineotp.ui.portable.AppearancePort

/**
 * The appearance tools row's flow: the same theme/black-in-auto pair the desktop dialog writes,
 * mapped onto this host's three stored choices. Storage conversion and session authority only.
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
                    if (theme == "system") {
                        settings.applyAppearanceValue(context, AppearancePreference.THEME_MODE, "auto") &&
                            settings.applyAppearanceValue(
                                context, AppearancePreference.BLACK_AUTO, blackInAuto.toString())
                    } else {
                        settings.applyAppearanceValue(context, AppearancePreference.THEME_MODE, "manual") &&
                            settings.applyAppearanceValue(context, AppearancePreference.THEME, theme)
                    }
                }
        }
        val auto = settings.currentAppearanceValue(context, AppearancePreference.THEME_MODE) == "auto"
        val theme = if (auto) "system"
            else settings.currentAppearanceValue(context, AppearancePreference.THEME)
        val blackInAuto = auto &&
            settings.currentAppearanceValue(context, AppearancePreference.BLACK_AUTO) == "true"
        return AppearanceFlow(port, theme, blackInAuto)
    }
}
