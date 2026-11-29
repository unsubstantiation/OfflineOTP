package com.fairuniversal.offlineotp.domain

import kotlin.test.*

class BiometricKeyPolicyTest {
    @Test fun keyAndAccountBoundsRejectInvalidStorageAndTransfers() {
        for (size in listOf(0, 1, 15, 17, 31, 33, 1024)) assertFalse(BiometricKeyPolicy.validKey(size))
        for (size in listOf(16, 24, 32)) assertTrue(BiometricKeyPolicy.validKey(size))
        for (account in listOf("", "bad\u0000account", "a".repeat(1025))) assertFalse(BiometricKeyPolicy.validAccount(account))
        assertTrue(BiometricKeyPolicy.validAccount("vault-salt-id"))
    }
    @Test fun ownedDeliveryCopiesBothBoundariesAndDestructionRevokesAccess() {
        val borrowed = ByteArray(32) { 9 }
        val result = BiometricKeyPolicy.delivery(borrowed, null)
        borrowed.fill(1)
        val transferred = result.keyBytes()!!
        assertTrue(transferred.all { it == 9.toByte() })
        transferred.fill(2)
        assertTrue(result.keyBytes()!!.all { it == 9.toByte() })
        assertEquals("BiometricKeyDelivery(redacted)", result.toString())
        result.destroy(); result.destroy(); assertNull(result.keyBytes())
        assertTrue(borrowed.all { it == 1.toByte() })
    }
    @Test fun failureAndMalformedProviderOutputsNeverReleaseBytes() {
        for (failure in BiometricFailure.entries) {
            val result = BiometricKeyPolicy.delivery(ByteArray(32), failure)
            assertEquals(failure, result.failure); assertNull(result.keyBytes())
        }
        for (bytes in listOf(null, byteArrayOf(), ByteArray(33))) {
            val result = BiometricKeyPolicy.delivery(bytes, null)
            assertEquals(BiometricFailure.MISSING, result.failure); assertNull(result.keyBytes())
        }
    }
    @Test fun authenticationAndKeychainStatusNamespacesAreDistinctAndFailClosed() {
        for (code in listOf(-2L, -3L, -4L, -9L)) assertEquals(BiometricFailure.CANCELLED, BiometricKeyPolicy.authenticationError(code))
        assertEquals(BiometricFailure.NOT_ENROLLED, BiometricKeyPolicy.authenticationError(-7))
        assertEquals(BiometricFailure.LOCKED_OUT, BiometricKeyPolicy.authenticationError(-8))
        for (code in listOf(-6L, -5L)) assertEquals(BiometricFailure.UNAVAILABLE, BiometricKeyPolicy.authenticationError(code))
        for (code in listOf(null, 0L, -1L, -25300L)) assertEquals(BiometricFailure.FAILED, BiometricKeyPolicy.authenticationError(code))
        assertNull(BiometricKeyPolicy.readStatus(0))
        for (status in listOf(-25300, -25293, -25308)) assertEquals(BiometricFailure.MISSING, BiometricKeyPolicy.readStatus(status))
        assertEquals(BiometricFailure.FAILED, BiometricKeyPolicy.readStatus(-8))
    }
}
