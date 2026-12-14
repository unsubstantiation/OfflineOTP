package com.fairuniversal.offlineotp.ui

import android.content.Context
import com.fairuniversal.offlineotp.Utilities.Constants.AuthMethod
import com.fairuniversal.offlineotp.Utilities.Settings
import com.fairuniversal.offlineotp.Utilities.VaultSession
import com.fairuniversal.offlineotp.Utilities.applyAutoLockSettings
import com.fairuniversal.offlineotp.Utilities.currentAutoLockSeconds
import com.fairuniversal.offlineotp.ui.portable.AutoLockFlow
import com.fairuniversal.offlineotp.ui.portable.AutoLockPort
import com.fairuniversal.offlineotp.ui.portable.VaultHostWording

/** Native preference conversion, session admission and timer capability. No dialog policy. */
object AndroidAutoLockSettings {
    fun flow(context: Context, settings: Settings, isAuthorized: () -> Boolean,
             activateTimer: () -> Boolean): AutoLockFlow {
        val generation = VaultSession.generation()
        val words = AndroidAutoLockStrings.of(context)
        return AutoLockFlow(object : AutoLockPort {
            override fun generation() = VaultSession.generation()
            override fun authorized() = isAuthorized() && VaultSession.isCurrent(generation) &&
                VaultSession.getKey() != null && settings.getAuthMethod() != AuthMethod.NONE
            override fun persist(seconds: Int, relockOnBackground: Boolean): Boolean = synchronized(VaultSession.MutationLock) {
                authorized() && settings.applyAutoLockSettings(context, seconds, relockOnBackground)
            }
            override fun activate(seconds: Int, relockOnBackground: Boolean): Boolean =
                authorized() && activateTimer()
        }, settings.currentAutoLockSeconds(), settings.getRelockOnBackground(),
            controllerStrings = VaultHostWording.controller.copy(autoLockSaveFailed = words.saveFailed))
    }
}
