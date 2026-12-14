package com.fairuniversal.offlineotp.domain

import kotlin.test.*

/** Real native provider/link/Argon2/HMAC gate, not substituted by the JCA host tests. */
class AppleSshBossTest {
    @Test fun rustTokenVectorAndNativeEncryptedVaultInteroperate() {
        val transport = SshBossTransport(AppleSshBossCrypto())
        val master = ByteArray(32) { it.toByte() }
        try { assertEquals("S3cr3t!Pass#2026", transport.decryptToken(SshBossVectors.token, master)) }
        finally { master.fill(0) }
        val wire = SshBossVectors.bytes(SshBossVectors.encrypted)
        val result = transport.importFile(wire, "export-password", null)
        assertNull(result.error); assertNotNull(result.json); assertTrue(result.json.contains("9007199254740993"))
        val sealed = transport.exportFile(result.json, "export-password", ByteArray(16) { it.toByte() }, ByteArray(12) { (it + 16).toByte() })
        try { assertNull(sealed.error); assertContentEquals(wire, sealed.bytes) } finally { sealed.destroy() }
    }
    @Test fun nativeFreshRandomExportsDifferAndRoundTripWithoutDroppingMaterial() {
        val engine = IosSshBossEngine()
        val source = SshBossVectors.bytes(SshBossVectors.plain).decodeToString()
        val first = engine.exportFile(source, "export-password")
        val second = engine.exportFile(source, "export-password")
        try {
            assertNull(first.error); assertNull(second.error)
            val firstBytes = checkNotNull(first.bytes)
            assertFalse(firstBytes.contentEquals(checkNotNull(second.bytes)))
            // Export is the separate credential interchange, not a current portable backup.
            assertEquals("INVALID_FORMAT", engine.importFile(firstBytes, "export-password", null).error)
        } finally { first.destroy(); second.destroy() }
    }
    @Test fun currentBackupAuthenticatesFullHeaderAndImportsOnlySelectedCategories() {
        val wire = InterchangeEncoding.unbase64(SshBossBackupVectors.encrypted)
        val engine = IosSshBossEngine()
        val result = engine.importFile(wire, SshBossBackupVectors.password, null)
        assertNull(result.error); assertNotNull(result.json)
        assertEquals(SshBossCategoryDocument().decode(SshBossBackupVectors.document), result.json)
        assertEquals("AUTHENTICATION", engine.importFile(wire, "wrong-password", null).error)
        for (offset in listOf(8, 19, 35, 47, wire.lastIndex)) {
            val changed = wire.copyOf(); changed[offset] = (changed[offset].toInt() xor 1).toByte()
            assertEquals("AUTHENTICATION", engine.importFile(changed, SshBossBackupVectors.password, null).error)
        }
    }

}
