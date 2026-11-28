package com.fairuniversal.offlineotp.desktop.control

import com.fairuniversal.offlineotp.Utilities.AutomaticBackupCredentialCodec
import org.junit.Assert.assertTrue
import org.junit.Test

/** Retired configurations must fail closed, never resume as password or unsigned exports. */
class AutomaticOpenPgpConfigurationContractTest {
    @Test fun retiredOpenPgpConfigurationsAreRejected() {
        val base = """{"version":2,"mode":"openpgp","folder":"/synthetic","password":"","minutes":15,"keep":3,"recipientKeys":["AQ=="]}"""
        for (document in listOf(base, base.dropLast(1) + ",\"requiresSigning\":true}",
            base.replace("\"password\":\"\"", "\"password\":\"secret\""))) {
            var rejected = false
            try { AutomaticBackupCredentialCodec.parseConfiguration(document.toByteArray()).close() }
            catch (_: IllegalArgumentException) { rejected = true }
            assertTrue("retired OpenPGP backup configuration accepted", rejected)
        }
    }
}
