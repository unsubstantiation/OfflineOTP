package com.fairuniversal.offlineotp.ui

import android.content.Context
import com.fairuniversal.offlineotp.R
import com.fairuniversal.offlineotp.Utilities.Settings
import com.fairuniversal.offlineotp.Utilities.VaultSession
import com.fairuniversal.offlineotp.Utilities.applyRevealTimeout
import com.fairuniversal.offlineotp.ui.portable.NumericSettingsFlow
import com.fairuniversal.offlineotp.ui.portable.NumericSettingsPort
import com.fairuniversal.offlineotp.ui.portable.NumericSettingsSchema
import com.fairuniversal.offlineotp.ui.portable.NumericSettingsStrings

/** Reveal preference storage, resource lookup and session/window ownership only. */
object AndroidNumericSettings {
    fun revealTimeout(context: Context, settings: Settings, isAuthorized: () -> Boolean): NumericSettingsFlow {
        val epoch = VaultSession.generation()
        return NumericSettingsFlow(NumericSettingsSchema.REVEAL_TIMEOUT, object : NumericSettingsPort {
            override fun generation() = VaultSession.generation()
            override fun authorized() = isAuthorized() && VaultSession.isCurrent(epoch) && VaultSession.getKey() != null
            override fun read() = settings.getTapToRevealTimeout()
            override fun save(value: Int): Boolean = synchronized(VaultSession.MutationLock) {
                authorized() && settings.applyRevealTimeout(context, value)
            }
        }, NumericSettingsStrings(context.getString(R.string.settings_title_tap_to_reveal_timeout),
            context.getString(R.string.settings_desc_tap_to_reveal_timeout),
            save = context.getString(R.string.button_ok), cancel = context.getString(R.string.button_cancel),
            saveFailed = context.getString(R.string.settings_save_failed)))
    }
}
