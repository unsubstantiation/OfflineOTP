package com.fairuniversal.offlineotp.domain

import kotlin.test.*

/** Common projection semantics only; Swift/ObjC importer verification remains a native gate. */
class VersionFailureProjectionTest {
    @Test fun protocolVersionProjectionIsTrueOnlyForVersionRejection() {
        for (failure in ProtocolFailure.entries) {
            val result = ProtocolHeaderResult(null, failure)
            assertEquals(failure == ProtocolFailure.VERSION, result.unsupportedVersion)
            assertEquals(failure, result.failure)
        }
        assertFalse(ProtocolHeaderResult(null, null).unsupportedVersion)
        val policy = VaultProtocol()
        val header = assertNotNull(policy.makeBackupHeader(ByteArray(16), 32, 1, 1).header).bytes()
        assertFalse(policy.backupHeader(header, 58).unsupportedVersion)
        header[4] = 127
        val rejected = policy.backupHeader(header, 58)
        assertTrue(rejected.unsupportedVersion)
        assertNull(rejected.header)
        assertEquals(ProtocolFailure.VERSION, rejected.failure)
    }

    @Test fun backupVersionProjectionDoesNotReclassifyOtherFailuresOrSuccess() {
        for (failure in BackupPasswordOpenFailure.entries) {
            val result = BackupPasswordOpenResult(null, failure)
            assertEquals(failure == BackupPasswordOpenFailure.VERSION, result.unsupportedVersion)
            assertEquals(failure, result.failure)
            assertNull(result.bytes())
        }
        val success = BackupPasswordOpenResult(byteArrayOf(1), null)
        assertFalse(success.unsupportedVersion)
        success.destroy()
    }
}
