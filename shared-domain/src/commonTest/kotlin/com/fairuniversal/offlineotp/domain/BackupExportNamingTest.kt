package com.fairuniversal.offlineotp.domain

import kotlin.test.Test
import kotlin.test.assertEquals

class BackupExportNamingTest {
    @Test fun datedAndUndatedNamesKeepTheirExistingFormats() {
        val stamp = "1970-01-01_00-00-00"
        assertEquals("otp_accounts_$stamp.json.aes", BackupExportNaming.encrypted(stamp))
        assertEquals("otp_accounts.json.aes", BackupExportNaming.encrypted(null))
        assertEquals("OfflineOTP-vault-$stamp.offlineotp", BackupExportNaming.vaultSnapshot(stamp))
        assertEquals("OfflineOTP-vault.offlineotp", BackupExportNaming.vaultSnapshot(null))
    }
}
