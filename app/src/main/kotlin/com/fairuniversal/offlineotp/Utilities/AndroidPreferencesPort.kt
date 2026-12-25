package com.fairuniversal.offlineotp.Utilities

import android.content.Context
import com.fairuniversal.offlineotp.R
import com.fairuniversal.offlineotp.ui.portable.PortableCardDisplaySelection
import com.fairuniversal.offlineotp.ui.portable.PortableCardLayout
import com.fairuniversal.offlineotp.ui.portable.PortableLabelDisplay
import com.fairuniversal.offlineotp.ui.portable.PortableTapMode

import java.util.Collections
import java.util.Locale

/**
 * Adapts the app's `SharedPreferences` to [PreferencesExport.SettingsPort].
 *
 * The port is deliberately narrow, and this class is where the platform's own knowledge stays:
 * a value is read in the type the catalog declares, never "whatever was stored". A key whose stored
 * value is of another type reads as absent instead of being coerced, because the export must not
 * invent a setting that the app itself would not read back the same way.
 *
 * The backup password is the one value that is not plain preference text — it is sealed under the
 * vault key — so it goes through [Settings.getBackupPasswordEnc]/`setBackupPassword`
 * rather than the generic path. That is also why it is the only secret the export can carry.
 */
class AndroidPreferencesPort(
    context: Context,
    private val settings: Settings = Settings(context)
) : PreferencesExport.SettingsPort {

    /** The same store [com.fairuniversal.offlineotp.Utilities.AppPreferences] hands to [Settings]. */
    private val store = AppPreferences.getDefaultSharedPreferences(context)

    override fun storedKeys(): Set<String> = all().keys.mapNotNull { it }.toSet()

    /**
     * The whole store. The platform's `getAll()` is non-null; the sandbox stub types it nullable, so
     * the null case is absorbed once here rather than at each call site.
     */
    private fun all(): Map<String, *> = store.getAll() ?: emptyMap<String, Any>()

    override fun read(key: String): PreferencesExport.Value? {
        if (!store.contains(key)) return null
        val raw = all()[key] ?: return null
        return when (PreferencesExport.setting(key)?.kind) {
            PreferencesExport.Kind.BOOLEAN -> (raw as? Boolean)?.let { PreferencesExport.Value.Bool(it) }
            PreferencesExport.Kind.INTEGER -> (raw as? Int)?.let { PreferencesExport.Value.IntValue(it) }
            PreferencesExport.Kind.STRING -> (raw as? String)?.let { PreferencesExport.Value.Text(it) }
            PreferencesExport.Kind.STRING_SET -> (raw as? Set<*>)
                ?.mapNotNull { it as? String }
                ?.takeIf { it.size == (raw as Set<*>).size }
                ?.let { PreferencesExport.Value.TextSet(it.sorted()) }
            else -> null
        }
    }

    override fun readBackupPassword(): String? = settings.getBackupPasswordEnc().ifEmpty { null }

    override fun write(key: String, value: PreferencesExport.Value) {
        val editor = store.edit()
        when (val kind = PreferencesExport.setting(key)?.kind) {
            PreferencesExport.Kind.BOOLEAN -> {
                val typed = value as? PreferencesExport.Value.Bool
                    ?: throw IllegalArgumentException("$key is not a boolean")
                editor.putBoolean(key, typed.value)
            }
            PreferencesExport.Kind.INTEGER -> {
                val typed = value as? PreferencesExport.Value.IntValue
                    ?: throw IllegalArgumentException("$key is not an integer")
                editor.putInt(key, typed.value)
            }
            PreferencesExport.Kind.STRING, PreferencesExport.Kind.SECRET -> {
                val typed = value as? PreferencesExport.Value.Text
                    ?: throw IllegalArgumentException("$key is not text")
                // The backup password stays sealed under the vault key; it never lands in the prefs as
                // plaintext, which is why it is written through Settings rather than the editor.
                if (kind == PreferencesExport.Kind.SECRET) {
                    if (!settings.setBackupPassword(typed.value)) {
                        throw IllegalStateException("The backup password could not be re-encrypted")
                    }
                    return
                }
                editor.putString(key, typed.value)
            }
            PreferencesExport.Kind.STRING_SET -> {
                val typed = value as? PreferencesExport.Value.TextSet
                    ?: throw IllegalArgumentException("$key is not a set")
                editor.putStringSet(key, Collections.unmodifiableSet(LinkedHashSet(typed.values)))
            }
            PreferencesExport.Kind.DEVICE_BOUND -> throw IllegalArgumentException("$key never leaves this device")
            null -> throw IllegalArgumentException("$key has no portable meaning")
        }
        editor.apply()
    }
}

/** Persists the active search-field set (`label`, `issuer`); requires at least one field. */
fun Settings.setSearchValues(context: Context, values: Collection<Constants.SearchIncludes>): Boolean {
    val normalized = values
        .map { it.name.lowercase(Locale.ROOT) }
        .toCollection(LinkedHashSet())
    if (normalized.isEmpty()) return false
    return AppPreferences.getDefaultSharedPreferences(context).edit()
        .putStringSet(context.getString(R.string.settings_key_search_includes), normalized)
        .commit()
}

/** Current inactivity auto-lock timeout in seconds, or `0` when inactivity relocking is disabled. */
fun Settings.currentAutoLockSeconds(): Int {
    return if (!getAuthInactivity()) 0 else getAuthInactivityDelay().coerceAtLeast(0)
}

/** Persists the shared [com.fairuniversal.offlineotp.ui.vault.AutoLockDialog] selection. */
fun Settings.applyAutoLockSettings(
    context: Context,
    seconds: Int,
    relockOnBackground: Boolean = getRelockOnBackground()
): Boolean {
    val editor = AppPreferences.getDefaultSharedPreferences(context).edit()
    editor.putBoolean(context.getString(R.string.settings_key_relock_background), relockOnBackground)
    if (seconds <= 0) {
        editor.putBoolean(context.getString(R.string.settings_key_auth_inactivity), false)
    } else {
        val rawMin = context.resources.getInteger(R.integer.settings_auth_min_inactivity_delay)
        val rawMax = context.resources.getInteger(R.integer.settings_auth_max_inactivity_delay)
        val minDelay = if (rawMin in 1..rawMax) rawMin else 10
        val maxDelay = if (rawMin in 1..rawMax) rawMax else 3600
        val clamped = seconds.coerceIn(minDelay, maxDelay)
        editor.putBoolean(context.getString(R.string.settings_key_auth_inactivity), true)
        editor.putInt(context.getString(R.string.settings_key_auth_inactivity_delay), clamped)
    }
    return editor.commit()
}

/** Projects Android's stored card display & interaction preferences into the shared selection DTO. */
fun Settings.currentCardDisplaySelection(context: Context): PortableCardDisplaySelection {
    val layout = when (getCardLayout()) {
        Constants.CardLayouts.COMPACT -> PortableCardLayout.COMPACT
        Constants.CardLayouts.FULL -> PortableCardLayout.FULL
        Constants.CardLayouts.DEFAULT -> PortableCardLayout.DEFAULT
    }
    val labelDisplay = when (getLabelDisplay()) {
        Constants.LabelDisplay.SCROLL -> PortableLabelDisplay.SCROLL
        Constants.LabelDisplay.MULTILINE -> PortableLabelDisplay.MULTILINE
        Constants.LabelDisplay.TRUNCATE -> PortableLabelDisplay.TRUNCATE
    }
    val store = AppPreferences.getDefaultSharedPreferences(context)
    val defaultThumb = context.getString(R.string.settings_default_thumbnail_size).trim()
    val rawThumb = (store.getString(
        context.getString(R.string.settings_key_thumbnail_size),
        defaultThumb
    ) ?: defaultThumb).trim()
    val parsedThumbDp = rawThumb.removeSuffix("dp").toIntOrNull()
    val showThumbnails = parsedThumbDp == null || parsedThumbDp > 0
    val customThumbDp = when {
        !showThumbnails -> 0
        rawThumb == defaultThumb || parsedThumbDp == null -> 0
        else -> PortableCardLayout.normalizeThumbnailSizeDp(parsedThumbDp)
    }
    val groupSize = com.fairuniversal.offlineotp.ui.portable.CardDisplayFields.storedGroupSize(getTokenSplitGroupSize())
    return PortableCardDisplaySelection(
        layout = layout,
        hideIssuer = isHideIssuerEnabled(),
        showPreviousToken = getShowPrevToken(),
        tokenGroupSize = groupSize,
        showIndividualCountdowns = isShowIndividualTimeoutsEnabled(),
        labelDisplay = labelDisplay,
        showThumbnails = showThumbnails,
        // 0 means "no explicit size" and anything else is clamped into the band: the shared rule,
        // the same one the desktop client reads through. Clamping to 12 first turned an imported
        // "default" into an explicit 12 sp, which the card display dialog then offered (12 is not
        // even one of its options) while the cards rendered at the phone default of 18.
        labelSizeSp = PortableTapMode.normalizeLabelSizeSp(getLabelSize()),
        highlightExpiringTokens = isHighlightTokenOptionEnabled(),
        tapSingle = getTapSingle(),
        tapDouble = getTapDouble(),
        hideGlobalTimeout = isHideGlobalTimeoutEnabled(),
        tapToRevealTimeoutSeconds = PortableTapMode.normalizeRevealTimeoutSeconds(getTapToRevealTimeout()),
        thumbnailSizeDp = customThumbDp,
        focusSearchOnStart = isFocusSearchOnStartEnabled(),
        minimizeOnCopy = isMinimizeAppOnCopyEnabled()
    )
}

/** Atomically commits a [PortableCardDisplaySelection] from the shared card display dialog. */
fun Settings.applyCardDisplaySelection(
    context: Context,
    selection: PortableCardDisplaySelection
): Boolean {
    if (!com.fairuniversal.offlineotp.ui.portable.CardDisplayFields.valid(selection)) return false
    val splitSize = (selection.tokenGroupSize ?: 3).let {
        if (it == 0 || it == 2 || it == 3) it else 3
    }
    val resolvedLabelSp = if (selection.labelSizeSp <= 0) {
        context.resources.getInteger(R.integer.settings_default_label_size)
    } else {
        PortableTapMode.normalizeLabelSizeSp(selection.labelSizeSp)
    }
    val resolvedThumb = when {
        !selection.showThumbnails -> "0dp"
        selection.thumbnailSizeDp <= 0 -> context.getString(R.string.settings_default_thumbnail_size)
        else -> "${PortableCardLayout.normalizeThumbnailSizeDp(selection.thumbnailSizeDp)}dp"
    }
    val resolvedRevealTimeout = PortableTapMode.normalizeRevealTimeoutSeconds(selection.tapToRevealTimeoutSeconds)
    return AppPreferences.getDefaultSharedPreferences(context).edit()
        .putString(context.getString(R.string.settings_key_card_layout), selection.layout.name.lowercase(Locale.ROOT))
        .putBoolean(context.getString(R.string.settings_key_hide_issuer), selection.hideIssuer)
        .putBoolean(context.getString(R.string.settings_key_show_prev_token), selection.showPreviousToken)
        .putString(context.getString(R.string.settings_key_split_group_size), splitSize.toString())
        .putBoolean(context.getString(R.string.settings_key_show_individual_timeouts), selection.showIndividualCountdowns)
        .putString(context.getString(R.string.settings_key_label_display), selection.labelDisplay.name.lowercase(Locale.ROOT))
        .putString(context.getString(R.string.settings_key_thumbnail_size), resolvedThumb)
        .putInt(context.getString(R.string.settings_key_label_size), resolvedLabelSp)
        .putBoolean(context.getString(R.string.settings_key_label_highlight_token), selection.highlightExpiringTokens)
        .putString(context.getString(R.string.settings_key_tap_single), selection.tapSingle.name)
        .putString(context.getString(R.string.settings_key_tap_double), selection.tapDouble.name)
        .putBoolean(context.getString(R.string.settings_key_hide_global_timeout), selection.hideGlobalTimeout)
        .putInt(context.getString(R.string.settings_key_tap_to_reveal_timeout), resolvedRevealTimeout)
        .putBoolean(context.getString(R.string.settings_key_focus_search_on_start), selection.focusSearchOnStart)
        .putBoolean(context.getString(R.string.settings_key_minimize_on_copy), selection.minimizeOnCopy)
        .commit()
}

private val PORTABLE_APPEARANCE_LOCK = Any()

/** The appearance pair every client stores: `ui_theme` and its `ui_theme_black_auto` sibling. */
fun Settings.currentPortableAppearance(context: Context): Pair<String, Boolean> =
    synchronized(PORTABLE_APPEARANCE_LOCK) {
        val store = AppPreferences.getDefaultSharedPreferences(context)
        com.fairuniversal.offlineotp.ui.portable.PortableAppearance.value(
            store.getString(PreferencesExport.UI_THEME, null)) to
            store.getBoolean(PreferencesExport.UI_THEME_BLACK_AUTO, false)
    }

/** The `ui_theme` value. */
fun Settings.getPortableAppearanceTheme(context: Context): String = currentPortableAppearance(context).first

/** The black-in-auto sibling; meaningful only while the theme is `system`. */
fun Settings.getPortableAppearanceBlackAuto(context: Context): Boolean = currentPortableAppearance(context).second

/** Writes the portable pair; one value in, one value out, never a half-updated window. */
fun Settings.applyPortableAppearance(context: Context, theme: String, blackAuto: Boolean): Boolean =
    synchronized(PORTABLE_APPEARANCE_LOCK) {
        val portable = theme.trim().lowercase(java.util.Locale.ROOT)
        if (portable !in com.fairuniversal.offlineotp.ui.portable.PortableAppearance.values) return@synchronized false
        val store = AppPreferences.getDefaultSharedPreferences(context)
        val effectiveBlackAuto = portable == "system" && blackAuto
        store.edit()
            .putString(PreferencesExport.UI_THEME, portable)
            .putBoolean(PreferencesExport.UI_THEME_BLACK_AUTO, effectiveBlackAuto)
            .commit()
    }

/** Saving retention only configures subsequent backup work; never prunes at dialog confirmation. */
fun Settings.applyBackupRetention(context: Context, keep: Int): Boolean {
    if (keep !in BackupRetention.CHOICES) return false
    return AppPreferences.getDefaultSharedPreferences(context).edit()
        .putString(context.getString(R.string.settings_key_auto_backup_keep), keep.toString()).commit()
}

fun Settings.currentAutoBackupMode(): Constants.AutoBackup = when {
    getAutoBackupEncryptedFullEnabled() -> Constants.AutoBackup.ALL_EDITS
    getAutoBackupEncryptedPasswordsEnabled() -> Constants.AutoBackup.NEW_ENTRIES
    else -> Constants.AutoBackup.OFF
}

/** Always allow OFF; enabling requires the same readiness check used by native backup settings. */
fun Settings.applyAutoBackupMode(context: Context, mode: Constants.AutoBackup): Boolean {
    val ready = BackupHelper.autoBackupType(context) == Constants.BackupType.ENCRYPTED
    if (!com.fairuniversal.offlineotp.ui.portable.ChoiceSettingsKind.AUTO_BACKUP_MODE.optionEnabled(mode.name.lowercase(Locale.ROOT), ready)) return false
    return AppPreferences.getDefaultSharedPreferences(context).edit()
        .putString(context.getString(R.string.settings_key_auto_backup_password_enc), mode.name.lowercase(Locale.ROOT)).commit()
}

/** Atomically selects which password protects future exports; a stored separate password stays. */
fun Settings.applyBackupPasswordSource(context: Context, useLogin: Boolean): Boolean =
    AppPreferences.getDefaultSharedPreferences(context).edit()
        .putBoolean(context.getString(R.string.settings_key_auto_backup_use_login), useLogin)
        .remove(LoginBackupPolicy.VAULT_COPY)
        .commit()

/** Select full-file copies explicitly without deleting any previously configured export password. */
fun Settings.applyVaultCopyBackupSource(context: Context): Boolean {
    try { DatabaseHelper.vaultSnapshot(context, VaultSession.getKey()).fill(0) }
    catch (_: Exception) { return false }
    return AppPreferences.getDefaultSharedPreferences(context).edit()
        .putBoolean(LoginBackupPolicy.VAULT_COPY, true).commit()
}

