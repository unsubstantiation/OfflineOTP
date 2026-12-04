package com.fairuniversal.offlineotp.Utilities

import android.content.Context
import android.content.SharedPreferences
import com.fairuniversal.offlineotp.R

/** Preference persistence without inflating legacy Android preference widgets.
 *
 * Keep the file name and defaults marker used by the former framework manager. Existing
 * installations must see the same values; defaults never overwrite an existing credential.
 */
object AppPreferences {
    @JvmStatic
    fun getDefaultSharedPreferences(context: Context): SharedPreferences =
        context.getSharedPreferences(context.getPackageName() + "_preferences", Context.MODE_PRIVATE)

    /** The defaults mirror preferences.xml, checked by test_app_preferences.py. No views or keys are created. */
    @JvmStatic
    fun setDefaultValues(context: Context, resourceId: Int, readAgain: Boolean) {
        require(resourceId == R.xml.preferences)
        val marker = context.getSharedPreferences("_has_set_default_values", Context.MODE_PRIVATE)
        synchronized(this) {
            if (!readAgain && marker.getBoolean("_has_set_default_values", false)) return
            if (applyDefaults(context, getDefaultSharedPreferences(context))) {
                marker.edit().putBoolean("_has_set_default_values", true).commit()
            }
        }
    }

    private fun applyDefaults(context: Context, store: SharedPreferences): Boolean {
        val editor = store.edit()
        fun putString(id: Int, value: String) {
            val key = context.getString(id)
            if (!store.contains(key)) editor.putString(key, value)
        }
        fun putBoolean(id: Int, value: Boolean) {
            val key = context.getString(id)
            if (!store.contains(key)) editor.putBoolean(key, value)
        }
        fun putInt(id: Int, value: Int) {
            val key = context.getString(id)
            if (!store.contains(key)) editor.putInt(key, value)
        }
        fun putStringSet(id: Int, value: Set<String>) {
            val key = context.getString(id)
            if (!store.contains(key)) editor.putStringSet(key, value)
        }
        putInt(R.string.settings_key_tap_to_reveal_timeout, context.resources.getInteger(R.integer.settings_default_tap_to_reveal_timeout))
        putBoolean(R.string.settings_key_biometric_enabled, false)
        putString(R.string.settings_key_encryption, context.getString(R.string.settings_default_encryption))
        putStringSet(R.string.settings_key_panic, context.resources.getStringArray(R.array.settings_empty_array).toSet())
        putBoolean(R.string.settings_key_relock_screen_off, true)
        putBoolean(R.string.settings_key_relock_background, false)
        putBoolean(R.string.settings_key_hide_in_app_switcher, false)
        putBoolean(R.string.settings_key_auth_inactivity, true)
        putInt(R.string.settings_key_auth_inactivity_delay, context.resources.getInteger(R.integer.settings_default_auth_inactivity_delay))
        putBoolean(R.string.settings_key_block_accessibility, false)
        putBoolean(R.string.settings_key_block_autofill, false)
        putBoolean(R.string.settings_key_auto_unlock_after_autofill, false)
        putString(R.string.settings_key_lang, context.getString(R.string.settings_default_lang))
        putString(R.string.settings_key_theme_mode, context.getString(R.string.settings_default_theme_mode))
        putBoolean(R.string.settings_key_theme_black_auto, false)
        putString(R.string.settings_key_theme, context.getString(R.string.settings_default_theme))
        putString(R.string.settings_key_card_layout, context.getString(R.string.settings_default_card_layout))
        putString(R.string.settings_key_tap_single, context.getString(R.string.settings_default_tap_single))
        putString(R.string.settings_key_tap_double, context.getString(R.string.settings_default_tap_double))
        putBoolean(R.string.settings_key_show_prev_token, true)
        putInt(R.string.settings_key_label_size, context.resources.getInteger(R.integer.settings_default_label_size))
        putString(R.string.settings_key_label_display, context.getString(R.string.settings_default_label_display))
        putString(R.string.settings_key_thumbnail_size, context.getString(R.string.settings_default_thumbnail_size))
        putString(R.string.settings_key_split_group_size, context.getString(R.string.settings_default_split_group_size))
        putString(R.string.settings_key_tag_functionality, context.getString(R.string.settings_default_tag_functionality))
        putBoolean(R.string.settings_key_minimize_on_copy, false)
        // The array is the multi-select's own default in preferences.xml, and a guard pins it to the
        // Constants.SearchIncludes catalog, so a new field cannot be left out of a fresh vault.
        putStringSet(R.string.settings_key_search_includes, context.resources.getStringArray(R.array.settings_defaults_search_includes).toSet())
        putBoolean(R.string.settings_key_label_highlight_token, true)
        putBoolean(R.string.settings_key_hide_global_timeout, false)
        putBoolean(R.string.settings_key_hide_issuer, false)
        putBoolean(R.string.settings_key_show_individual_timeouts, false)
        putBoolean(R.string.settings_key_focus_search_on_start, false)
        putBoolean(R.string.settings_key_enable_android_backup_service, false)
        putBoolean(R.string.settings_key_backup_append_date_time, true)
        putBoolean(R.string.settings_key_backup_ask, true)
        putString(R.string.settings_key_auto_backup_password_enc, context.getString(R.string.settings_default_auto_backup_password_enc))
        putString(R.string.settings_key_auto_backup_keep, "0")
        putStringSet(R.string.settings_key_backup_broadcasts, context.resources.getStringArray(R.array.settings_empty_array).toSet())
        return editor.commit()
    }
}
