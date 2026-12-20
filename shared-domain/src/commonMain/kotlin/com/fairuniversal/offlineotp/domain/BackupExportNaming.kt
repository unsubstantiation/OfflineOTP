package com.fairuniversal.offlineotp.domain

/** Manual backup naming. Hosts format the date in the user's time zone using ASCII digits. */
object BackupExportNaming {
    const val TIMESTAMP_PATTERN = "yyyy-MM-dd_HH-mm-ss"
    const val ENCRYPTED_FIXED = "otp_accounts.json.aes"
    const val ENCRYPTED_FORMAT = "otp_accounts_%s.json.aes"

    val timestampPattern: String get() = TIMESTAMP_PATTERN

    fun encrypted(timestamp: String?): String =
        if (timestamp == null) ENCRYPTED_FIXED else ENCRYPTED_FORMAT.replace("%s", timestamp)

    fun vaultSnapshot(timestamp: String?): String =
        "OfflineOTP-vault" + (timestamp?.let { "-$it" } ?: "") + ".offlineotp"
}
