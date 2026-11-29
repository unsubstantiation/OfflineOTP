package com.fairuniversal.offlineotp.domain

import kotlin.test.*

class MigrationAccountCollectorTest {
    private fun account(label: String) = PortableOtp(EntryRecordKind.HOTP, byteArrayOf(1, 2, 3), 30, 8, 42,
        "Example", label, EntryRecordAlgorithm.SHA256, emptyList())
    private fun payload(index: Int, account: PortableOtp, id: Int = 42, size: Int = 2) = PortableMigrationPayload(1, size, index, id, listOf(account))
    private fun destroyed(account: PortableOtp) { assertFailsWith<IllegalStateException> { account.secretBytesSnapshot() } }
    @Test fun ownsOrdersTransfersExactlyOnceAndDestroysRetainedSeeds() {
        val collector = MigrationAccountCollector(7)
        val second = account("second"); val first = account("first")
        assertEquals(PortableBatchStatus.ADDED, collector.accept(payload(1, second), 7, true).status)
        assertEquals(PortableBatchStatus.COMPLETE, collector.accept(payload(0, first), 7, true).status)
        assertEquals(2, collector.received)
        val result = collector.takeDocument(7, true, 9007199254740993)
        assertNull(result.error)
        val document = EntryDocumentCodec().decode(result.json!!).document!!
        try {
            assertEquals(listOf("first", "second"), document.entries.map { it.metadata.label })
            assertTrue(document.entries.all { it.metadata.lastUsed == 9007199254740993 && it.parameters.counter == 42L && it.parameters.digits == 8 })
        } finally { document.destroy() }
        destroyed(first); destroyed(second)
        assertFalse(collector.isOpen)
        assertNull(collector.takeDocument(7, true, 0).json)
    }
    @Test fun duplicatesAndForeignPayloadsAreDestroyedWithoutLosingOriginalBatch() {
        val collector = MigrationAccountCollector(7)
        val original = account("original"); val duplicate = account("duplicate"); val foreign = account("foreign")
        collector.accept(payload(0, original), 7, true)
        assertEquals(PortableBatchStatus.DUPLICATE, collector.accept(payload(0, duplicate), 7, true).status)
        assertEquals(PortableBatchStatus.DIFFERENT_EXPORT, collector.accept(payload(1, foreign, id = 99), 7, true).status)
        destroyed(duplicate); destroyed(foreign)
        val snapshot = original.secretBytesSnapshot(); snapshot.fill(0)
        assertTrue(collector.isOpen); assertEquals(1, collector.received)
        collector.cancel(); collector.cancel(); destroyed(original)
    }
    @Test fun lockedStaleIncompleteAndOverflowedCollectionsReleaseEverything() {
        for ((generation, ready) in listOf(8L to true, 7L to false)) {
            val collector = MigrationAccountCollector(7); val kept = account("kept"); val late = account("late")
            collector.accept(payload(0, kept), 7, true)
            assertEquals(PortableBatchStatus.STALE, collector.accept(payload(1, late), generation, ready).status)
            destroyed(kept); destroyed(late); assertFalse(collector.isOpen)
        }
        val incomplete = MigrationAccountCollector(7); val kept = account("incomplete")
        incomplete.accept(payload(0, kept), 7, true)
        assertNull(incomplete.takeDocument(7, true, 0).json); destroyed(kept)
        val collector = MigrationAccountCollector(7)
        val accounts = List(2000) { account("$it") }
        collector.accept(PortableMigrationPayload(1, 2, 0, 42, accounts), 7, true)
        val extra = account("extra")
        assertEquals(PortableBatchStatus.TOO_MANY, collector.accept(payload(1, extra), 7, true).status)
        accounts.forEach { destroyed(it) }; destroyed(extra)
    }
    @Test fun deniedTransferWipesEvenACompleteExport() {
        for ((generation, ready) in listOf(8L to true, 7L to false)) {
            val collector = MigrationAccountCollector(7)
            val seedOwner = account("complete")
            assertEquals(PortableBatchStatus.COMPLETE, collector.accept(payload(0, seedOwner, size = 1), 7, true).status)
            assertNull(collector.takeDocument(generation, ready, 42).json)
            destroyed(seedOwner)
            assertFalse(collector.isOpen)
            assertNull(collector.takeDocument(7, true, 42).json)
        }
    }
    @Test fun parseFailurePreservesPendingExportButClosedOrLockedAddDoesNotParse() {
        val collector = MigrationAccountCollector(7); val kept = account("kept")
        collector.accept(payload(0, kept), 7, true)
        val invalid = collector.add("invalid", 7, true)
        assertNull(invalid.status); assertEquals(PortableMigrationError.INVALID_URI, invalid.error)
        assertEquals(1, collector.received); assertTrue(collector.isOpen)
        assertEquals(PortableBatchStatus.STALE, collector.add("invalid", 7, false).status)
        destroyed(kept)
        assertEquals(PortableBatchStatus.STALE, collector.add("invalid", 7, true).status)
        assertEquals("MigrationAccountCollector(redacted)", collector.toString())
    }
    @Test fun rawQrIsParsedAndTransferredWithoutNativeAccountCopies() {
        // Proto: one account, seed [1,2,3], name 'x', SHA1/six digits/TOTP, version 1.
        val bytes = byteArrayOf(10, 14, 10, 3, 1, 2, 3, 18, 1, 120, 32, 1, 40, 1, 48, 2, 16, 1)
        val collector = MigrationAccountCollector(7)
        val reply = collector.add("otpauth-migration://offline?data=" + kotlin.io.encoding.Base64.Default.encode(bytes), 7, true)
        assertNull(reply.error); assertEquals(PortableBatchStatus.COMPLETE, reply.status)
        assertNull(collector.takeDocument(7, true, 42).error)
    }
    @Test fun presentationIsBoundedAndNeverUsesSecrets() {
        val preview = MigrationPresentation.preview(listOf("a\u202eb", "\u0000", "😀".repeat(100)), listOf("alice\n", "", "label"))
        assertTrue(preview.contains("ab — alice")); assertTrue(preview.contains(MigrationPresentation.unnamed))
        assertFalse(preview.contains('\u202e')); assertFalse(preview.contains('\u0000'))
        assertTrue(preview.endsWith(MigrationPresentation.duplicateNotice))
        val many = MigrationPresentation.preview(List(13) { "issuer" }, List(13) { "label" })
        assertTrue(many.contains("and 1 more"))
        assertEquals("Scanned 1 of 2 QR codes. Scan or choose the next code from the same export.", MigrationPresentation.progress(1, 2))
        assertEquals(MigrationPresentation.unsupported, MigrationPresentation.error(PortableMigrationError.UNSUPPORTED))
        assertEquals(MigrationPresentation.invalid, MigrationPresentation.error(PortableMigrationError.INVALID_DATA))
        assertEquals("", MigrationPresentation.message(PortableBatchStatus.STALE))
        assertEquals(MigrationPresentation.alreadyScanned, MigrationPresentation.message(PortableBatchStatus.DUPLICATE))
    }
}
