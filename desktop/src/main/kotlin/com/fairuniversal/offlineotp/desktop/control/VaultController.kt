package com.fairuniversal.offlineotp.desktop.control

import com.fairuniversal.offlineotp.Database.Entry
import com.fairuniversal.offlineotp.Utilities.Constants
import com.fairuniversal.offlineotp.ui.portable.PortableCardDisplayDefaults
import com.fairuniversal.offlineotp.Utilities.KeyValueSettings
import com.fairuniversal.offlineotp.Utilities.PasswordVault
import com.fairuniversal.offlineotp.domain.PersistenceReadFailure
import com.fairuniversal.offlineotp.Utilities.VaultSettingsKeys
import com.fairuniversal.offlineotp.domain.PersistenceWriteFailure
import com.fairuniversal.offlineotp.Utilities.VaultWriteResult

import java.util.ArrayList
import javax.crypto.SecretKey

/** The core layout the shared defaults name; the two vocabularies agree today, and this keeps them. */
private fun defaultCardLayout(): Constants.CardLayouts =
    Constants.CardLayouts.values().firstOrNull { it.name == PortableCardDisplayDefaults.layout.name }
        ?: Constants.CardLayouts.DEFAULT

/** The core label display the shared defaults name, resolved without a second literal. */
private fun defaultLabelDisplay(): Constants.LabelDisplay =
    Constants.LabelDisplay.values().firstOrNull { it.name == PortableCardDisplayDefaults.labelDisplay.name }
        ?: Constants.LabelDisplay.TRUNCATE

/**
 * Headless application controller over the portable [PasswordVault]. The Compose host only sees
 * [Session] outcomes and never touches crypto or storage types directly, which keeps every branch
 * testable without a display.
 */
class VaultController(private val vault: PasswordVault) {
    private val writeGate = DesktopWriteGate()
    private val successfulSaves = java.util.concurrent.atomic.AtomicLong()
    val persistedRevision: Long get() = successfulSaves.get()
    val persistenceBusy: Boolean get() = writeGate.busy
    val persistenceRecoveryRequired: Boolean get() = writeGate.recoveryRequired
    fun recoverPersistenceAfterLock(sessionLocked: Boolean): Boolean = writeGate.recoverAfterLock(sessionLocked)
    private fun exclusiveSession(operation: () -> Session): Session =
        writeGate.exclusive<Session>(Session.Error(Failure.IO_FAILURE), operation)


    /** UI-facing failure reasons; the wording lives in the UI layer. */
    enum class Failure { MISSING, AUTHENTICATION_FAILED, CORRUPT, IO_FAILURE, ALREADY_EXISTS, INVALID_INPUT }

    sealed class Session {
        data class Loaded(val entries: ArrayList<Entry>, val key: SecretKey) : Session()
        data class Error(val failure: Failure) : Session()
    }

    fun isInitialized(): Boolean = vault.isInitialized()

    /**
     * The portable preference store beside the vault, exposed for the preferences export/import.
     * It is available whether or not the vault is unlocked: these are app settings, not secrets.
     */
    val preferences: KeyValueSettings get() = vault.preferences

    /** Provisions a new empty vault and immediately unlocks it so the window can render. */
    fun createVault(password: String): Session = createVault(password, ArrayList())

    /** Creates the first vault with already-decoded encrypted-backup entries in one vault write. */
    fun createVault(password: String, initialEntries: ArrayList<Entry>): Session = exclusiveSession {
        when (val result = vault.create(password, initialEntries)) {
            is VaultWriteResult.Saved -> openUnchecked(password)
            is VaultWriteResult.Rejected -> Session.Error(mapWrite(result.error))
            is VaultWriteResult.RecoveryRequired -> Session.Error(Failure.IO_FAILURE)
        }
    }

    fun openVault(password: String): Session = exclusiveSession { openUnchecked(password) }

    private fun openUnchecked(password: String): Session = when (val outcome = vault.open(password)) {
        is PasswordVault.Open.Unlocked -> Session.Loaded(outcome.entries, outcome.key)
        is PasswordVault.Open.Failed -> Session.Error(mapRead(outcome.error))
    }

    /**
     * Re-keys the vault from [currentPassword] to [newPassword] using fresh Argon2id parameters
     * and returns the preserved entries + new session key so an open session stays valid.
     */
    fun changePassword(currentPassword: String, newPassword: String): Session = exclusiveSession {
        when (val outcome = vault.changePassword(currentPassword, newPassword)) {
            is PasswordVault.ReKey.Changed -> Session.Loaded(outcome.entries, outcome.key)
            is PasswordVault.ReKey.Failed -> Session.Error(mapWrite(outcome.error))
        }
    }

    /**
     * Opens the vault from a hardware-derived key (FIDO2 PRF envelope). The key never touches the
     * settings verifier; GCM authentication is the access check, exactly as on Android's
     * hardware-unlock path.
     */
    fun unlockWithKey(key: SecretKey): Session = exclusiveSession {
        when (val outcome = vault.openWithKey(key)) {
            is PasswordVault.Open.Unlocked -> Session.Loaded(outcome.entries, outcome.key)
            is PasswordVault.Open.Failed -> Session.Error(mapRead(outcome.error))
        }
    }

    fun save(key: SecretKey, entries: ArrayList<Entry>): Boolean =
        writeGate.exclusive(false) {
            (vault.save(key, entries) is VaultWriteResult.Saved).also { if (it) successfulSaves.incrementAndGet() }
        }

    /** A full backup copies authenticated container bytes under the same persistence lease as saves. */
    fun vaultSnapshot(key: SecretKey): ByteArray? = writeGate.exclusive<ByteArray?>(null) {
        try { vault.snapshot(key) } catch (_: Exception) { null }
    }

    fun migrateAndSnapshot(password: String, key: SecretKey, permitted: () -> Boolean): ByteArray? =
        writeGate.exclusive<ByteArray?>(null) {
            if (vault.migrateToContainer(password, permitted) !is VaultWriteResult.Saved || !permitted()) null
            else try { vault.snapshot(key) } catch (_: Exception) { null }
        }

    /** The worker already owns this controller's lease; do not recursively call save(). */
    fun detachedSave(worker: java.util.concurrent.Executor, dispatch: (Runnable) -> Unit): DesktopDetachedSave =
        DesktopDetachedSave(worker, dispatch, writeGate) { key, entries ->
            (vault.save(key, entries) is VaultWriteResult.Saved).also { if (it) successfulSaves.incrementAndGet() }
        }

    /** Configured idle auto-lock timeout in seconds (defaults to 10 minutes; `0` disables auto-lock). */
    fun savedInactivityLockSeconds(): Int = try {
        vault.preferences.getInt(
            VaultSettingsKeys.UI_INACTIVITY_LOCK_SECONDS,
            com.fairuniversal.offlineotp.ui.vault.AutoLockOptions.DEFAULT_SECONDS
        ).coerceAtLeast(0)
    } catch (_: RuntimeException) {
        com.fairuniversal.offlineotp.ui.vault.AutoLockOptions.DEFAULT_SECONDS
    }

    /** Persists the idle auto-lock timeout (`0` explicitly disables auto-lock). */
    fun saveInactivityLockSeconds(seconds: Int) {
        trySaveInactivityLockSeconds(seconds.coerceAtLeast(0))
    }

    /** Reports failure so the Compose settings form does not claim an unsaved change. */
    fun trySaveInactivityLockSeconds(seconds: Int): Boolean {
        if (seconds < 0) return false
        return try {
            vault.preferences.putInt(VaultSettingsKeys.UI_INACTIVITY_LOCK_SECONDS, seconds)
            true
        } catch (_: Exception) { false }
    }

    fun trySaveAutoLockSettings(seconds: Int, relockOnBackground: Boolean): Boolean {
        if (seconds < 0) return false
        return try {
            val settings = vault.preferences as? com.fairuniversal.offlineotp.desktop.storage.DesktopSettings ?: return false
            settings.putAll(mapOf(
                VaultSettingsKeys.UI_INACTIVITY_LOCK_SECONDS to seconds.toString(),
                com.fairuniversal.offlineotp.Utilities.PreferencesExport.UI_RELOCK_BACKGROUND to relockOnBackground.toString()
            ))
            true
        } catch (_: Exception) { false }
    }

    /**
     * The stored card layout. Every unset value below falls back to [PortableCardDisplayDefaults]:
     * these fallbacks are what a fresh desktop vault draws, and they used to be a second opinion —
     * the desktop's `ui_tap_single` started at `REVEAL`, its `ui_show_individual_timeouts` at `true`
     * and its `ui_label_size_sp` at "no size" — against the phone's `pref_*` defaults. See
     * `PortableCardDisplayDefaults` for the whole table.
     */
    fun savedCardLayout(): Constants.CardLayouts = com.fairuniversal.offlineotp.Utilities.PreferenceTokens.parse(
        Constants.CardLayouts.values(),
        vault.preferences.getString(
            com.fairuniversal.offlineotp.Utilities.PreferencesExport.UI_CARD_LAYOUT,
            PortableCardDisplayDefaults.layout.name),
        defaultCardLayout()
    )

    fun trySaveCardLayout(layout: Constants.CardLayouts): Boolean = try {
        vault.preferences.putString(com.fairuniversal.offlineotp.Utilities.PreferencesExport.UI_CARD_LAYOUT, layout.name)
        true
    } catch (_: Exception) { false }

    /**
     * The stored appearance (`system`, `light`, `dark`, `black`); unset is the shared default.
     * The desktop draws a switch for it (the shared appearance dialog) and resolves the value through
     * the shared `forestAppearanceFrom`, exactly as the iPhone does.
     */
    fun savedTheme(): String =
        vault.preferences.getString(com.fairuniversal.offlineotp.Utilities.PreferencesExport.UI_THEME,
            com.fairuniversal.offlineotp.ui.portable.PortableAppearance.DEFAULT)

    /** "Black when the system is dark", paired with [savedTheme] = `system`; unset keeps false. */
    fun savedThemeBlackAuto(): Boolean = try {
        vault.preferences.getString(
            com.fairuniversal.offlineotp.Utilities.PreferencesExport.UI_THEME_BLACK_AUTO,
            "false"
        ).toBooleanStrictOrNull() ?: false
    } catch (_: RuntimeException) { false }

    /**
     * Persist the appearance pair. [theme] must be one of the portable values; anything else is refused
     * so a corrupt caller cannot write a third vocabulary into a shared preference.
     */
    fun trySaveAppearance(theme: String, blackAuto: Boolean): Boolean {
        val values = com.fairuniversal.offlineotp.ui.portable.VaultPreferenceSurfaces().appearanceChanges(
            mapOf("theme" to theme, "blackInAuto" to blackAuto.toString())) ?: return false
        return try {
            val settings = vault.preferences as? com.fairuniversal.offlineotp.desktop.storage.DesktopSettings ?: return false
            settings.putAll(mapOf(
                com.fairuniversal.offlineotp.Utilities.PreferencesExport.UI_THEME to values.getValue("theme"),
                com.fairuniversal.offlineotp.Utilities.PreferencesExport.UI_THEME_BLACK_AUTO to values.getValue("blackInAuto")))
            true
        } catch (_: Exception) { false }
    }

    fun savedHideIssuer(): Boolean = try {
        vault.preferences.getString(
            com.fairuniversal.offlineotp.Utilities.PreferencesExport.UI_HIDE_ISSUER,
            PortableCardDisplayDefaults.hideIssuer.toString()
        ).toBooleanStrictOrNull() ?: PortableCardDisplayDefaults.hideIssuer
    } catch (_: RuntimeException) { PortableCardDisplayDefaults.hideIssuer }

    fun trySaveHideIssuer(hideIssuer: Boolean): Boolean = try {
        vault.preferences.putString(
            com.fairuniversal.offlineotp.Utilities.PreferencesExport.UI_HIDE_ISSUER,
            hideIssuer.toString()
        )
        true
    } catch (_: Exception) { false }

    fun savedShowPreviousToken(): Boolean = try {
        vault.preferences.getString(
            com.fairuniversal.offlineotp.Utilities.PreferencesExport.UI_SHOW_PREV_TOKEN,
            PortableCardDisplayDefaults.showPreviousToken.toString()
        ).toBooleanStrictOrNull() ?: PortableCardDisplayDefaults.showPreviousToken
    } catch (_: RuntimeException) { PortableCardDisplayDefaults.showPreviousToken }

    fun trySaveShowPreviousToken(showPrevious: Boolean): Boolean = try {
        vault.preferences.putString(
            com.fairuniversal.offlineotp.Utilities.PreferencesExport.UI_SHOW_PREV_TOKEN,
            showPrevious.toString()
        )
        true
    } catch (_: Exception) { false }

    fun savedShowIndividualTimeouts(): Boolean = try {
        vault.preferences.getString(
            com.fairuniversal.offlineotp.Utilities.PreferencesExport.UI_SHOW_INDIVIDUAL_TIMEOUTS,
            PortableCardDisplayDefaults.showIndividualCountdowns.toString()
        ).toBooleanStrictOrNull() ?: PortableCardDisplayDefaults.showIndividualCountdowns
    } catch (_: RuntimeException) { PortableCardDisplayDefaults.showIndividualCountdowns }

    fun trySaveShowIndividualTimeouts(showIndividual: Boolean): Boolean = try {
        vault.preferences.putString(
            com.fairuniversal.offlineotp.Utilities.PreferencesExport.UI_SHOW_INDIVIDUAL_TIMEOUTS,
            showIndividual.toString()
        )
        true
    } catch (_: Exception) { false }

    fun savedHideGlobalTimeout(): Boolean = try {
        vault.preferences.getString(
            com.fairuniversal.offlineotp.Utilities.PreferencesExport.UI_HIDE_GLOBAL_TIMEOUT,
            PortableCardDisplayDefaults.hideGlobalTimeout.toString()
        ).toBooleanStrictOrNull() ?: PortableCardDisplayDefaults.hideGlobalTimeout
    } catch (_: RuntimeException) { PortableCardDisplayDefaults.hideGlobalTimeout }

    fun trySaveHideGlobalTimeout(hideGlobal: Boolean): Boolean = try {
        vault.preferences.putString(
            com.fairuniversal.offlineotp.Utilities.PreferencesExport.UI_HIDE_GLOBAL_TIMEOUT,
            hideGlobal.toString()
        )
        true
    } catch (_: Exception) { false }

    fun savedLabelDisplay(): Constants.LabelDisplay =
        com.fairuniversal.offlineotp.Utilities.PreferenceTokens.parse(
            Constants.LabelDisplay.values(),
            vault.preferences.getString(
                com.fairuniversal.offlineotp.Utilities.PreferencesExport.UI_LABEL_DISPLAY,
                PortableCardDisplayDefaults.labelDisplay.name
            ),
            defaultLabelDisplay()
        )

    fun trySaveLabelDisplay(labelDisplay: Constants.LabelDisplay): Boolean = try {
        vault.preferences.putString(
            com.fairuniversal.offlineotp.Utilities.PreferencesExport.UI_LABEL_DISPLAY,
            labelDisplay.name
        )
        true
    } catch (_: Exception) { false }

    fun savedShowThumbnails(): Boolean = try {
        vault.preferences.getString(
            com.fairuniversal.offlineotp.Utilities.PreferencesExport.UI_SHOW_THUMBNAILS,
            PortableCardDisplayDefaults.showThumbnails.toString()
        ).toBooleanStrictOrNull() ?: PortableCardDisplayDefaults.showThumbnails
    } catch (_: RuntimeException) { PortableCardDisplayDefaults.showThumbnails }

    fun trySaveShowThumbnails(showThumbnails: Boolean): Boolean = try {
        vault.preferences.putString(
            com.fairuniversal.offlineotp.Utilities.PreferencesExport.UI_SHOW_THUMBNAILS,
            showThumbnails.toString()
        )
        true
    } catch (_: Exception) { false }

    /** Commit the common card-display form as one atomic preferences transaction. */
    fun trySaveCardDisplaySelection(selection: com.fairuniversal.offlineotp.ui.portable.PortableCardDisplaySelection): Boolean {
        if (!com.fairuniversal.offlineotp.ui.portable.CardDisplayFields.valid(selection, allowDefaultGrouping = true)) return false
        return try {
            val settings = vault.preferences as? com.fairuniversal.offlineotp.desktop.storage.DesktopSettings ?: return false
            // A stored gesture this host cannot perform (the phone copies in the background or sends
            // keystrokes) keeps its spelling when the choice is a copy; the shared rule decides.
            val tapSingle = com.fairuniversal.offlineotp.ui.portable.PortableTapMode.storeToken(
                selection.tapSingle,
                vault.preferences.getString(com.fairuniversal.offlineotp.Utilities.PreferencesExport.UI_TAP_SINGLE, "")
            )
            val tapDouble = com.fairuniversal.offlineotp.ui.portable.PortableTapMode.storeToken(
                selection.tapDouble,
                vault.preferences.getString(com.fairuniversal.offlineotp.Utilities.PreferencesExport.UI_TAP_DOUBLE, "")
            )
            settings.putAll(mapOf(
                com.fairuniversal.offlineotp.Utilities.PreferencesExport.UI_CARD_LAYOUT to selection.layout.name,
                com.fairuniversal.offlineotp.Utilities.PreferencesExport.UI_HIDE_ISSUER to (selection.hideIssuer).toString(),
                com.fairuniversal.offlineotp.Utilities.PreferencesExport.UI_SHOW_PREV_TOKEN to (selection.showPreviousToken).toString(),
                com.fairuniversal.offlineotp.Utilities.PreferencesExport.UI_SPLIT_GROUP_SIZE to (selection.tokenGroupSize?.toString() ?: "").toString(),
                com.fairuniversal.offlineotp.Utilities.PreferencesExport.UI_SHOW_INDIVIDUAL_TIMEOUTS to (selection.showIndividualCountdowns).toString(),
                com.fairuniversal.offlineotp.Utilities.PreferencesExport.UI_LABEL_DISPLAY to selection.labelDisplay.name,
                com.fairuniversal.offlineotp.Utilities.PreferencesExport.UI_SHOW_THUMBNAILS to (selection.showThumbnails).toString(),
                com.fairuniversal.offlineotp.Utilities.PreferencesExport.UI_LABEL_SIZE_SP to (selection.labelSizeSp).toString(),
                com.fairuniversal.offlineotp.Utilities.PreferencesExport.UI_HIGHLIGHT_TOKEN to (selection.highlightExpiringTokens).toString(),
                com.fairuniversal.offlineotp.Utilities.PreferencesExport.UI_TAP_SINGLE to tapSingle,
                com.fairuniversal.offlineotp.Utilities.PreferencesExport.UI_TAP_DOUBLE to tapDouble,
                com.fairuniversal.offlineotp.Utilities.PreferencesExport.UI_HIDE_GLOBAL_TIMEOUT to (selection.hideGlobalTimeout).toString(),
                com.fairuniversal.offlineotp.Utilities.PreferencesExport.UI_TAP_TO_REVEAL_TIMEOUT to (selection.tapToRevealTimeoutSeconds).toString(),
                com.fairuniversal.offlineotp.Utilities.PreferencesExport.UI_THUMBNAIL_SIZE_DP to (selection.thumbnailSizeDp).toString(),
                com.fairuniversal.offlineotp.Utilities.PreferencesExport.UI_FOCUS_SEARCH_ON_START to (selection.focusSearchOnStart).toString(),
                com.fairuniversal.offlineotp.Utilities.PreferencesExport.UI_MINIMIZE_ON_COPY to (selection.minimizeOnCopy).toString()
            ))
            true
        } catch (_: Exception) { false }
    }

    /**
     * The shared rule reads a stored size: 0 is "no explicit size", anything else clamps to 12..24.
     * A vault that never chose one reads the product default, [PortableCardDisplayDefaults.labelSizeSp],
     * exactly as the phone's `settings_default_label_size` does — falling back to 0 here drew the
     * theme's 20 sp title over a 13 sp account line on the desktop while the phone drew 18 sp twice.
     */
    fun savedLabelSizeSp(): Int = try {
        com.fairuniversal.offlineotp.ui.portable.PortableTapMode.normalizeLabelSizeSp(
            vault.preferences.getInt(
                com.fairuniversal.offlineotp.Utilities.PreferencesExport.UI_LABEL_SIZE_SP,
                PortableCardDisplayDefaults.labelSizeSp
            )
        )
    } catch (_: RuntimeException) { PortableCardDisplayDefaults.labelSizeSp }

    fun trySaveLabelSizeSp(sizeSp: Int): Boolean {
        if (sizeSp != 0 && sizeSp !in 12..24) return false
        return try {
            vault.preferences.putInt(
                com.fairuniversal.offlineotp.Utilities.PreferencesExport.UI_LABEL_SIZE_SP,
                sizeSp
            )
            true
        } catch (_: Exception) { false }
    }

    fun savedHighlightToken(): Boolean = try {
        vault.preferences.getString(
            com.fairuniversal.offlineotp.Utilities.PreferencesExport.UI_HIGHLIGHT_TOKEN,
            PortableCardDisplayDefaults.highlightExpiringTokens.toString()
        ).toBooleanStrictOrNull() ?: PortableCardDisplayDefaults.highlightExpiringTokens
    } catch (_: RuntimeException) { PortableCardDisplayDefaults.highlightExpiringTokens }

    fun trySaveHighlightToken(highlight: Boolean): Boolean = try {
        vault.preferences.putString(
            com.fairuniversal.offlineotp.Utilities.PreferencesExport.UI_HIGHLIGHT_TOKEN,
            highlight.toString()
        )
        true
    } catch (_: Exception) { false }

    fun savedTapSingle(): com.fairuniversal.offlineotp.ui.portable.PortableTapMode = try {
        com.fairuniversal.offlineotp.ui.portable.PortableTapMode.fromName(
            vault.preferences.getString(
                com.fairuniversal.offlineotp.Utilities.PreferencesExport.UI_TAP_SINGLE,
                PortableCardDisplayDefaults.tapSingle.name
            ),
            fallback = PortableCardDisplayDefaults.tapSingle
        )
    } catch (_: RuntimeException) { PortableCardDisplayDefaults.tapSingle }

    fun trySaveTapSingle(mode: com.fairuniversal.offlineotp.ui.portable.PortableTapMode): Boolean = try {
        val key = com.fairuniversal.offlineotp.Utilities.PreferencesExport.UI_TAP_SINGLE
        // The shared rule: choosing "copy" keeps a stored copy-in-the-background/keystrokes gesture
        // rather than replacing it with the one this host can perform.
        vault.preferences.putString(key, com.fairuniversal.offlineotp.ui.portable.PortableTapMode.storeToken(
            mode, vault.preferences.getString(key, "")))
        true
    } catch (_: Exception) { false }

    fun savedTapDouble(): com.fairuniversal.offlineotp.ui.portable.PortableTapMode = try {
        com.fairuniversal.offlineotp.ui.portable.PortableTapMode.fromName(
            vault.preferences.getString(
                com.fairuniversal.offlineotp.Utilities.PreferencesExport.UI_TAP_DOUBLE,
                PortableCardDisplayDefaults.tapDouble.name
            ),
            fallback = PortableCardDisplayDefaults.tapDouble
        )
    } catch (_: RuntimeException) { PortableCardDisplayDefaults.tapDouble }

    fun trySaveTapDouble(mode: com.fairuniversal.offlineotp.ui.portable.PortableTapMode): Boolean = try {
        val key = com.fairuniversal.offlineotp.Utilities.PreferencesExport.UI_TAP_DOUBLE
        vault.preferences.putString(key, com.fairuniversal.offlineotp.ui.portable.PortableTapMode.storeToken(
            mode, vault.preferences.getString(key, "")))
        true
    } catch (_: Exception) { false }

    fun savedTapToRevealTimeoutSeconds(): Int = try {
        val raw = vault.preferences.getInt(
            com.fairuniversal.offlineotp.Utilities.PreferencesExport.UI_TAP_TO_REVEAL_TIMEOUT,
            PortableCardDisplayDefaults.tapToRevealTimeoutSeconds
        )
        com.fairuniversal.offlineotp.ui.portable.PortableTapMode.normalizeRevealTimeoutSeconds(raw)
    } catch (_: RuntimeException) { PortableCardDisplayDefaults.tapToRevealTimeoutSeconds }

    fun trySaveTapToRevealTimeoutSeconds(seconds: Int): Boolean {
        if (seconds != 0 && seconds !in 5..600) return false
        return try {
            vault.preferences.putInt(
                com.fairuniversal.offlineotp.Utilities.PreferencesExport.UI_TAP_TO_REVEAL_TIMEOUT,
                seconds
            )
            true
        } catch (_: Exception) { false }
    }

    /**
     * `0` is the selection's "no explicit size", not a size of its own: `VaultAppearance.from`
     * resolves it to [PortableCardDisplayDefaults.thumbnailSizeDp], the phone's 46 dp, where this
     * used to fall through to `PortableCardLayout.DEFAULT`'s 40 dp.
     */
    fun savedThumbnailSizeDp(): Int = try {
        val raw = vault.preferences.getInt(
            com.fairuniversal.offlineotp.Utilities.PreferencesExport.UI_THUMBNAIL_SIZE_DP,
            0
        )
        if (raw == 0 || raw in 20..96) raw else 0
    } catch (_: RuntimeException) { 0 }

    fun trySaveThumbnailSizeDp(sizeDp: Int): Boolean {
        if (sizeDp != 0 && sizeDp !in 20..96) return false
        return try {
            vault.preferences.putInt(
                com.fairuniversal.offlineotp.Utilities.PreferencesExport.UI_THUMBNAIL_SIZE_DP,
                sizeDp
            )
            true
        } catch (_: Exception) { false }
    }

    fun savedFocusSearchOnStart(): Boolean = try {
        vault.preferences.getString(
            com.fairuniversal.offlineotp.Utilities.PreferencesExport.UI_FOCUS_SEARCH_ON_START,
            PortableCardDisplayDefaults.focusSearchOnStart.toString()
        ).toBooleanStrictOrNull() ?: PortableCardDisplayDefaults.focusSearchOnStart
    } catch (_: RuntimeException) { PortableCardDisplayDefaults.focusSearchOnStart }

    fun trySaveFocusSearchOnStart(enabled: Boolean): Boolean = try {
        vault.preferences.putString(
            com.fairuniversal.offlineotp.Utilities.PreferencesExport.UI_FOCUS_SEARCH_ON_START,
            enabled.toString()
        )
        true
    } catch (_: Exception) { false }

    fun savedMinimizeOnCopy(): Boolean = try {
        vault.preferences.getString(
            com.fairuniversal.offlineotp.Utilities.PreferencesExport.UI_MINIMIZE_ON_COPY,
            PortableCardDisplayDefaults.minimizeOnCopy.toString()
        ).toBooleanStrictOrNull() ?: PortableCardDisplayDefaults.minimizeOnCopy
    } catch (_: RuntimeException) { PortableCardDisplayDefaults.minimizeOnCopy }

    fun trySaveMinimizeOnCopy(enabled: Boolean): Boolean = try {
        vault.preferences.putString(
            com.fairuniversal.offlineotp.Utilities.PreferencesExport.UI_MINIMIZE_ON_COPY,
            enabled.toString()
        )
        true
    } catch (_: Exception) { false }

    fun savedRelockOnBackground(): Boolean = try {
        vault.preferences.getString(
            com.fairuniversal.offlineotp.Utilities.PreferencesExport.UI_RELOCK_BACKGROUND,
            "false"
        ).toBooleanStrictOrNull() ?: false
    } catch (_: RuntimeException) { false }

    fun trySaveRelockOnBackground(enabled: Boolean): Boolean = try {
        vault.preferences.putString(
            com.fairuniversal.offlineotp.Utilities.PreferencesExport.UI_RELOCK_BACKGROUND,
            enabled.toString()
        )
        true
    } catch (_: Exception) { false }

    fun savedBackupAppendDateTime(): Boolean = try {
        vault.preferences.getString(
            com.fairuniversal.offlineotp.Utilities.PreferencesExport.UI_BACKUP_APPEND_DATE_TIME,
            "true"
        ).toBooleanStrictOrNull() ?: true
    } catch (_: RuntimeException) { true }

    fun trySaveBackupAppendDateTime(enabled: Boolean): Boolean = try {
        vault.preferences.putString(
            com.fairuniversal.offlineotp.Utilities.PreferencesExport.UI_BACKUP_APPEND_DATE_TIME,
            enabled.toString()
        )
        true
    } catch (_: Exception) { false }

    fun savedTokenGroupSize(): Int? = try {
        val raw = vault.preferences.getString(
            com.fairuniversal.offlineotp.Utilities.PreferencesExport.UI_SPLIT_GROUP_SIZE,
            ""
        )
        raw.toIntOrNull()?.takeIf { it == 0 || it == 2 || it == 3 }
    } catch (_: RuntimeException) { null }

    fun trySaveTokenGroupSize(groupSize: Int?): Boolean {
        if (groupSize != null && groupSize != 0 && groupSize != 2 && groupSize != 3) return false
        return try {
            if (groupSize == null) {
                vault.preferences.remove(com.fairuniversal.offlineotp.Utilities.PreferencesExport.UI_SPLIT_GROUP_SIZE)
            } else {
                vault.preferences.putInt(com.fairuniversal.offlineotp.Utilities.PreferencesExport.UI_SPLIT_GROUP_SIZE, groupSize)
            }
            true
        } catch (_: Exception) { false }
    }

    fun savedSearchIncludes(): List<Constants.SearchIncludes> = try {
        val raw = vault.preferences.getString(
            com.fairuniversal.offlineotp.Utilities.PreferencesExport.UI_SEARCH_INCLUDES,
            ""
        )
        if (raw.isBlank()) {
            Constants.SearchIncludes.values().toList()
        } else {
            val resolved = raw.split('\n', ',')
                .mapNotNull { token ->
                    val normalized = token.trim().uppercase(java.util.Locale.ROOT)
                    Constants.SearchIncludes.values().firstOrNull { it.name == normalized }
                }
                .distinct()
            resolved.ifEmpty { Constants.SearchIncludes.values().toList() }
        }
    } catch (_: RuntimeException) {
        Constants.SearchIncludes.values().toList()
    }

    fun trySaveSearchIncludes(includes: List<Constants.SearchIncludes>): Boolean {
        val distinct = includes.distinct()
        if (distinct.isEmpty()) return false
        return try {
            vault.preferences.putString(
                com.fairuniversal.offlineotp.Utilities.PreferencesExport.UI_SEARCH_INCLUDES,
                distinct.joinToString("\n") { it.name }
            )
            true
        } catch (_: Exception) { false }
    }

    // ---- The settings-page preferences the desktop shares with the phone ---------------------
    // Same value shapes and defaults as the Android keys they mirror; the `ui_` storage is this
    // host's own spelling. Persisting a choice never executes it: panic actions, broadcasts and
    // the privacy toggles are recorded here and take effect through each host's own machinery.

    /** The per-app language override (`system`, `de`, `pt_BR`, …); `system` follows the OS. */
    fun savedLanguage(): String {
        val stored = try {
            vault.preferences.getString(
                com.fairuniversal.offlineotp.Utilities.PreferencesExport.UI_LANGUAGE, "system")
        } catch (_: RuntimeException) { "system" }
        return stored.takeIf {
            it in com.fairuniversal.offlineotp.ui.portable.ChoiceSettingsKind.LANGUAGE.values
        } ?: "system"
    }

    fun trySaveLanguage(value: String): Boolean {
        if (value !in com.fairuniversal.offlineotp.ui.portable.ChoiceSettingsKind.LANGUAGE.values) return false
        return try {
            vault.preferences.putString(
                com.fairuniversal.offlineotp.Utilities.PreferencesExport.UI_LANGUAGE, value)
            true
        } catch (_: Exception) { false }
    }

    fun savedSpecialFeatures(): Boolean = try {
        vault.preferences.getString(
            com.fairuniversal.offlineotp.Utilities.PreferencesExport.UI_SPECIAL_FEATURES,
            "false"
        ).toBooleanStrictOrNull() ?: false
    } catch (_: RuntimeException) { false }

    fun trySaveSpecialFeatures(enabled: Boolean): Boolean = try {
        vault.preferences.putString(
            com.fairuniversal.offlineotp.Utilities.PreferencesExport.UI_SPECIAL_FEATURES,
            enabled.toString()
        )
        true
    } catch (_: Exception) { false }

    /** The configured panic actions (tokens `accounts`/`settings`); empty until chosen. */
    fun savedPanicActions(): Set<String> = try {
        vault.preferences.getString(
            com.fairuniversal.offlineotp.Utilities.PreferencesExport.UI_PANIC, ""
        ).split('\n').map { it.trim() }.filter { it in PANIC_TOKENS }.toSet()
    } catch (_: RuntimeException) { emptySet() }

    fun trySavePanicActions(actions: Set<String>): Boolean {
        if (actions.any { it !in PANIC_TOKENS }) return false
        return try {
            vault.preferences.putString(
                com.fairuniversal.offlineotp.Utilities.PreferencesExport.UI_PANIC,
                actions.sorted().joinToString("\n")
            )
            true
        } catch (_: Exception) { false }
    }

    /** Whether encrypted-backup broadcasts are configured on. Stored as a boolean, the shape the
     * desktop catalog declares for this key (the phone's `pref_backup_broadcasts` set is its own
     * key and spelling). */
    fun savedBackupBroadcasts(): Boolean = savedDesktopBoolean(
        com.fairuniversal.offlineotp.Utilities.PreferencesExport.UI_BACKUP_BROADCASTS, false)

    fun trySaveBackupBroadcasts(enabled: Boolean): Boolean = trySaveDesktopBoolean(
        com.fairuniversal.offlineotp.Utilities.PreferencesExport.UI_BACKUP_BROADCASTS, enabled)

    fun savedAllowScreenshots(): Boolean = savedDesktopBoolean(
        com.fairuniversal.offlineotp.Utilities.PreferencesExport.UI_ALLOW_SCREENSHOTS, false)

    fun trySaveAllowScreenshots(enabled: Boolean): Boolean = trySaveDesktopBoolean(
        com.fairuniversal.offlineotp.Utilities.PreferencesExport.UI_ALLOW_SCREENSHOTS, enabled)

    fun savedHideInAppSwitcher(): Boolean = savedDesktopBoolean(
        com.fairuniversal.offlineotp.Utilities.PreferencesExport.UI_HIDE_IN_APP_SWITCHER, false)

    fun trySaveHideInAppSwitcher(enabled: Boolean): Boolean = trySaveDesktopBoolean(
        com.fairuniversal.offlineotp.Utilities.PreferencesExport.UI_HIDE_IN_APP_SWITCHER, enabled)

    fun savedBlockAccessibility(): Boolean = savedDesktopBoolean(
        com.fairuniversal.offlineotp.Utilities.PreferencesExport.UI_BLOCK_ACCESSIBILITY, false)

    fun trySaveBlockAccessibility(enabled: Boolean): Boolean = trySaveDesktopBoolean(
        com.fairuniversal.offlineotp.Utilities.PreferencesExport.UI_BLOCK_ACCESSIBILITY, enabled)

    fun savedBlockAutofill(): Boolean = savedDesktopBoolean(
        com.fairuniversal.offlineotp.Utilities.PreferencesExport.UI_BLOCK_AUTOFILL, false)

    fun trySaveBlockAutofill(enabled: Boolean): Boolean = trySaveDesktopBoolean(
        com.fairuniversal.offlineotp.Utilities.PreferencesExport.UI_BLOCK_AUTOFILL, enabled)

    fun savedAutoUnlockAfterAutofill(): Boolean = savedDesktopBoolean(
        com.fairuniversal.offlineotp.Utilities.PreferencesExport.UI_AUTO_UNLOCK_AFTER_AUTOFILL, false)

    fun trySaveAutoUnlockAfterAutofill(enabled: Boolean): Boolean = trySaveDesktopBoolean(
        com.fairuniversal.offlineotp.Utilities.PreferencesExport.UI_AUTO_UNLOCK_AFTER_AUTOFILL, enabled)

    /** Whether manual backup exports ask for a destination (the default). */
    fun savedBackupAsk(): Boolean = savedDesktopBoolean(
        com.fairuniversal.offlineotp.Utilities.PreferencesExport.UI_BACKUP_ASK, true)

    fun trySaveBackupAsk(ask: Boolean): Boolean = trySaveDesktopBoolean(
        com.fairuniversal.offlineotp.Utilities.PreferencesExport.UI_BACKUP_ASK, ask)

    /** The default backup folder chosen on this machine; empty until one is picked. */
    fun savedBackupFolder(): String = try {
        vault.preferences.getString(
            com.fairuniversal.offlineotp.Utilities.PreferencesExport.UI_BACKUP_FOLDER, "")
    } catch (_: RuntimeException) { "" }

    fun trySaveBackupFolder(folder: String): Boolean {
        if (folder.isBlank() || folder.length > 4096) return false
        return try {
            vault.preferences.putString(
                com.fairuniversal.offlineotp.Utilities.PreferencesExport.UI_BACKUP_FOLDER, folder)
            true
        } catch (_: Exception) { false }
    }

    /** The retention chosen in settings before an automatic-backup configuration exists to hold it. */
    fun savedBackupRetentionDefault(): Int = try {
        vault.preferences.getInt(
            com.fairuniversal.offlineotp.Utilities.PreferencesExport.UI_BACKUP_RETENTION, 0)
            .takeIf { it in 0..100 } ?: 0
    } catch (_: RuntimeException) { 0 }

    fun trySaveBackupRetentionDefault(keep: Int): Boolean {
        if (keep !in 0..100) return false
        return try {
            vault.preferences.putInt(
                com.fairuniversal.offlineotp.Utilities.PreferencesExport.UI_BACKUP_RETENTION, keep)
            true
        } catch (_: Exception) { false }
    }

    private fun savedDesktopBoolean(key: String, default: Boolean): Boolean = try {
        vault.preferences.getString(key, default.toString()).toBooleanStrictOrNull() ?: default
    } catch (_: RuntimeException) { default }

    private fun trySaveDesktopBoolean(key: String, value: Boolean): Boolean = try {
        vault.preferences.putString(key, value.toString())
        true
    } catch (_: Exception) { false }

    /** Portable allowlisted preferences only; never export vault auth state or backup passwords. */
    fun exportPreferences(): com.fairuniversal.offlineotp.Utilities.PreferencesExport.Export =
        com.fairuniversal.offlineotp.Utilities.PreferencesExport.export(
            com.fairuniversal.offlineotp.desktop.storage.DesktopPreferencesPort(vault.preferences),
            includeSecrets = false, platform = com.fairuniversal.offlineotp.Utilities.PreferencesExport.PLATFORM_DESKTOP)

    fun importPreferences(plan: com.fairuniversal.offlineotp.desktop.storage.DesktopPreferencesImportPlan): Boolean = try {
        plan.applyTo(vault.preferences)
        true
    } catch (_: Exception) { false }

    fun backup(): Boolean = vault.backup()

    private companion object {
        /** Key used in the client settings file; never part of the encrypted vault document. */

        /** The panic-action tokens the shared settings form can store. */
        val PANIC_TOKENS = setOf("accounts", "settings")
    }

    private fun mapRead(error: PersistenceReadFailure): Failure = when (error) {
        PersistenceReadFailure.MISSING, PersistenceReadFailure.MISSING_KEY -> Failure.MISSING
        PersistenceReadFailure.AUTHENTICATION_FAILED -> Failure.AUTHENTICATION_FAILED
        PersistenceReadFailure.CORRUPT, PersistenceReadFailure.RECOVERY_REQUIRED -> Failure.CORRUPT
        PersistenceReadFailure.IO_FAILURE -> Failure.IO_FAILURE
    }

    private fun mapWrite(error: PersistenceWriteFailure): Failure = when (error) {
        PersistenceWriteFailure.MISSING, PersistenceWriteFailure.MISSING_KEY -> Failure.MISSING
        PersistenceWriteFailure.AUTHENTICATION_FAILED -> Failure.AUTHENTICATION_FAILED
        PersistenceWriteFailure.CORRUPT -> Failure.CORRUPT
        PersistenceWriteFailure.IO_FAILURE, PersistenceWriteFailure.BACKUP_FAILED -> Failure.IO_FAILURE
        PersistenceWriteFailure.ALREADY_EXISTS -> Failure.ALREADY_EXISTS
        PersistenceWriteFailure.INVALID_INPUT -> Failure.INVALID_INPUT
        PersistenceWriteFailure.CANCELED -> Failure.INVALID_INPUT
    }
}
