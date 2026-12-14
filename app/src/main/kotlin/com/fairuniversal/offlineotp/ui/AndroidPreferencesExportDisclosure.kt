package com.fairuniversal.offlineotp.ui

import android.content.Context
import com.fairuniversal.offlineotp.R
import com.fairuniversal.offlineotp.Utilities.VaultSession
import com.fairuniversal.offlineotp.ui.portable.PreferencesExportDisclosure
import com.fairuniversal.offlineotp.ui.portable.PreferencesExportDisclosurePort

/** Android's codec supports saved-password export; common code owns opt-in and session consent. */
object AndroidPreferencesExportDisclosure {
    fun disclosure(context: Context, isAuthorized: () -> Boolean) = PreferencesExportDisclosure(
        object : PreferencesExportDisclosurePort {
            override fun generation() = VaultSession.generation()
            override fun authorized() = isAuthorized() && VaultSession.getKey() != null
            override fun canExportSavedPassword() = true
        }, context.getString(R.string.preferences_export_question), context.getString(R.string.preferences_export_question_detail))
}
