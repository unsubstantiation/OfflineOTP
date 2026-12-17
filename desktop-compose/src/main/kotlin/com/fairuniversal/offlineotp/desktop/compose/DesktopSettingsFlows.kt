package com.fairuniversal.offlineotp.desktop.compose

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import com.fairuniversal.offlineotp.desktop.control.DesktopVaultState
import com.fairuniversal.offlineotp.desktop.control.VaultController
import com.fairuniversal.offlineotp.desktop.storage.DesktopAutomaticBackupStore
import com.fairuniversal.offlineotp.ui.portable.AuthenticationMethod
import com.fairuniversal.offlineotp.ui.portable.AuthenticationSelectionFlow
import com.fairuniversal.offlineotp.ui.portable.AuthenticationSelectionPort
import com.fairuniversal.offlineotp.ui.portable.BackupPasswordFlow
import com.fairuniversal.offlineotp.ui.portable.BackupPasswordPort
import com.fairuniversal.offlineotp.ui.portable.BackupPasswordSource
import com.fairuniversal.offlineotp.ui.portable.BackupSourceFlow
import com.fairuniversal.offlineotp.ui.portable.BackupSourcePort
import com.fairuniversal.offlineotp.ui.portable.BooleanSetting
import com.fairuniversal.offlineotp.ui.portable.BooleanSettingsFlow
import com.fairuniversal.offlineotp.ui.portable.BooleanSettingsKind
import com.fairuniversal.offlineotp.ui.portable.BooleanSettingsPort
import com.fairuniversal.offlineotp.ui.portable.ChoiceSettingsFlow
import com.fairuniversal.offlineotp.ui.portable.ChoiceSettingsKind
import com.fairuniversal.offlineotp.ui.portable.ChoiceSettingsDefaults
import com.fairuniversal.offlineotp.ui.portable.ChoiceSettingsPort
import com.fairuniversal.offlineotp.ui.portable.ChoiceSettingsStrings
import com.fairuniversal.offlineotp.ui.portable.EncryptionSelectionFlow
import com.fairuniversal.offlineotp.ui.portable.EncryptionSelectionPort
import com.fairuniversal.offlineotp.ui.portable.KeyStoreResetFlow
import com.fairuniversal.offlineotp.ui.portable.KeyStoreResetPort
import com.fairuniversal.offlineotp.ui.portable.NumericSettingsFlow
import com.fairuniversal.offlineotp.ui.portable.PortableAppearance
import com.fairuniversal.offlineotp.ui.portable.NumericSettingsPort
import com.fairuniversal.offlineotp.ui.portable.NumericSettingsSchema
import com.fairuniversal.offlineotp.ui.portable.NumericSettingsStrings
import com.fairuniversal.offlineotp.ui.portable.PortableAutomaticBackupPolicy
import com.fairuniversal.offlineotp.ui.portable.PortablePageChrome
import com.fairuniversal.offlineotp.ui.portable.PortableTapMode
import com.fairuniversal.offlineotp.ui.portable.VaultEncryptionMethod
import com.fairuniversal.offlineotp.ui.portable.VaultSentences
import com.fairuniversal.offlineotp.ui.vault.AuthenticationSelectionFlowContent
import com.fairuniversal.offlineotp.ui.vault.BackupPasswordFlowContent
import com.fairuniversal.offlineotp.ui.vault.BackupPasswordForm
import com.fairuniversal.offlineotp.ui.vault.BackupSourceFlowContent
import com.fairuniversal.offlineotp.ui.vault.BooleanSettingsFlowContent
import com.fairuniversal.offlineotp.ui.vault.ChoiceSettingsFlowContent
import com.fairuniversal.offlineotp.ui.vault.EncryptionSelectionFlowContent
import com.fairuniversal.offlineotp.ui.vault.KeyStoreResetFlowContent
import com.fairuniversal.offlineotp.ui.vault.NumericSettingsFlowContent

/**
 * The desktop ports of the shared settings flows, and the one dialog family that renders them.
 *
 * The phone reaches these rows through `AndroidBooleanSettings`/`AndroidChoiceSettings` over its
 * `Settings` store; this file is the same construction over [VaultController] and the desktop's
 * encrypted automatic-backup record. Nothing here branches on the host: the flows own validation,
 * failure retention and completion, and the port only reads/writes storage and answers whether
 * the session that opened the dialog is still the live one. Wording resolves through the shared
 * catalogue with the flows' English fallbacks, exactly as the desktop's other untranslated faces.
 */

/** One open settings dialog: its flow/form plus the single close that retires it. */
internal sealed interface DesktopSettingsDialog {
    // The flow keeps its kind private; the wrapper [kind] is the host's own record of it, for the
    // save follow-ups that depend on which settings form just completed.
    class BooleanSettings(val kind: BooleanSettingsKind, val flow: BooleanSettingsFlow) : DesktopSettingsDialog
    class Choice(val flow: ChoiceSettingsFlow) : DesktopSettingsDialog
    class Numeric(val flow: NumericSettingsFlow) : DesktopSettingsDialog
    class Authentication(val flow: AuthenticationSelectionFlow) : DesktopSettingsDialog
    class Encryption(val flow: EncryptionSelectionFlow) : DesktopSettingsDialog
    class BackupPassword(val form: BackupPasswordForm) : DesktopSettingsDialog
    class BackupSource(val flow: BackupSourceFlow) : DesktopSettingsDialog
    class KeyStoreReset(val flow: KeyStoreResetFlow) : DesktopSettingsDialog

    fun close() {
        when (this) {
            is BooleanSettings -> flow.close()
            is Choice -> flow.close()
            is Numeric -> flow.close()
            is Authentication -> flow.close()
            is Encryption -> flow.close()
            is BackupPassword -> form.close()
            is BackupSource -> flow.close()
            is KeyStoreReset -> flow.close()
        }
    }
}

/** Host effects a completed flow may ask for; the flows themselves never invoke them. */
internal class DesktopSettingsHostActions(
    /** Open the vault password change (authentication PASSWORD_ENTRY / encryption AUTHENTICATE_PASSWORD). */
    val onPasswordEntry: () -> Unit,
    /** Open hardware-unlock enrollment (the DEVICE answer, unreachable while password encryption holds). */
    val onDeviceAuthentication: () -> Unit,
    /** A language choice was saved; the host rewords the window. */
    val onLanguageChosen: (String) -> Unit,
    /** A theme choice was saved; the host re-resolves the shared theme from storage. */
    val onAppearancePersisted: () -> Unit,
    /** The automatic-backup record changed under the dialog; the host refreshes its session. */
    val onAutomaticBackupSaved: () -> Unit,
    /** The keystore-reset dialog was confirmed; the host removes its device-bound credential. */
    val onClearDeviceCredential: () -> Unit
)

/**
 * The automatic-backup record as the settings flows see it. Implemented in the vault composition,
 * where the store, the session key and the live backup session already meet.
 */
internal class DesktopAutomaticBackupAccess(
    /** Whether a configuration exists that enabling automatic backups could resume. */
    val ready: () -> Boolean,
    /** The stored mode word: `off`, `new_entries` or `all_edits`. */
    val mode: () -> String,
    /** Apply a mode word; enabling resumes the stored configuration. */
    val applyMode: (String) -> Boolean,
    /** The retention the choice row offers (stored configuration first, settings default second). */
    val keep: () -> Int,
    /** Apply a retention choice to the configuration, or to the pre-configuration default. */
    val applyKeep: (Int) -> Boolean,
    /** Where a first configuration would write until the user picks a folder. */
    val defaultFolder: () -> String,
    /** The stored configuration, or null when automatic backups were never configured. */
    val load: () -> DesktopAutomaticBackupStore.Configuration?,
    /** Persist a configuration built by a settings flow. */
    val save: (DesktopAutomaticBackupStore.Configuration) -> Boolean
)

/** Renders the one open settings dialog through the shared flow surfaces every host renders. */
@Composable
internal fun DesktopSettingsDialogContent(
    dialog: DesktopSettingsDialog,
    actions: DesktopSettingsHostActions,
    onDismiss: () -> Unit,
    onSaved: () -> Unit
) {
    fun done() {
        dialog.close()
        onSaved()
    }
    when (dialog) {
        is DesktopSettingsDialog.BooleanSettings -> {
            DisposableEffect(dialog.flow) { onDispose { dialog.flow.close() } }
            BooleanSettingsFlowContent(
                flow = dialog.flow,
                // Screen-privacy refresh and notification permission are phone effects; the desktop
                // reads these values where it acts, so a saved form needs no follow-up here.
                onSaved = { done() },
                onDismiss = { dialog.flow.close(); onDismiss() }
            )
        }
        is DesktopSettingsDialog.Choice -> {
            DisposableEffect(dialog.flow) { onDispose { dialog.flow.close() } }
            ChoiceSettingsFlowContent(
                flow = dialog.flow,
                onSaved = {
                    when (dialog.flow.kind) {
                        ChoiceSettingsKind.LANGUAGE ->
                            actions.onLanguageChosen(dialog.flow.kind.values[dialog.flow.selectedIndex])
                        ChoiceSettingsKind.THEME_MODE,
                        ChoiceSettingsKind.THEME,
                        ChoiceSettingsKind.BLACK_AUTO -> actions.onAppearancePersisted()
                        else -> Unit
                    }
                    done()
                },
                onDismiss = { dialog.flow.close(); onDismiss() }
            )
        }
        is DesktopSettingsDialog.Numeric -> {
            DisposableEffect(dialog.flow) { onDispose { dialog.flow.close() } }
            NumericSettingsFlowContent(
                flow = dialog.flow,
                onSaved = { done() },
                onDismiss = { dialog.flow.close(); onDismiss() }
            )
        }
        is DesktopSettingsDialog.Authentication -> AuthenticationSelectionFlowContent(
            flow = dialog.flow,
            onSelected = { action ->
                dialog.flow.close()
                when (action) {
                    com.fairuniversal.offlineotp.ui.portable.AuthenticationSelectionAction.PASSWORD_ENTRY,
                    com.fairuniversal.offlineotp.ui.portable.AuthenticationSelectionAction.DISABLE ->
                        actions.onPasswordEntry()
                    com.fairuniversal.offlineotp.ui.portable.AuthenticationSelectionAction.DEVICE ->
                        actions.onDeviceAuthentication()
                }
                onSaved()
            },
            onDismiss = { dialog.flow.close(); onDismiss() }
        )
        is DesktopSettingsDialog.Encryption -> EncryptionSelectionFlowContent(
            flow = dialog.flow,
            onSelected = { action ->
                dialog.flow.close()
                when (action) {
                    com.fairuniversal.offlineotp.ui.portable.EncryptionSelectionAction.AUTHENTICATE_PASSWORD ->
                        actions.onPasswordEntry()
                    com.fairuniversal.offlineotp.ui.portable.EncryptionSelectionAction.DEVICE_KEY ->
                        actions.onDeviceAuthentication()
                    com.fairuniversal.offlineotp.ui.portable.EncryptionSelectionAction.UNCHANGED -> Unit
                }
                onSaved()
            },
            onDismiss = { dialog.flow.close(); onDismiss() }
        )
        is DesktopSettingsDialog.BackupPassword -> BackupPasswordFlowContent(
            form = dialog.form,
            onSaved = { done(); actions.onAutomaticBackupSaved() },
            onDismiss = { dialog.form.close(); onDismiss() }
        )
        is DesktopSettingsDialog.BackupSource -> BackupSourceFlowContent(
            flow = dialog.flow,
            onSaved = { done(); actions.onAutomaticBackupSaved() },
            onDismiss = { dialog.flow.close(); onDismiss() }
        )
        is DesktopSettingsDialog.KeyStoreReset -> KeyStoreResetFlowContent(
            flow = dialog.flow,
            onConfirmed = { dialog.flow.close(); actions.onClearDeviceCredential(); onSaved() },
            onDismiss = { dialog.flow.close(); onDismiss() }
        )
    }
}

internal fun desktopBooleanSettingsFlow(
    controller: VaultController,
    vault: DesktopVaultState,
    kind: BooleanSettingsKind,
    isCurrent: () -> Boolean
): BooleanSettingsFlow {
    val epoch = vault.generation
    val port = object : BooleanSettingsPort {
        override fun generation(): Long = vault.generation
        override fun authorized(): Boolean = isCurrent() && vault.generation == epoch

        override fun read(kind: BooleanSettingsKind): Map<BooleanSetting, Boolean> = when (kind) {
            BooleanSettingsKind.PANIC -> controller.savedPanicActions().let { tokens -> mapOf(
                BooleanSetting.PANIC_WIPE_ACCOUNTS to ("accounts" in tokens),
                BooleanSetting.PANIC_RESET_SETTINGS to ("settings" in tokens)) }
            BooleanSettingsKind.BACKUP_BROADCASTS -> mapOf(
                BooleanSetting.ENCRYPTED_BACKUP_BROADCAST to controller.savedBackupBroadcasts())
            BooleanSettingsKind.SCREEN_PRIVACY -> mapOf(
                BooleanSetting.ALLOW_SCREENSHOTS to controller.savedAllowScreenshots(),
                BooleanSetting.HIDE_IN_APP_SWITCHER to controller.savedHideInAppSwitcher(),
                BooleanSetting.RELOCK_ON_SCREEN_OFF to controller.savedRelockOnBackground())
            BooleanSettingsKind.INPUT_PROTECTION -> mapOf(
                BooleanSetting.BLOCK_ACCESSIBILITY to controller.savedBlockAccessibility(),
                BooleanSetting.BLOCK_AUTOFILL to controller.savedBlockAutofill(),
                BooleanSetting.AUTO_UNLOCK_AFTER_AUTOFILL to controller.savedAutoUnlockAfterAutofill())
            BooleanSettingsKind.VAULT_BEHAVIOR -> mapOf(
                BooleanSetting.MINIMIZE_ON_COPY to controller.savedMinimizeOnCopy(),
                BooleanSetting.FOCUS_SEARCH_ON_START to controller.savedFocusSearchOnStart(),
                BooleanSetting.HIDE_GLOBAL_TIMEOUT to controller.savedHideGlobalTimeout())
            BooleanSettingsKind.BACKUP_FILES -> mapOf(
                BooleanSetting.APPEND_DATE_TIME to controller.savedBackupAppendDateTime(),
                BooleanSetting.ASK_FOR_DESTINATION to controller.savedBackupAsk())
        }

        override fun save(kind: BooleanSettingsKind, values: Map<BooleanSetting, Boolean>): Boolean {
            if (!authorized()) return false
            return when (kind) {
                BooleanSettingsKind.PANIC -> controller.trySavePanicActions(
                    values.filterValues { it }.keys.mapNotNull { it.policyValue }.toSet())
                BooleanSettingsKind.BACKUP_BROADCASTS -> controller.trySaveBackupBroadcasts(
                    values[BooleanSetting.ENCRYPTED_BACKUP_BROADCAST] == true)
                BooleanSettingsKind.SCREEN_PRIVACY ->
                    controller.trySaveAllowScreenshots(values.getValue(BooleanSetting.ALLOW_SCREENSHOTS)) &&
                        controller.trySaveHideInAppSwitcher(values.getValue(BooleanSetting.HIDE_IN_APP_SWITCHER)) &&
                        controller.trySaveRelockOnBackground(values.getValue(BooleanSetting.RELOCK_ON_SCREEN_OFF))
                BooleanSettingsKind.INPUT_PROTECTION ->
                    controller.trySaveBlockAccessibility(values.getValue(BooleanSetting.BLOCK_ACCESSIBILITY)) &&
                        controller.trySaveBlockAutofill(values.getValue(BooleanSetting.BLOCK_AUTOFILL)) &&
                        controller.trySaveAutoUnlockAfterAutofill(values.getValue(BooleanSetting.AUTO_UNLOCK_AFTER_AUTOFILL))
                BooleanSettingsKind.VAULT_BEHAVIOR ->
                    controller.trySaveMinimizeOnCopy(values.getValue(BooleanSetting.MINIMIZE_ON_COPY)) &&
                        controller.trySaveFocusSearchOnStart(values.getValue(BooleanSetting.FOCUS_SEARCH_ON_START)) &&
                        controller.trySaveHideGlobalTimeout(values.getValue(BooleanSetting.HIDE_GLOBAL_TIMEOUT))
                BooleanSettingsKind.BACKUP_FILES ->
                    controller.trySaveBackupAppendDateTime(values.getValue(BooleanSetting.APPEND_DATE_TIME)) &&
                        controller.trySaveBackupAsk(values.getValue(BooleanSetting.ASK_FOR_DESTINATION))
            }
        }
    }
    return BooleanSettingsFlow(kind, port)
}

internal fun desktopChoiceSettingsFlow(
    controller: VaultController,
    vault: DesktopVaultState,
    kind: ChoiceSettingsKind,
    isCurrent: () -> Boolean,
    autoBackup: DesktopAutomaticBackupAccess
): ChoiceSettingsFlow {
    val epoch = vault.generation
    val port = object : ChoiceSettingsPort {
        override fun generation(): Long = vault.generation
        override fun authorized(): Boolean = isCurrent() && vault.generation == epoch

        override fun read(kind: ChoiceSettingsKind): String = when (kind) {
            ChoiceSettingsKind.LANGUAGE -> controller.savedLanguage()
            // One stored value (`ui_theme`), read through the vocabulary the phone's mode pair also uses.
            ChoiceSettingsKind.THEME_MODE -> PortableAppearance.mode(controller.savedTheme())
            ChoiceSettingsKind.THEME -> PortableAppearance.theme(controller.savedTheme()) ?: PortableAppearance.DARK
            ChoiceSettingsKind.BLACK_AUTO -> controller.savedThemeBlackAuto().toString()
            ChoiceSettingsKind.SINGLE_TAP -> controller.savedTapSingle().name
            ChoiceSettingsKind.DOUBLE_TAP -> controller.savedTapDouble().name
            ChoiceSettingsKind.SPECIAL_FEATURES -> controller.savedSpecialFeatures().toString()
            ChoiceSettingsKind.AUTO_BACKUP_MODE -> autoBackup.mode()
            ChoiceSettingsKind.BACKUP_RETENTION -> retentionChoice(autoBackup.keep()).toString()
        }

        override fun labels(kind: ChoiceSettingsKind): Map<String, String>? = when (kind) {
            ChoiceSettingsKind.LANGUAGE -> LANGUAGE_LABELS +
                ("system" to PortablePageChrome.systemDefaultLanguage(DesktopStrings.locale))
            ChoiceSettingsKind.THEME_MODE -> mapOf("auto" to "Auto", "manual" to "Manual")
            ChoiceSettingsKind.THEME -> mapOf(
                "light" to "Light theme", "dark" to "Dark theme", "black" to "Black theme")
            ChoiceSettingsKind.BLACK_AUTO -> mapOf(
                "false" to "Use dark theme", "true" to "Use black theme")
            ChoiceSettingsKind.SINGLE_TAP, ChoiceSettingsKind.DOUBLE_TAP -> TAP_LABELS
            ChoiceSettingsKind.SPECIAL_FEATURES -> mapOf("false" to "Off", "true" to "On")
            ChoiceSettingsKind.AUTO_BACKUP_MODE -> mapOf(
                "off" to "Off", "new_entries" to "New Entries", "all_edits" to "Any Edits")
            ChoiceSettingsKind.BACKUP_RETENTION ->
                com.fairuniversal.offlineotp.domain.AutomaticBackupRetention.KEEP_CHOICES.associate { keep ->
                    keep.toString() to if (keep == 0) "Off (keep everything)" else "Keep $keep"
                }
        }

        override fun automaticBackupReady(): Boolean = autoBackup.ready()

        override fun save(kind: ChoiceSettingsKind, value: String): Boolean {
            if (!authorized() || value !in kind.values) return false
            return when (kind) {
                ChoiceSettingsKind.LANGUAGE -> controller.trySaveLanguage(value)
                ChoiceSettingsKind.THEME_MODE -> if (value == PortableAppearance.AUTO) {
                    controller.trySaveAppearance(PortableAppearance.SYSTEM, controller.savedThemeBlackAuto())
                } else {
                    val manual = PortableAppearance.theme(controller.savedTheme()) ?: PortableAppearance.DARK
                    controller.trySaveAppearance(manual, false)
                }
                ChoiceSettingsKind.THEME -> controller.trySaveAppearance(
                    value, PortableAppearance.value(controller.savedTheme()) == PortableAppearance.SYSTEM &&
                        controller.savedThemeBlackAuto())
                ChoiceSettingsKind.BLACK_AUTO ->
                    controller.trySaveAppearance(PortableAppearance.SYSTEM, value == "true")
                ChoiceSettingsKind.SINGLE_TAP -> controller.trySaveTapSingle(desktopTapMode(value))
                ChoiceSettingsKind.DOUBLE_TAP -> controller.trySaveTapDouble(desktopTapMode(value))
                ChoiceSettingsKind.SPECIAL_FEATURES ->
                    controller.trySaveSpecialFeatures(value.toBooleanStrict())
                ChoiceSettingsKind.AUTO_BACKUP_MODE -> autoBackup.applyMode(value)
                ChoiceSettingsKind.BACKUP_RETENTION -> autoBackup.applyKeep(value.toInt())
            }
        }
    }
    val titleKey = when (kind) {
        ChoiceSettingsKind.SPECIAL_FEATURES -> "about_title_special_features"
        ChoiceSettingsKind.SINGLE_TAP -> "settings_title_tap_single"
        ChoiceSettingsKind.DOUBLE_TAP -> "settings_title_tap_double"
        ChoiceSettingsKind.AUTO_BACKUP_MODE -> "settings_title_auto_backup_password_enc"
        ChoiceSettingsKind.BACKUP_RETENTION -> "settings_title_auto_backup_keep"
        ChoiceSettingsKind.LANGUAGE -> "settings_title_lang"
        ChoiceSettingsKind.THEME_MODE -> "settings_title_theme_mode"
        ChoiceSettingsKind.THEME -> "settings_title_theme"
        ChoiceSettingsKind.BLACK_AUTO -> "settings_title_theme_black_auto"
    }
    return ChoiceSettingsFlow(kind, port, ChoiceSettingsStrings(
        title = DesktopStrings.t(titleKey) ?: kind.title,
        introduction = when (kind) {
            ChoiceSettingsKind.SPECIAL_FEATURES ->
                DesktopStrings.t("about_dialog_special_features") ?: kind.introduction
            ChoiceSettingsKind.BACKUP_RETENTION ->
                DesktopStrings.t("settings_desc_auto_backup_keep") ?: kind.introduction
            ChoiceSettingsKind.AUTO_BACKUP_MODE ->
                DesktopStrings.t("settings_desc_auto_backup_password_enc") ?: ""
            else -> ""
        },
        save = DesktopStrings.t("button_ok") ?: "OK",
        cancel = DesktopStrings.t("button_cancel") ?: "Cancel",
        saveFailed = DesktopStrings.t("settings_save_failed")
            ?: VaultSentences.preferences.settingSaveFailed,
        requirements = DesktopStrings.t("settings_desc_auto_backup_requirements")
            ?: ChoiceSettingsDefaults.AUTO_BACKUP_REQUIREMENTS
    ))
}

internal fun desktopRevealTimeoutFlow(
    controller: VaultController,
    vault: DesktopVaultState,
    isCurrent: () -> Boolean
): NumericSettingsFlow {
    val epoch = vault.generation
    return NumericSettingsFlow(NumericSettingsSchema.REVEAL_TIMEOUT, object : NumericSettingsPort {
        override fun generation(): Long = vault.generation
        override fun authorized(): Boolean = isCurrent() && vault.generation == epoch
        // Stored 0 means "no explicit timeout"; the editor opens on the phone's default instead.
        override fun read(): Int =
            controller.savedTapToRevealTimeoutSeconds().takeIf { it in 5..60 } ?: 30
        override fun save(value: Int): Boolean =
            authorized() && controller.trySaveTapToRevealTimeoutSeconds(value)
    }, NumericSettingsStrings(
        title = DesktopStrings.t("settings_title_tap_to_reveal_timeout") ?: "Tap-to-reveal timeout",
        inputLabel = DesktopStrings.t("settings_desc_tap_to_reveal_timeout") ?: "Seconds",
        save = DesktopStrings.t("button_ok") ?: "OK",
        cancel = DesktopStrings.t("button_cancel") ?: "Cancel",
        saveFailed = DesktopStrings.t("settings_save_failed")
            ?: VaultSentences.preferences.settingSaveFailed
    ))
}

internal fun desktopAuthenticationFlow(
    vault: DesktopVaultState,
    isCurrent: () -> Boolean
): AuthenticationSelectionFlow {
    val epoch = vault.generation
    return AuthenticationSelectionFlow(object : AuthenticationSelectionPort {
        override fun generation(): Long = vault.generation
        override fun authorized(): Boolean = isCurrent() && vault.generation == epoch
        // The desktop vault always opens with the vault password; the security key is an
        // additional quick-unlock, never a replacement the password encryption would allow.
        override fun current(): AuthenticationMethod = AuthenticationMethod.PASSWORD
        override fun passwordEncryption(): Boolean = true
        override fun deviceSecure(): Boolean = false
        override fun labels(): Map<AuthenticationMethod, String> = mapOf(
            AuthenticationMethod.NONE to "None",
            AuthenticationMethod.PASSWORD to "Password",
            AuthenticationMethod.DEVICE to "Device credentials"
        )
    })
}

internal fun desktopEncryptionFlow(
    vault: DesktopVaultState,
    isCurrent: () -> Boolean
): EncryptionSelectionFlow {
    val epoch = vault.generation
    return EncryptionSelectionFlow(object : EncryptionSelectionPort {
        override fun generation(): Long = vault.generation
        override fun authorized(): Boolean = isCurrent() && vault.generation == epoch
        override fun current(): VaultEncryptionMethod = VaultEncryptionMethod.PASSWORD
        // The desktop vault file is portable by construction; the shared flow keeps the
        // device-key choice disabled for exactly that reason, on every build alike.
        override fun portableVault(): Boolean = true
        override fun passwordAuthentication(): Boolean = true
        override fun hasPassword(): Boolean = true
        override fun labels(): Map<VaultEncryptionMethod, String> = mapOf(
            VaultEncryptionMethod.KEYSTORE to "Device keystore",
            VaultEncryptionMethod.PASSWORD to "Password"
        )
    })
}

internal fun desktopBackupPasswordFlow(
    vault: DesktopVaultState,
    isCurrent: () -> Boolean,
    savePassword: (String) -> Boolean
): BackupPasswordFlow {
    val epoch = vault.generation
    return BackupPasswordFlow(object : BackupPasswordPort {
        override fun generation(): Long = vault.generation
        override fun authorized(): Boolean = isCurrent() && vault.generation == epoch
        override fun save(value: String): Boolean = isCurrent() && vault.generation == epoch && savePassword(value)
    })
}

internal fun desktopBackupSourceFlow(
    vault: DesktopVaultState,
    isCurrent: () -> Boolean,
    autoBackup: DesktopAutomaticBackupAccess
): BackupSourceFlow {
    val epoch = vault.generation
    return BackupSourceFlow(object : BackupSourcePort {
        override fun generation(): Long = vault.generation
        override fun authorized(): Boolean = isCurrent() && vault.generation == epoch

        override fun read(): BackupPasswordSource = autoBackup.load()?.use { config ->
            when {
                config.vaultCopy -> BackupPasswordSource.VAULT_COPY
                config.password.isNotEmpty() -> BackupPasswordSource.SEPARATE_PASSWORD
                else -> BackupPasswordSource.VAULT_PASSWORD
            }
        } ?: BackupPasswordSource.VAULT_COPY

        override fun hasLegacyPassword(): Boolean = false

        override fun save(source: BackupPasswordSource, removeLegacy: Boolean): Boolean {
            if (!authorized()) return false
            // Copy what the new record needs out of the loaded one, then retire the loaded copy.
            val current = autoBackup.load()
            val folder = current?.folder ?: autoBackup.defaultFolder()
            val minutes = current?.minutes ?: PortableAutomaticBackupPolicy.DEFAULT_MINUTES
            val keep = current?.keep ?: PortableAutomaticBackupPolicy.DEFAULT_RETENTION
            val storedPassword = current?.password?.takeIf { it.isNotEmpty() }?.copyOf()
            current?.close()
            val config = when (source) {
                // On the desktop the login-derived answer and the vault-copy answer are the same
                // record: backups sealed under the vault key itself.
                BackupPasswordSource.VAULT_COPY, BackupPasswordSource.VAULT_PASSWORD ->
                    DesktopAutomaticBackupStore.Configuration(
                        folder, charArrayOf(), minutes, keep, vaultCopy = true)
                BackupPasswordSource.SEPARATE_PASSWORD -> {
                    val password = storedPassword ?: return false
                    DesktopAutomaticBackupStore.Configuration(
                        folder, password, minutes, keep, vaultCopy = false)
                }
            }
            if (storedPassword !== config.password) storedPassword?.fill('\u0000')
            return config.use { autoBackup.save(it) }
        }
    })
}

internal fun desktopKeyStoreResetFlow(
    controller: VaultController,
    vault: DesktopVaultState,
    isCurrent: () -> Boolean
): KeyStoreResetFlow {
    val epoch = vault.generation
    return KeyStoreResetFlow(object : KeyStoreResetPort {
        override fun generation(): Long = vault.generation
        override fun authorized(): Boolean = isCurrent() && vault.generation == epoch
        override fun specialFeaturesEnabled(): Boolean = controller.savedSpecialFeatures()
        override fun encryption(): VaultEncryptionMethod = VaultEncryptionMethod.PASSWORD
    })
}

/** The nearest offered retention at or below a stored one (configurations may hold any 1..100). */
private fun retentionChoice(keep: Int): Int =
    com.fairuniversal.offlineotp.domain.AutomaticBackupRetention.KEEP_CHOICES
        .filter { it <= keep }.maxOrNull() ?: 0

/** The tap gesture this host can perform for a shared choice word. */
private fun desktopTapMode(value: String): PortableTapMode = when (value) {
    "NOTHING" -> PortableTapMode.NOTHING
    "REVEAL" -> PortableTapMode.REVEAL
    // COPY_BACKGROUND / SEND_KEYSTROKES have no desktop performance; the stored foreign token is
    // preserved by the controller's store-token rule when one is already saved.
    else -> PortableTapMode.COPY
}

/** The language names exactly as the phone's picker spells them. */
private val LANGUAGE_LABELS: Map<String, String> = mapOf(
    "ast" to "Asturianu", "in" to "Bahasa Indonesia", "ca" to "Català", "de" to "Deutsch",
    "en" to "English", "es" to "Español", "eu" to "Euskara", "fr" to "Français",
    "gl" to "Galego", "it" to "Italiano", "hu" to "Magyar", "nl" to "Nederlands",
    "pl" to "Polski", "pt_BR" to "Português (Brasil)", "sk" to "Slovenčina",
    "sl" to "Slovenščina", "sv" to "Svenska", "tr" to "Türkçe", "cs" to "Čeština",
    "el" to "Ελληνικά", "ru" to "Русский", "uk" to "Українська", "bg" to "български",
    "sr" to "српски", "iw" to "עִברִית", "ar" to "العربية", "fa" to "فارسی",
    "hi" to "हिन्दी", "ja" to "日本語", "zh_CN" to "简体中文", "zh_TW" to "繁體中文"
)

private val TAP_LABELS: Map<String, String> = mapOf(
    "NOTHING" to "Nothing",
    "REVEAL" to "Reveal/Hide",
    "COPY" to "Copy",
    "COPY_BACKGROUND" to "Copy and go to background",
    "SEND_KEYSTROKES" to "Share as keystrokes"
)
