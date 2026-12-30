package com.fairuniversal.offlineotp.ui

import android.content.Context
import com.fairuniversal.offlineotp.R
import com.fairuniversal.offlineotp.ui.vault.SharedAddOtpMenuStrings

/**
 * The Android face of the shared add-OTP tool menu.
 *
 * `SharedAddOtpMenu` is opened by the vault's add button for OTP entries, so all six messages are
 * translated: `compose_add_otp_*` in `values/strings_compose.xml`. The menu lists the QR-based
 * import tools; OTPs are added by QR codes only, so there is no type picker to translate.
 */
object AndroidAddOtpMenuStrings {
    fun of(context: Context): SharedAddOtpMenuStrings {
        val res = context.resources
        return SharedAddOtpMenuStrings(
            title = res.getString(R.string.compose_add_otp_title),
            scanQr = res.getString(R.string.compose_add_otp_scan_qr),
            loadQrImage = res.getString(R.string.compose_add_otp_load_qr_image),
            screenshotQr = res.getString(R.string.compose_add_otp_screenshot_qr),
            importLink = res.getString(R.string.compose_add_otp_import_link),
            close = res.getString(R.string.compose_add_otp_close)
        )
    }
}
