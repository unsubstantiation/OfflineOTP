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
            val restored = engine.importFile(firstBytes, "export-password", null)
            assertNull(restored.error); assertEquals(source, restored.json)
            val tampered = firstBytes.copyOf(); tampered[tampered.lastIndex] = (tampered.last().toInt() xor 1).toByte()
            assertEquals("AUTHENTICATION", engine.importFile(tampered, "export-password", null).error)
        } finally { first.destroy(); second.destroy() }
    }
}
