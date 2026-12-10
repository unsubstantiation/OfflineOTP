package com.fairuniversal.offlineotp.ui

import android.content.Context
import com.fairuniversal.offlineotp.ui.vault.SharedVaultStrings
import com.fairuniversal.offlineotp.ui.vault.VaultStrings

/**
 * The Android face of the shared wording catalogue.
 *
 * The words come from the shared [com.fairuniversal.offlineotp.ui.portable.ComposeLocales] catalogue,
 * which is generated from the Android `values-<lang>/strings*.xml` faces (`scripts/generate-shared-compose-
 * locales.py`); [SharedVaultStrings.of] is the one resolver every Compose host reads, so a word added
 * to the catalogue appears on the phone, the desktop and the previews from the same statement.
 * Field-by-field coverage of the catalogue is checked by `scripts/tests/test_android_vault_strings.py`.
 */
object AndroidVaultStrings {
    fun of(context: Context): VaultStrings = SharedVaultStrings.of(AndroidLocale.of(context))

    /**
     * The timestamp row's label, which carries its stored state — the sentence the tools bar and the
     * backups page have always shown, in the activity's locale.
     */
    fun backupTimestamp(context: Context, enabled: Boolean): String =
        SharedVaultStrings.backupTimestamp(AndroidLocale.of(context), enabled)
}
