package com.fairuniversal.offlineotp.ui

import android.content.Context
import com.fairuniversal.offlineotp.R
import com.fairuniversal.offlineotp.ui.host.SetupWizardStrings

/**
 * The Android face of the shared first-run wizard's step content.
 *
 * The wizard has three steps and one credential: a password. There is no encryption-type choice to
 * resolve — a new vault is always password-encrypted — and no Android-cloud-backup wording, because
 * the app does not support it. The step that used to explain the encryption method and the step that
 * offered it are folded into the password step described here.
 */
object AndroidSetupWizardStrings {
    fun of(context: Context): SetupWizardStrings {
        val res = context.resources
        return SetupWizardStrings(
            welcomeTitle = res.getString(R.string.intro_slide1_title),
            welcomeDescription = res.getString(R.string.intro_slide1_desc),
            authTitle = res.getString(R.string.intro_password_title),
            authDescription = res.getString(R.string.intro_slide2_desc_password),
            passwordRequired = true,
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
            doneMessage = res.getString(R.string.intro_slide4_desc)
        )
    }
}
