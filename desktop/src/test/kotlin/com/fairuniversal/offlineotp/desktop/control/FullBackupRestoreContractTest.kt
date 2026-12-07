package com.fairuniversal.offlineotp.desktop.control

import com.fairuniversal.offlineotp.Database.VaultJson
import com.fairuniversal.offlineotp.Utilities.EncryptedBackupCodec
import com.fairuniversal.offlineotp.Utilities.VaultContainer
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FullBackupRestoreContractTest {
    private fun hex(text: String) = text.chunked(2).map { it.toInt(16).toByte() }.toByteArray()
    private fun rejects(action: () -> Unit) {
        var rejected = false
        try { action() } catch (_: Exception) { rejected = true }
        assertTrue(rejected)
    }
    private fun resource(name: String) = javaClass.getResourceAsStream("/golden/$name")!!.readBytes()

    @Test fun andOtpEncryptedBackupMatchesIndependentVectorsAndKeepsCountersAndTags() {
        val corpus = JSONObject(String(resource("full-backup-restore.json")))
        val rows = corpus.getJSONArray("vectors")
        for (i in 0 until rows.length()) {
            val row = rows.getJSONObject(i); val bytes = hex(row.getString("dataHex"))
            val password = row.getString("password")
            val text = EncryptedBackupCodec.openSelected(password, bytes, "andotp")
            assertEquals(row.getString("plaintext"), text)
            val entries = VaultJson.stringToEntries(text)
            try {
                assertEquals(2, entries.size); assertEquals(listOf("work", "test"), entries[0].getTags())
                assertEquals(9L, entries[1].getCounter()); assertEquals(8, entries[1].getDigits())
            } finally { entries.forEach { it.destroy() } }
            assertEquals(text, EncryptedBackupCodec.open(password, bytes))
            rejects { EncryptedBackupCodec.openSelected("wrong", bytes, "andotp") }
            for (offset in listOf(0, bytes.size / 2, bytes.lastIndex)) {
                val changed = bytes.copyOf().apply { this[offset] = (this[offset].toInt() xor 1).toByte() }
                rejects { EncryptedBackupCodec.openSelected(password, changed, "andotp") }
            }
            rejects { EncryptedBackupCodec.openSelected(password, bytes, "vault-copy") }
        }
    }

    @Test fun retiredAndOtpShapesAreRefusedByEveryRoute() {
        val corpus = JSONObject(String(resource("full-backup-restore.json")))
        val retired = corpus.getJSONArray("retired")
        assertTrue(retired.length() >= 2)
        for (i in 0 until retired.length()) {
            val row = retired.getJSONObject(i); val bytes = hex(row.getString("dataHex"))
            val password = row.getString("password")
            rejects { EncryptedBackupCodec.openSelected(password, bytes, "andotp") }
            rejects { EncryptedBackupCodec.open(password, bytes) }
        }
    }

    @Test fun explicitFormatDoesNotFallbackAndTheRetiredOfflineOtpExportIsReadOnlyAsAndOtp() {
        val rows = JSONObject(String(resource("vault-container.json"))).getJSONArray("vectors")
        for (i in 0 until rows.length()) {
            val row = rows.getJSONObject(i); val bytes = hex(row.getString("fileHex")); val password = row.getString("password")
            assertEquals(row.getString("plaintext"), EncryptedBackupCodec.openSelected(password, bytes, "vault-copy"))
            rejects { EncryptedBackupCodec.openSelected(password, bytes, "offlineotp") }
            rejects { EncryptedBackupCodec.openSelected(password, bytes, "andotp") }
        }
        for (name in listOf("otp_accounts.json.aes", "desktop-export.json.aes")) {
            // Both fixtures are the legacy PBKDF2 `OOTP` export — the format the older OfflineOTP backup
            // wrote. That export is retired: choosing OfflineOTP refuses it, and the bytes restore only as
            // the andOTP 0.6.3+ backup they are identical to (or through an unselected auto restore).
            val bytes = resource(name)
            val expected = String(resource("expected-vault.json"))
            rejects { EncryptedBackupCodec.openSelected("golden-interop-password", bytes, "offlineotp") }
            assertEquals(expected, EncryptedBackupCodec.openSelected("golden-interop-password", bytes, "andotp"))
            assertEquals(expected, EncryptedBackupCodec.open("golden-interop-password", bytes))
            rejects { EncryptedBackupCodec.openSelected("golden-interop-password", bytes, "vault-copy") }
        }
        rejects { EncryptedBackupCodec.openSelected("password", byteArrayOf(1), "unknown") }
        for (document in listOf("[{},{}]", "[] trailing", "[]")) {
            rejects { EncryptedBackupCodec.openSelected("", document.toByteArray(), "andotp") }
            rejects { EncryptedBackupCodec.open("", document.toByteArray()) }
        }
        rejects { EncryptedBackupCodec.openSelected("", byteArrayOf(0xc0.toByte(), 0xaf.toByte()), "andotp") }
        rejects { EncryptedBackupCodec.openSelected("", "[]".toByteArray(), "andotp") }
    }
}
