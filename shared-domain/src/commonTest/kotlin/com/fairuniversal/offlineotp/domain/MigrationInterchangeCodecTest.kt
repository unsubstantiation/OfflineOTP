package com.fairuniversal.offlineotp.domain

import kotlin.test.*

class MigrationInterchangeCodecTest {
    // Independent lennyerik/google-authenticator-export sample, previously tested by Swift (MIT).
    private val sample = "CikKCkhlbGxvId6tvu8SCHRlc3R1c2VyGgtleGFtcGxlLmNvbSABKAEwAgo8" +
        "CgpXb3JsZCEgICAgEhx0ZXN0LWdpdGh1Yi51c2VyQGV4YW1wbGUuY29tGgpnaXRodWIuY29tIAEoATACCjcKCldv" +
        "cmxkISAgICESD2Fub3RoZXJ0ZXN0dXNlchoSc29tZWV4YW1wbGVzZXJ2aWNlIAEoATACCjIKCldvcmxkISAgICIS" +
        "CmZvdXJ0aHVzZXIaEnNvbWVleGFtcGxlc2VydmljZSABKAEwAhACGAEgAA=="
    private fun varint(value: Long): ByteArray {
        var remaining = value
        val out = mutableListOf<Byte>()
        do { var next = (remaining and 127).toInt(); remaining = remaining ushr 7
            if (remaining != 0L) next = next or 128
            out.add(next.toByte())
        } while (remaining != 0L)
        return out.toByteArray()
    }
    private fun number(field: Int, value: Long) = varint((field shl 3).toLong()) + varint(value)
    private fun blob(field: Int, bytes: ByteArray) = varint(((field shl 3) or 2).toLong()) + varint(bytes.size.toLong()) + bytes
    private fun account(algorithm: Long = 1, digits: Long = 1, type: Long = 2, counter: Long = 0,
        name: String = "Example:alice") = blob(1, "12345678901234567890".encodeToByteArray()) + blob(2, name.encodeToByteArray()) +
        number(4, algorithm) + number(5, digits) + number(6, type) + number(7, counter)
    private fun payload(account: ByteArray = account(), version: Long = 1, size: Long = 1, index: Long = 0) =
        blob(1, account) + number(2, version) + number(3, size) + number(4, index)
    private fun uri(bytes: ByteArray) = "otpauth-migration://offline?data=" + kotlin.io.encoding.Base64.Default.encode(bytes)
    private fun error(text: String?, expected: PortableMigrationError) {
        val result = MigrationInterchangeCodec.parse(text)
        assertTrue(result is PortableMigrationResult.Failure)
        assertEquals(expected, result.error)
    }
    @Test fun independentExportHasExactAccountsAndOwnedSeedTransfer() {
        val result = MigrationInterchangeCodec.parse("otpauth-migration://offline?data=$sample")
        assertTrue(result is PortableMigrationResult.Success)
        val value = result.payload
        val accounts = value.takeAccounts()
        value.destroy()
        try {
            assertEquals(2, value.version); assertEquals(1, value.batchSize); assertEquals(0, value.batchIndex)
            assertEquals(listOf("testuser", "test-github.user@example.com", "anothertestuser", "fourthuser"), accounts.map { it.label })
            assertEquals(listOf("example.com", "github.com", "someexampleservice", "someexampleservice"), accounts.map { it.issuer })
            assertTrue(accounts.all { it.kind == EntryRecordKind.TOTP && it.digits == 6 && it.algorithm == EntryRecordAlgorithm.SHA1 })
            val seed = accounts[0].secretBytesSnapshot()
            try { assertContentEquals(byteArrayOf(72, 101, 108, 108, 111, 33, 0xde.toByte(), 0xad.toByte(), 0xbe.toByte(), 0xef.toByte()), seed) }
            finally { seed.fill(0) }
            assertFailsWith<IllegalStateException> { value.takeAccounts() }
        } finally { accounts.forEach { it.destroy() } }
    }
    @Test fun rejectsMalformedUrisAndUnsupportedFieldsWithoutPartialResults() {
        for (text in listOf(null, "", "otpauth-migration://other?data=$sample", "otpauth-migration://offline", "otpauth-migration://offline?data=$sample#fragment")) error(text, PortableMigrationError.INVALID_URI)
        for (text in listOf("", "not*base64!", "AAAA", "AAA=")) error("otpauth-migration://offline?data=$text", PortableMigrationError.INVALID_DATA)
        error("otpauth-migration://offline?data=" + "A".repeat(16384), PortableMigrationError.TOO_LARGE)
        for (bytes in listOf(payload(version = 3), payload(account(algorithm = 4)), payload(account(digits = 4)),
            payload(account(type = 3)), payload() + number(9, 1), payload(account() + number(9, 1)))) error(uri(bytes), PortableMigrationError.UNSUPPORTED)
        for (bytes in listOf(payload() + number(2, 1), number(2, 1), payload(blob(2, "x".encodeToByteArray())),
            payload(size = 2, index = 2), payload(account(type = 1, counter = Long.MAX_VALUE)),
            payload() + byteArrayOf(0x10, 0x80.toByte()), payload() + byteArrayOf(0x0a, 0x7f))) error(uri(bytes), PortableMigrationError.INVALID_DATA)
        error(uri(payload(account(name = "a".repeat(1025)))), PortableMigrationError.TOO_LARGE)
    }
    @Test fun accountEnumsCountersAndIssuerSplitRemainCompatible() {
        val result = MigrationInterchangeCodec.parse(uri(payload(account(algorithm = 2, digits = 2, type = 1, counter = 42))))
        assertTrue(result is PortableMigrationResult.Success)
        val accounts = result.payload.takeAccounts()
        try {
            val account = accounts.single()
            assertEquals("Example", account.issuer); assertEquals("alice", account.label)
            assertEquals(EntryRecordKind.HOTP, account.kind); assertEquals(EntryRecordAlgorithm.SHA256, account.algorithm)
            assertEquals(8, account.digits); assertEquals(42, account.counter)
        } finally { accounts.forEach { it.destroy() }; result.payload.destroy() }
    }
    @Test fun batchAdmissionRejectsDuplicatesForeignExportsAndReplay() {
        val policy = MigrationBatchPolicy(7)
        assertEquals(PortableBatchStatus.ADDED, policy.add(1, 2, 1, -42, 1, 7, true))
        assertEquals(PortableBatchStatus.DUPLICATE, policy.add(1, 2, 1, -42, 1, 7, true))
        assertEquals(PortableBatchStatus.DIFFERENT_EXPORT, policy.add(1, 2, 0, 12, 1, 7, true))
        assertFalse(policy.closed)
        assertEquals(PortableBatchStatus.COMPLETE, policy.add(1, 2, 0, -42, 1, 7, true))
        assertEquals(2, policy.received)
        assertTrue(policy.take(7, true)); assertFalse(policy.take(7, true))
        assertEquals(PortableBatchStatus.STALE, policy.add(1, 2, 0, -42, 1, 7, true))
    }
    @Test fun incompleteLockedOversizedAndChangedGenerationBatchesCannotBeTaken() {
        for ((generation, ready) in listOf(8L to true, 7L to false)) {
            val policy = MigrationBatchPolicy(7)
            assertEquals(PortableBatchStatus.ADDED, policy.add(1, 2, 0, 1, 1, 7, true))
            assertEquals(PortableBatchStatus.STALE, policy.add(1, 2, 1, 1, 1, generation, ready))
            assertFalse(policy.take(7, true))
        }
        val incomplete = MigrationBatchPolicy(7)
        incomplete.add(1, 2, 0, 1, 1, 7, true)
        assertFalse(incomplete.take(7, true))
        val oversized = MigrationBatchPolicy(7)
        oversized.add(1, 2, 0, 1, 2000, 7, true)
        assertEquals(PortableBatchStatus.TOO_MANY, oversized.add(1, 2, 1, 1, 1, 7, true))
        assertTrue(oversized.closed); assertFalse(oversized.take(7, true))
    }
}
