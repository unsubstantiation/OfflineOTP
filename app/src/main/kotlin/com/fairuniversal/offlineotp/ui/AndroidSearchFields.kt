package com.fairuniversal.offlineotp.ui

import android.content.Context
import com.fairuniversal.offlineotp.R
import com.fairuniversal.offlineotp.Utilities.Constants
import com.fairuniversal.offlineotp.Utilities.Settings
import com.fairuniversal.offlineotp.Utilities.VaultSession
import com.fairuniversal.offlineotp.Utilities.setSearchValues
import com.fairuniversal.offlineotp.ui.portable.SearchFieldsFlow
import com.fairuniversal.offlineotp.ui.portable.SearchFieldsPort
import com.fairuniversal.offlineotp.ui.portable.VaultHostWording

/** Android resource, enum-storage and session adapters; no dialog schema or selection policy. */
object AndroidSearchFields {
    fun flow(context: Context, settings: Settings, isAuthorized: () -> Boolean): SearchFieldsFlow {
        val generation = VaultSession.generation()
        val words = VaultHostWording.surface
        return SearchFieldsFlow(object : SearchFieldsPort {
            override fun generation(): Long = VaultSession.generation()
            override fun authorized(): Boolean = VaultSession.isCurrent(generation) &&
                VaultSession.getKey() != null && isAuthorized()
            override fun save(selection: List<String>): Boolean = synchronized(VaultSession.MutationLock) {
                if (!authorized()) return@synchronized false
                val values = selection.map { name ->
                    Constants.SearchIncludes.values().firstOrNull { it.name == name } ?: return@synchronized false
                }
                settings.setSearchValues(context, values)
            }
        }, settings.getSearchValues().map { it.name },
            surfaceStrings = words.copy(preferences = words.preferences.copy(
                searchTitle = context.getString(R.string.settings_title_search_includes),
                searchIntro = context.getString(R.string.settings_desc_search_includes),
                searchAccount = context.getString(R.string.label_label),
                searchIssuer = context.getString(R.string.label_issuer)
            )),
            controllerStrings = VaultHostWording.controller.copy(
                searchSettingsSaveFailed = context.getString(R.string.settings_save_failed)
            ))
    }
}
