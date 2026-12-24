package com.fairuniversal.offlineotp.domain

import kotlin.test.*

/** Real native provider/link/Argon2 gate, not substituted by the JCA host tests. */
class AppleSshBossTest {
    @Test fun nativeExportMatchesTheIndependentEnvelope() {
        val document = SshBossInterchangeCodec().importDocument(SshBossVectors.bytes(SshBossVectors.plain).decodeToString())
        val sealed = SshBossExport(AppleSshBossCrypto()).exportFile(document, "export-password",
            ByteArray(16) { it.toByte() }, ByteArray(12) { (it + 16).toByte() })
        try { assertNull(sealed.error); assertContentEquals(SshBossVectors.bytes(SshBossVectors.encrypted), sealed.bytes) }
        finally { sealed.destroy() }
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
            assertEquals("INVALID_FORMAT", engine.importFile(firstBytes, "export-password").error)
        } finally { first.destroy(); second.destroy() }
    }
    @Test fun currentBackupAuthenticatesFullHeaderAndImportsOnlySelectedCategories() {
        val wire = InterchangeEncoding.unbase64(SshBossBackupVectors.encrypted)
        val engine = IosSshBossEngine()
        val result = engine.importFile(wire, SshBossBackupVectors.password)
        assertNull(result.error); assertNotNull(result.json)
        assertEquals(SshBossCategoryDocument().decode(SshBossBackupVectors.document), result.json)
        assertEquals("AUTHENTICATION", engine.importFile(wire, "wrong-password").error)
        for (offset in listOf(8, 19, 35, 47, wire.lastIndex)) {
            val changed = wire.copyOf(); changed[offset] = (changed[offset].toInt() xor 1).toByte()
            assertEquals("AUTHENTICATION", engine.importFile(changed, SshBossBackupVectors.password).error)
        }
    }
}
