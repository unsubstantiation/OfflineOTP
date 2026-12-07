package com.fairuniversal.offlineotp.ui

import android.content.Context
import com.fairuniversal.offlineotp.R
import com.fairuniversal.offlineotp.ui.unlock.SharedSetupWizardStrings

/**
 * The Android translation of the shared first-run wizard.
 *
 * The flow, its three steps and its gate are `ui-foundation`'s; this object only resolves their
 * words from the app's resources, the way `AndroidBackupDialogStrings` resolves the restore
 * dialog's. There is no encryption-type wording and no Android-backup wording because there is no
 * such step on any build: a new vault is always password-encrypted, and the app does not support
 * Android cloud backup.
 */
object AndroidSetupWizardStrings {
    fun of(context: Context): SharedSetupWizardStrings {
        val res = context.resources
        return SharedSetupWizardStrings(
            welcomeTitle = res.getString(R.string.intro_slide1_title),
            welcomeDescription = res.getString(R.string.intro_slide1_desc),
            passwordTitle = res.getString(R.string.intro_password_title),
            passwordDescription = res.getString(R.string.intro_slide2_desc_password),
            passwordLabel = res.getString(R.string.settings_hint_password),
            confirmationLabel = res.getString(R.string.settings_hint_password_confirm),
            createLabel = res.getString(R.string.intro_slide4_create_vault),
            restoreLabel = res.getString(R.string.intro_slide4_restore_backup),
            completionTitle = res.getString(R.string.intro_slide4_title_choose),
            completionMessage = res.getString(R.string.intro_slide4_desc_choose),
            progressTitle = res.getString(R.string.intro_slide4_title_progress),
            progressMessage = res.getString(R.string.intro_slide4_desc_progress),
            failedTitle = res.getString(R.string.intro_slide4_title_failed),
            doneTitle = res.getString(R.string.intro_slide4_title),
            doneMessage = res.getString(R.string.intro_slide4_desc),
            backLabel = res.getString(R.string.button_back),
            nextLabel = res.getString(R.string.button_next)
        )
    }
}
