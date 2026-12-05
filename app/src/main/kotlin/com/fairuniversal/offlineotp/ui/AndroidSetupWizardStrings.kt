package com.fairuniversal.offlineotp.ui

import android.content.Context
import com.fairuniversal.offlineotp.R
import com.fairuniversal.offlineotp.Utilities.Constants
import com.fairuniversal.offlineotp.ui.host.SetupWizardStrings

/**
 * The Android face of the shared first-run wizard's step content.
 *
 * The three credential-mode labels come from `settings_entries_auth`, whose order matches
 * [Constants.AuthMethod]. Only the password mode is enabled: a new vault always needs portable
 * password recovery, which `FinishIntroTask` enforces again on the storage side.
 */
object AndroidSetupWizardStrings {
    fun of(context: Context): SetupWizardStrings {
        val res = context.resources
        val authChoices = res.getStringArray(R.array.settings_entries_auth).toList()
        val passwordIndex = Constants.AuthMethod.values().indexOf(Constants.AuthMethod.PASSWORD)
        val encryptionChoices = res.getStringArray(R.array.settings_entries_encryption)
        return SetupWizardStrings(
            welcomeTitle = res.getString(R.string.intro_slide1_title),
            welcomeDescription = res.getString(R.string.intro_slide1_desc),
            encryptionTitle = res.getString(R.string.settings_title_encryption),
            encryptionDescription = res.getString(R.string.intro_slide2_desc),
            encryptionChoice = encryptionChoices.getOrNull(1) ?: res.getString(R.string.settings_title_encryption),
            encryptionChoiceDescription = res.getString(R.string.intro_slide2_desc_password),
            authTitle = res.getString(R.string.settings_title_auth),
            authDescription = res.getString(R.string.intro_slide3_desc_password),
            authChoices = authChoices,
            authEnabledChoices = setOf(passwordIndex).filter { it in authChoices.indices }.toSet(),
            passwordRequired = true,
            passwordLabel = res.getString(R.string.settings_hint_password),
            confirmationLabel = res.getString(R.string.settings_hint_password_confirm),
            syncTitle = res.getString(R.string.settings_title_enable_android_backup_service),
            syncDescription = res.getString(R.string.intro_slide_android_backup_desc),
            syncStatus = res.getString(R.string.security_platform_backup_disabled),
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
