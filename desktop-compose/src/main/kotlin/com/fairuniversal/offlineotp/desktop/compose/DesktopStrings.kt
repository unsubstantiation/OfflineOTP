package com.fairuniversal.offlineotp.desktop.compose

import com.fairuniversal.offlineotp.ui.portable.ComposeLocales
import com.fairuniversal.offlineotp.ui.portable.VaultControllerStrings
import com.fairuniversal.offlineotp.ui.unlock.HardwareUnlockStrings
import com.fairuniversal.offlineotp.ui.vault.AppearanceStrings
import com.fairuniversal.offlineotp.ui.vault.AutoLockStrings
import com.fairuniversal.offlineotp.ui.vault.BackupDialogStrings
import com.fairuniversal.offlineotp.ui.vault.HardwareCopyStrings
import com.fairuniversal.offlineotp.ui.vault.PasswordExportStrings
import com.fairuniversal.offlineotp.ui.vault.StorageLocationStrings
import com.fairuniversal.offlineotp.ui.vault.SharedVaultStrings
import com.fairuniversal.offlineotp.ui.vault.VaultStrings
import com.fairuniversal.offlineotp.ui.vault.SharedEmailDetailsStrings

/**
 * The desktop's wording: the shared Compose roster, in the OS language.
 *
 * The `*Strings` values carry English defaults so previews, tests and hosts without resources render
 * complete sentences. On the phone every field is resolved from the string resources; here the same
 * words live in the shared [ComposeLocales] catalogue, copied from the Android `compose_*` faces (and
 * the two base button keys the Android faces reuse), so the desktop renders the same sentences in the
 * same languages instead of hard English. A key the catalogue does not carry falls back to the English
 * default, which is what every locale shows on the phone for the untranslated keys.
 *
 * The OS locale is read once per process: the desktop has no in-app language switch, exactly as the
 * phone follows the OS language unless one is chosen (the phone's per-app locale override is an
 * Android capability; see docs/settings-feature-parity-2026-11-20.md for the recorded position).
 */
internal object DesktopStrings {
    /** The OS locale tag the wording resolves against, e.g. `de` or `pt-BR`. */
    val locale: String get() = java.util.Locale.getDefault().toLanguageTag()

    /** The translated face of [key], or null when the catalogue has none. */
    fun t(key: String): String? = ComposeLocales.of(locale, key)

    /** The vault screen's wording: every field the translated catalogue covers, over the English defaults. */
    val vault: VaultStrings = vaultFor(locale)

    /** Resolve a complete vault wording value for the host's effective locale. */
    internal fun vaultFor(locale: String?): VaultStrings = SharedVaultStrings.of(locale)

    /** What a vault operation says: the copy-success words from the shared catalogue, the rest untouched. */
    val controller: VaultControllerStrings = VaultControllerStrings().copy(
        copiedToClipboard = t("toast_copied_to_clipboard") ?: VaultControllerStrings().copiedToClipboard
    )

    /** The auto-lock dialog: the phone resolves `cancel`/`save` from the same keys. */
    val autoLock: AutoLockStrings = AutoLockStrings(
        save = t("compose_auto_lock_save") ?: AutoLockStrings().save,
        cancel = t("compose_cancel") ?: AutoLockStrings().cancel
    )

    /** The browser-password export chooser; the phone resolves `cancel` from `compose_cancel`. */
    val passwordExport: PasswordExportStrings = PasswordExportStrings(
        cancel = t("compose_cancel") ?: PasswordExportStrings().cancel
    )

    /** The restore/export dialogs; the phone resolves the confirm-password field and the restore title. */
    val backup: BackupDialogStrings = BackupDialogStrings(
        confirmPasswordField = t("compose_backup_confirm_password_field") ?: BackupDialogStrings().confirmPasswordField,
        modeTitle = t("compose_backup_mode_title") ?: BackupDialogStrings().modeTitle,
        cancel = t("button_cancel") ?: BackupDialogStrings().cancel
    )

    /** The PIN/counter/delete dialogs: the buttons the shared dialogs reuse, in the OS language. */
    val cancel: String = t("compose_cancel") ?: "Cancel"
    val save: String = t("button_save") ?: "Save"

    /**
     * The appearance switch's words. No build ships a translation for them yet — the Android appearance
     * rows are its own settings strings, which were never copied into the shared face — so the English
     * defaults are what every build says until a translated face lands.
     */
    val appearance: AppearanceStrings = AppearanceStrings()

    /**
     * The remaining host-constructed dialogue wording; none of these fields is translated anywhere in
     * the app today (the phone falls back to English for them too), so the defaults are the words on
     * both builds. They are named here so this stays the one place a future translated face lands.
     */
    val emailDetails: SharedEmailDetailsStrings = SharedEmailDetailsStrings()
    val hardwareCopy: HardwareCopyStrings = HardwareCopyStrings()
    val storageLocation: StorageLocationStrings = StorageLocationStrings()
    val hardwareUnlock: HardwareUnlockStrings = HardwareUnlockStrings()
}
