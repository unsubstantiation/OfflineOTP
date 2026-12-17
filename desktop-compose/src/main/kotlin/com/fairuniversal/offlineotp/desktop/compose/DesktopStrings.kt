package com.fairuniversal.offlineotp.desktop.compose

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.fairuniversal.offlineotp.ui.portable.ComposeLocales
import com.fairuniversal.offlineotp.ui.portable.VaultControllerStrings
import com.fairuniversal.offlineotp.ui.unlock.HardwareUnlockStrings
import com.fairuniversal.offlineotp.ui.unlock.HardwareUnlockWording
import com.fairuniversal.offlineotp.ui.vault.AppearanceStrings
import com.fairuniversal.offlineotp.ui.vault.AutoLockStrings
import com.fairuniversal.offlineotp.ui.vault.BackupDialogStrings
import com.fairuniversal.offlineotp.ui.vault.BackupDialogWording
import com.fairuniversal.offlineotp.ui.vault.HardwareCopyStrings
import com.fairuniversal.offlineotp.ui.vault.HardwareCopyWording
import com.fairuniversal.offlineotp.ui.vault.PasswordExportStrings
import com.fairuniversal.offlineotp.ui.vault.PasswordExportWording
import com.fairuniversal.offlineotp.ui.vault.SharedEmailDetailsStrings
import com.fairuniversal.offlineotp.ui.vault.SharedEmailDetailsWording
import com.fairuniversal.offlineotp.ui.vault.SharedVaultStrings
import com.fairuniversal.offlineotp.ui.vault.StorageLocationStrings
import com.fairuniversal.offlineotp.ui.vault.StorageLocationWording
import com.fairuniversal.offlineotp.ui.vault.VaultStrings

/**
 * The desktop's wording: the shared Compose roster, in the chosen language.
 *
 * The `*Strings` values carry English defaults so previews, tests and hosts without resources render
 * complete sentences. On the phone every field is resolved from the string resources; here the same
 * words live in the shared [ComposeLocales] catalogue, copied from the Android `compose_*` faces (and
 * the two base button keys the Android faces reuse), so the desktop renders the same sentences in the
 * same languages instead of hard English. A key the catalogue does not carry falls back to the English
 * default, which is what every locale shows on the phone for the untranslated keys.
 *
 * The per-app language override is the shared settings choice (`ui_language`, the desktop twin of
 * the phone's `pref_lang`): `system` follows the OS locale, any other stored value wins. The faces
 * below resolve on each read, so saving a language rewords the open window without restarting it,
 * exactly as the phone recreates its activity for the same choice.
 */
internal object DesktopStrings {
    /** The stored override's tag, or null when the wording follows the OS locale. Compose state,
     * so a composition that reads [locale] rewords itself when the choice is saved. */
    var localeOverride: String? by mutableStateOf<String?>(null)

    /** The effective locale tag the wording resolves against, e.g. `de` or `pt-BR`. */
    val locale: String get() = localeOverride ?: java.util.Locale.getDefault().toLanguageTag()

    /** Record the settings choice: `system` clears the override; anything else is normalized to a
     * BCP-47 tag (the stored values are the phone's tags, `pt_BR`/`in`/`iw` included). */
    fun applyLanguageChoice(value: String) {
        localeOverride = if (value == "system") null
            else java.util.Locale.forLanguageTag(value.replace('_', '-')).toLanguageTag()
    }

    /** The translated face of [key], or null when the catalogue has none. */
    fun t(key: String): String? = ComposeLocales.of(locale, key)

    /** The vault screen's wording: every field the translated catalogue covers, over the English defaults. */
    val vault: VaultStrings get() = vaultFor(locale)

    /** Resolve a complete vault wording value for the host's effective locale. */
    internal fun vaultFor(locale: String?): VaultStrings = SharedVaultStrings.of(locale)

    /** What a vault operation says: the copy-success words from the shared catalogue, the rest untouched. */
    val controller: VaultControllerStrings = VaultControllerStrings().copy(
        copiedToClipboard = t("toast_copied_to_clipboard") ?: VaultControllerStrings().copiedToClipboard
    )

    /** The auto-lock dialog: the phone resolves `cancel`/`save` from the same keys. */
    val autoLock: AutoLockStrings get() = AutoLockStrings(
        save = t("compose_auto_lock_save") ?: AutoLockStrings().save,
        cancel = t("compose_cancel") ?: AutoLockStrings().cancel
    )

    /** The browser-password export chooser. */
    val passwordExport: PasswordExportStrings get() = PasswordExportWording.of(locale)

    /** The restore/export dialogs. */
    val backup: BackupDialogStrings get() = BackupDialogWording.of(locale)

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
    val emailDetails: SharedEmailDetailsStrings get() = SharedEmailDetailsWording.of(locale)
    val hardwareCopy: HardwareCopyStrings get() = HardwareCopyWording.of(locale)
    val storageLocation: StorageLocationStrings get() = StorageLocationWording.of(locale)
    val hardwareUnlock: HardwareUnlockStrings get() = HardwareUnlockWording.of(locale)
}
