package com.fairuniversal.offlineotp.ui

import android.content.Context
import com.fairuniversal.offlineotp.R
import com.fairuniversal.offlineotp.Utilities.VaultSession
import com.fairuniversal.offlineotp.ui.portable.*

/** Resource/native preference conversion and live page authority only. */
object AndroidHardwareConsent {
    fun flow(context: Context, kind: HardwareConsentKind, revision: () -> Int, isAuthorized: () -> Boolean) = HardwareConsentFlow(kind, object : HardwareConsentPort {
        override fun generation() = VaultSession.generation()
        override fun authorized() = isAuthorized()
        override fun accountRevision() = revision().toLong()
    }) { word -> context.getString(when (word) {
        HardwareConsentText.TITLE -> R.string.hardware_title
        HardwareConsentText.ENROLL_TITLE -> R.string.hardware_enroll
        HardwareConsentText.REMOVE_TITLE -> R.string.hardware_remove
        HardwareConsentText.ADVANCE_WARNING -> R.string.hardware_calculate_hotp
        HardwareConsentText.ENROLL_WARNING -> R.string.hardware_enroll_warning
        HardwareConsentText.REMOVE_WARNING -> R.string.hardware_remove_confirm
        HardwareConsentText.PIN -> R.string.hardware_password_hint
        HardwareConsentText.CONFIRM -> R.string.button_ok
        HardwareConsentText.CANCEL -> R.string.button_cancel
    }) }
}
