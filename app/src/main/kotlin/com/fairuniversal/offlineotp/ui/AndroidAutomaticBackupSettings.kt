package com.fairuniversal.offlineotp.ui

import android.content.Context
import android.net.Uri
import com.fairuniversal.offlineotp.Utilities.AppPreferences
import com.fairuniversal.offlineotp.Utilities.Constants
import com.fairuniversal.offlineotp.Utilities.LoginBackupPolicy
import com.fairuniversal.offlineotp.Utilities.Settings
import com.fairuniversal.offlineotp.Utilities.VaultSession
import com.fairuniversal.offlineotp.Utilities.applyAutoBackupMode
import com.fairuniversal.offlineotp.Utilities.applyBackupPasswordSource
import com.fairuniversal.offlineotp.Utilities.applyVaultCopyBackupSource
import com.fairuniversal.offlineotp.R
import com.fairuniversal.offlineotp.Utilities.currentAutoBackupMode
import com.fairuniversal.offlineotp.ui.portable.PortableAutomaticBackupPolicy
import com.fairuniversal.offlineotp.ui.vault.AutomaticBackupDialogStrings
import com.fairuniversal.offlineotp.ui.vault.AutomaticBackupSurface

/**
 * The phone's adapter for the shared automatic-backup form — the same surface the desktop dialog
 * assembles, over this host's backup engine.
 *
 * The folder is a Storage Access Framework tree held as its `content://` URI string; the picker
 * grants the permission and the result handler persists it, exactly as the settings row does.
 * Enabling writes the same preferences the settings rows write (location, separate password or
 * vault-copy source, mode, retention) in one mutation-locked pass. The interval the form asks
 * for is retained like the desktop retains it; on this host the engine fires after successful
 * vault saves while unlocked (the pending-marker path), which is the scheduling the platform can
 * honor without a background timer — the configuration, validation and retention are the shared
 * policy's, only the trigger is the host's.
 */
object AndroidAutomaticBackupSettings {
    private const val KEY_MINUTES = "auto_backup_minutes"

    fun surface(
        context: Context,
        settings: Settings,
        inputKey: Any,
        folder: String,
        isAuthorized: () -> Boolean,
        onChooseFolder: () -> Unit,
        onRunNow: () -> Unit,
        /** After a configuration is saved; the host asks for the permission its notifications need. */
        onEnabled: () -> Unit,
        onDismiss: () -> Unit
    ): AutomaticBackupSurface {
        fun live() = isAuthorized() && VaultSession.getKey() != null
        fun enabled(saved: Boolean): Boolean { if (saved) onEnabled(); return saved }
        return AutomaticBackupSurface(
            inputKey = inputKey,
            initialFolder = folder,
            enabled = settings.currentAutoBackupMode() != Constants.AutoBackup.OFF,
            busy = false,
            status = "",
            onEnable = { chosen, password, _, minutes, keep ->
                enabled(apply(context, settings, ::live, chosen, password, minutes, keep, snapshots = false))
            },
            onDisable = {
                synchronized(VaultSession.MutationLock) {
                    if (live()) settings.applyAutoBackupMode(context, Constants.AutoBackup.OFF)
                }
            },
            onRunNow = onRunNow,
            onDismiss = onDismiss,
            remembered = settings.isBackupLocationSet(),
            initialMinutes = currentAutoBackupMinutes(context),
            initialRetention = settings.getAutoBackupKeepCount()
                .takeIf { it in 1..100 } ?: PortableAutomaticBackupPolicy.DEFAULT_RETENTION,
            vaultCopyEnabled = true,
            initialVaultCopy = LoginBackupPolicy.usesVaultCopy(context),
            onEnableSnapshots = { chosen, minutes, keep ->
                enabled(apply(context, settings, ::live, chosen, "", minutes, keep, snapshots = true))
            },
            onChooseFolder = onChooseFolder,
            // The members Android already translates keep their faces; the form's own remaining
            // sentences (the interval/retention field names, the enable/disable actions, the
            // encryption lines) have no Android resource yet and keep the shared defaults, the
            // same English every other shared dialog ships until its face is mapped.
            strings = AutomaticBackupDialogStrings(
                title = context.getString(R.string.settings_title_auto_backup_password_enc),
                policyNote = context.getString(R.string.settings_desc_auto_backup_password_enc),
                folderField = context.getString(R.string.settings_title_backup_location),
                passwordField = context.getString(R.string.settings_title_backup_password),
                confirmPasswordField = context.getString(R.string.compose_backup_confirm_password_field),
                invalidMessage = context.getString(R.string.settings_desc_auto_backup_requirements),
                close = context.getString(R.string.compose_close)
            )
        )
    }

    private fun apply(
        context: Context,
        settings: Settings,
        isAuthorized: () -> Boolean,
        folder: String,
        password: String,
        minutes: Int,
        keep: Int,
        snapshots: Boolean
    ): Boolean = synchronized(VaultSession.MutationLock) {
        if (!isAuthorized()) return@synchronized false
        if (minutes !in 1..1440 || keep !in 1..100) return@synchronized false
        val uri = runCatching { Uri.parse(folder) }.getOrNull() ?: return@synchronized false
        if (uri.getScheme() != "content") return@synchronized false
        if (snapshots) {
            if (!settings.applyVaultCopyBackupSource(context)) return@synchronized false
        } else {
            if (!settings.setBackupPassword(password)) return@synchronized false
            if (!settings.applyBackupPasswordSource(context, useLogin = false)) return@synchronized false
        }
        settings.setBackupLocation(uri)
        if (!settings.applyAutoBackupMode(context, Constants.AutoBackup.ALL_EDITS)) return@synchronized false
        // The shared form retains any count in 1..100 (the desktop's range); the settings page's
        // choice writer only accepts its five offered counts, so write the same stored string the
        // retention reader reads, within the reader's accepted range.
        val retained = AppPreferences.getDefaultSharedPreferences(context).edit()
            .putString(context.getString(R.string.settings_key_auto_backup_keep), keep.toString()).commit()
        if (!retained) return@synchronized false
        applyAutoBackupMinutes(context, minutes)
    }

    /** The interval from the shared form, retained across opens like the desktop retains it. */
    fun currentAutoBackupMinutes(context: Context): Int =
        AppPreferences.getDefaultSharedPreferences(context)
            .getInt(KEY_MINUTES, PortableAutomaticBackupPolicy.DEFAULT_MINUTES)
            .takeIf { it in 1..1440 } ?: PortableAutomaticBackupPolicy.DEFAULT_MINUTES

    fun applyAutoBackupMinutes(context: Context, minutes: Int): Boolean {
        if (minutes !in 1..1440) return false
        return AppPreferences.getDefaultSharedPreferences(context).edit()
            .putInt(KEY_MINUTES, minutes).commit()
    }
}
