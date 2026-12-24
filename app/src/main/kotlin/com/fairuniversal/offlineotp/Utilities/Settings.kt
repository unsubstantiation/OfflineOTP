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

package com.fairuniversal.offlineotp.Utilities

import android.content.Context
import android.content.SharedPreferences
import android.content.res.Configuration
import android.net.Uri
import android.os.Build
import android.util.Base64

import com.fairuniversal.offlineotp.R

import java.nio.charset.StandardCharsets
import java.util.Collections
import java.util.Locale
import javax.crypto.SecretKey

/**
 * Typed accessors for the app's [SharedPreferences], addressed by string resource ID.
 *
 * Finishes a staged vault transaction on construction, so no setting is read ahead of its vault.
 */
open class Settings(private val context: Context) {
    private val settings: SharedPreferences = AppPreferences.getDefaultSharedPreferences(context)

    init {
        DatabaseHelper.recoverPendingDatabase(context)
    }

    private fun getResString(resId: Int): String {
        return context.getString(resId)
    }

    private fun getResInt(resId: Int): Int {
        return context.resources.getInteger(resId)
    }

    private fun getString(keyId: Int, defaultId: Int): String {
        return getString(keyId, getResString(defaultId))
    }

    /** Reads a string preference with a non-null fallback. */
    private fun getString(keyId: Int, defaultValue: String): String {
        return settings.getString(getResString(keyId), defaultValue)!!
    }

    private fun getStringSet(keyId: Int, defaultValue: Set<String>): Set<String> {
        return settings.getStringSet(getResString(keyId), defaultValue)!!
    }

    open fun getBoolean(keyId: Int, defaultValue: Boolean): Boolean {
        return settings.getBoolean(getResString(keyId), defaultValue)
    }

    private fun getInt(keyId: Int, defaultId: Int): Int {
        return settings.getInt(getResString(keyId), getResInt(defaultId))
    }

    private fun getIntValue(keyId: Int, defaultValue: Int): Int {
        return settings.getInt(getResString(keyId), defaultValue)
    }

    private fun getLong(keyId: Int, defaultValue: Long): Long {
        return settings.getLong(getResString(keyId), defaultValue)
    }

    open fun setBoolean(keyId: Int, value: Boolean) {
        settings.edit()
            .putBoolean(getResString(keyId), value)
            .apply()
    }

    private fun setString(keyId: Int, value: String) {
        settings.edit()
            .putString(getResString(keyId), value)
            .apply()
    }

    /** Removes the entry with the given key. */
    private fun remove(keyId: Int) {
        settings.edit()
            .remove(getResString(keyId))
            .apply()
    }

    /** Resets every setting. The vault, which carries its own credentials, stays set up. */
    open fun clear() {
        synchronized(DatabaseHelper.DatabaseFileLock) {
            if (!DatabaseHelper.recoverPendingDatabase(context)) return
            val setupComplete = isSetupComplete()
            val editor = settings.edit().clear()
            editor.putBoolean(getResString(R.string.settings_key_setup_complete), setupComplete)
            if (!editor.commit()) return

            AppPreferences.setDefaultValues(context, true)
        }
    }

    /** The store host transactions commit to. */
    open fun preferenceStore(): SharedPreferences = settings

    /** Lets a listener react to changed preference values. */
    open fun registerPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener) {
        settings.registerOnSharedPreferenceChangeListener(listener)
    }

    /** Stops delivering preference changes to the listener. */
    open fun unregisterPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener) {
        settings.unregisterOnSharedPreferenceChangeListener(listener)
    }

    /** True if either single or double tap is set to reveal. */
    open fun getTapToReveal(): Boolean {
        return getTapSingle() == Constants.TapMode.REVEAL || getTapDouble() == Constants.TapMode.REVEAL
    }

    open fun getTapToRevealTimeout(): Int {
        return getInt(R.string.settings_key_tap_to_reveal_timeout, R.integer.settings_default_tap_to_reveal_timeout)
    }

    /**
     * The single preference commit paired with a staged vault transaction.
     *
     * [backupPasswordRecord] is the separate backup password re-sealed under the replacement key;
     * without it a rekey would leave a record that no key can open any more.
     */
    open fun commitVaultSettings(transaction: String, initialize: Boolean, backupPasswordRecord: String? = null): Boolean {
        val editor = settings.edit().putString(DatabaseHelper.TRANSACTION_ID, transaction)
        // Existing hardware/biometric wrappers contain the previous vault key; require re-enrollment.
        HardwareUnlockStore.clearOnVaultChange(editor)
        BiometricKeyStore.clearOnVaultChange(editor)
        if (backupPasswordRecord != null)
            editor.putString(getResString(R.string.settings_key_backup_password_enc), backupPasswordRecord)
        if (initialize) editor.putBoolean(getResString(R.string.settings_key_setup_complete), true)
        return editor.commit()
    }

    /** Whether first-run setup created a vault. A vault file copied onto a new install counts too. */
    open fun isSetupComplete(): Boolean =
        DatabaseHelper.hasPortableVault(context) || getBoolean(R.string.settings_key_setup_complete, false)

    open fun getPanicResponse(): Set<String> {
        return getStringSet(R.string.settings_key_panic, Collections.emptySet())
    }

    open fun getRelockOnScreenOff(): Boolean {
        return getBoolean(R.string.settings_key_relock_screen_off, true)
    }

    open fun getRelockOnBackground(): Boolean {
        return getBoolean(R.string.settings_key_relock_background, false)
    }

    open fun getBlockAccessibility(): Boolean {
        return getBoolean(R.string.settings_key_block_accessibility, false)
    }

    open fun setLocale(locale: String) {
        setString(R.string.settings_key_lang, locale)
    }

    open fun getLocale(): Locale {
        val lang = getString(R.string.settings_key_lang, R.string.settings_default_lang)

        return if (lang == "system") {
            Tools.getSystemLocale()
        } else {
            val splitLang = lang.split("_")

            if (splitLang.size > 1) {
                Locale(splitLang[0], splitLang[1])
            } else {
                Locale(lang)
            }
        }
    }

    /** The window theme for the appearance the Compose surfaces paint, so the two cannot disagree. */
    open fun getTheme(): Int = when (getComposeAppearance()) {
        com.fairuniversal.offlineotp.ui.theme.ForestAppearance.Light -> R.style.AppTheme_Light_NoActionBar
        com.fairuniversal.offlineotp.ui.theme.ForestAppearance.Black -> R.style.AppTheme_Black_NoActionBar
        else -> R.style.AppTheme_Dark_NoActionBar
    }

    /** The stored pair resolved through the shared rule against this configuration's night mode. */
    open fun getComposeAppearance(): com.fairuniversal.offlineotp.ui.theme.ForestAppearance {
        val (themeName, blackInAuto) = currentPortableAppearance(context)
        val systemDark = (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES
        return com.fairuniversal.offlineotp.ui.theme.resolveForestAppearance(
            com.fairuniversal.offlineotp.ui.theme.forestAppearanceFrom(themeName),
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && blackInAuto, systemDark)
    }

    /**
     * Publishes this configuration onto the shared Compose theme state, before any Compose host
     * mounts. The follow-the-OS case publishes `System` plus the black-in-auto flag — the same
     * pair the desktop and the iPhone publish — so the shared `ForestTheme` resolves black-when-
     * dark and the surfaces repaint when the OS flips; the fixed cases publish the pre-resolved
     * appearance. [getComposeAppearance] stays the pre-resolved peer for callers that need the
     * scheme the window is painted with.
     */
    open fun selectComposeAppearance() {
        val (themeName, blackInAuto) = currentPortableAppearance(context)
        com.fairuniversal.offlineotp.ui.theme.ForestThemeState.applyStored(themeName,
            themeName == "system" && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && blackInAuto)
    }

    open fun getLabelSize(): Int {
        return getInt(R.string.settings_key_label_size, R.integer.settings_default_label_size)
    }

    /**
     * The fields a search covers. A vault that has never narrowed this search covers every field the
     * settings screen offers — the same answer the desktop and the Apple host give, where this used to
     * be a resource copy of the list. The catalog is [Constants.SearchIncludes]
     * itself, so a field added to the enum cannot be left out of the default again.
     */
    open fun getSearchValues(): List<Constants.SearchIncludes> {
        val stringValues = getStringSet(
            R.string.settings_key_search_includes,
            Constants.SearchIncludes.values().map { it.name.lowercase() }.toSet()
        )

        val values = stringValues.mapNotNull { value ->
            PreferenceTokens.parseOrNull(Constants.SearchIncludes.values(), value)
        }.distinct()
        return values.ifEmpty { Constants.SearchIncludes.values().toList() }
    }

    open fun getCardLayout(): Constants.CardLayouts {
        val stringValue = getString(R.string.settings_key_card_layout, R.string.settings_default_card_layout)
        return PreferenceTokens.parse(Constants.CardLayouts.values(), stringValue, Constants.CardLayouts.DEFAULT)
    }

    open fun getBackupAsk(): Boolean {
        return getBoolean(R.string.settings_key_backup_ask, true)
    }

    /** The separate backup password, sealed under the vault key and readable only while unlocked. */
    open fun getBackupPasswordEnc(): String {
        val base64Password = getString(R.string.settings_key_backup_password_enc, "")
        if (base64Password.isEmpty()) return ""
        val vaultKey = VaultSession.getKey() ?: return ""
        val generation = VaultSession.generation()
        fun admitted(value: String): String = synchronized(VaultSession.MutationLock) {
            if (VaultSession.isCurrent(generation) && VaultSession.getKey() === vaultKey) value else ""
        }
        try {
            if (!base64Password.startsWith(BACKUP_PASSWORD_FORMAT)) return ""
            val encrypted = Base64.decode(base64Password.removePrefix(BACKUP_PASSWORD_FORMAT), Base64.URL_SAFE)
            val plain = try { AutomaticBackupCredentialCodec.open(vaultKey, encrypted) } finally { encrypted.fill(0) }
            try { return admitted(plain.decodeToString(throwOnInvalidSequence = true)) } finally { plain.fill(0) }
        } catch (_: Exception) {
            return ""
        }
    }

    /** Seals [value] under the current vault key; an empty value clears the record. */
    open fun setBackupPassword(value: String): Boolean {
        if (!com.fairuniversal.offlineotp.ui.portable.BackupPasswordPolicy.valid(value, value)) return false
        return try {
            if (value.isEmpty()) return settings.edit().putString(getResString(R.string.settings_key_backup_password_enc), "").commit()
            val key = VaultSession.getKey() ?: return false
            val generation = VaultSession.generation()
            val record = sealBackupPassword(key, value)
            synchronized(VaultSession.MutationLock) {
                if (!VaultSession.isCurrent(generation) || VaultSession.getKey() !== key) return false
                settings.edit().putString(getResString(R.string.settings_key_backup_password_enc), record).commit()
            }
        } catch (_: Exception) { false }
    }

    /** The stored form of the separate backup password under [key]. */
    open fun sealBackupPassword(key: SecretKey, value: String): String {
        val plain = value.toByteArray(StandardCharsets.UTF_8)
        val encrypted = try { AutomaticBackupCredentialCodec.seal(key, plain) } finally { plain.fill(0) }
        return try { BACKUP_PASSWORD_FORMAT + Base64.encodeToString(encrypted, Base64.URL_SAFE) } finally { encrypted.fill(0) }
    }

    open fun disableAutomaticBackups() {
        settings.edit().putString(getResString(R.string.settings_key_auto_backup_password_enc), "off").commit()
    }

    open fun getTokenSplitGroupSize(): Int {
        // Stored as a String because ListPreference entryValues cannot be an integer array
        return getString(R.string.settings_key_split_group_size, R.string.settings_default_split_group_size)
            .trim().toIntOrNull()?.takeIf { it == 0 || it == 2 || it == 3 } ?: 3
    }

    open fun getScreenshotsEnabled(): Boolean {
        return getBoolean(R.string.settings_key_enable_screenshot, false)
    }

    /** Whether the app switcher should show a blank card instead of a screenshot of the app. */
    open fun getHideInAppSwitcher(): Boolean {
        return getBoolean(R.string.settings_key_hide_in_app_switcher, false)
    }

    open fun getIsAppendingDateTimeToBackups(): Boolean {
        return getBoolean(R.string.settings_key_backup_append_date_time, true)
    }

    open fun getAuthInactivityDelay(): Int {
        // Must match the preference's own default: a hardcoded 0 here would silently disable
        // the timer whenever the XML defaults had not been written yet.
        val defaultValue = context.resources.getInteger(R.integer.settings_default_auth_inactivity_delay)
        return getIntValue(R.string.settings_key_auth_inactivity_delay, defaultValue)
    }

    open fun getAuthInactivity(): Boolean {
        return getBoolean(R.string.settings_key_auth_inactivity, true)
    }

    open fun isMinimizeAppOnCopyEnabled(): Boolean {
        return getBoolean(R.string.settings_key_minimize_on_copy, false)
    }

    /** The auto-backup mode for the encrypted backups. */
    private fun getAutoBackupEncryptedSetting(): Constants.AutoBackup {
        val stringValue = getString(R.string.settings_key_auto_backup_password_enc, R.string.settings_default_auto_backup_password_enc)
        return Constants.AutoBackup.valueOf(stringValue.uppercase(Locale.ENGLISH))
    }

    open fun getAutoBackupEncryptedPasswordsEnabled(): Boolean {
        return getAutoBackupEncryptedSetting() != Constants.AutoBackup.OFF
    }

    open fun getAutoBackupEncryptedFullEnabled(): Boolean {
        return getAutoBackupEncryptedSetting() == Constants.AutoBackup.ALL_EDITS
    }

    /**
     * How many automatic backups the folder keeps; `0` (the default) keeps everything.
     *
     * A stored value that is not a number, or one outside [BackupRetention.MAX_KEEP], reads as
     * `0` rather than asking the pruner to interpret it — retaining is always the safe direction.
     */
    open fun getAutoBackupKeepCount(): Int {
        val stored = try {
            getString(R.string.settings_key_auto_backup_keep, "0").trim().toIntOrNull()
        } catch (_: RuntimeException) {
            null
        } ?: return BackupRetention.DEFAULT_KEEP
        return BackupRetention.normalizeKeep(stored)
    }

    open fun isHighlightTokenOptionEnabled(): Boolean {
        return getBoolean(R.string.settings_key_label_highlight_token, true)
    }

    open fun isHideGlobalTimeoutEnabled(): Boolean {
        return getBoolean(R.string.settings_key_hide_global_timeout, false)
    }

    open fun isShowIndividualTimeoutsEnabled(): Boolean {
        return getBoolean(R.string.settings_key_show_individual_timeouts, false)
    }

    open fun isFocusSearchOnStartEnabled(): Boolean {
        return getBoolean(R.string.settings_key_focus_search_on_start, false)
    }

    open fun isHideIssuerEnabled(): Boolean {
        return getBoolean(R.string.settings_key_hide_issuer, false)
    }

    open fun getTapSingle(): Constants.TapMode {
        val singleTap = getString(R.string.settings_key_tap_single, R.string.settings_default_tap_single)
        return PreferenceTokens.parse(Constants.TapMode.values(), singleTap, Constants.TapMode.NOTHING)
    }

    open fun getTapDouble(): Constants.TapMode {
        val doubleTap = getString(R.string.settings_key_tap_double, R.string.settings_default_tap_double)
        return PreferenceTokens.parse(Constants.TapMode.values(), doubleTap, Constants.TapMode.NOTHING)
    }

    open fun setBackupLocation(uri: Uri) {
        setString(R.string.settings_key_backup_location, uri.toString())
    }

    open fun getBackupLocation(): Uri {
        return Uri.parse(getString(R.string.settings_key_backup_location, ""))
    }

    open fun isBackupLocationSet(): Boolean {
        return getString(R.string.settings_key_backup_location, "").isNotEmpty()
    }

    open fun getBlockAutofill(): Boolean {
        return getBoolean(R.string.settings_key_block_autofill, false)
    }

    open fun getAutoUnlockAfterAutofill(): Boolean {
        return getBoolean(R.string.settings_key_auto_unlock_after_autofill, false)
    }

    open fun getLabelDisplay(): Constants.LabelDisplay {
        val labelDisplay = getString(R.string.settings_key_label_display, R.string.settings_default_label_display)
        return PreferenceTokens.parse(Constants.LabelDisplay.values(), labelDisplay, Constants.LabelDisplay.TRUNCATE)
    }

    open fun getShowPrevToken(): Boolean {
        return getBoolean(R.string.settings_key_show_prev_token, true)
    }

    private companion object {
        /** Format tag of the separate backup password record. */
        const val BACKUP_PASSWORD_FORMAT = "vault-abp1:"
    }
}
