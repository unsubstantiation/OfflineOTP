package com.fairuniversal.offlineotp.domain

import kotlin.test.*

class AutomaticBackupConfigurationRecordTest {
    private val codec = AutomaticBackupConfigurationCodec()
    @Test fun encryptedExportConfigurationRoundTripsEscapesAndBookmark() {
        val original = assertNotNull(codec.create("/folder/\"日本語", "secret\n\\value", 15, 10, false, "AQID"))
        val loaded = assertNotNull(codec.decode(original.document()))
        assertEquals("/folder/\"日本語", loaded.folder)
        assertEquals("secret\n\\value", loaded.password)
        assertEquals(15, loaded.minutes)
        assertEquals(10, loaded.keep)
        assertFalse(loaded.vaultCopy)
        assertEquals("AQID", loaded.bookmarkBase64)
        val bytes = assertNotNull(loaded.bookmarkBytes())
        assertContentEquals(byteArrayOf(1, 2, 3), bytes)
        bytes.fill(0)
        assertContentEquals(byteArrayOf(1, 2, 3), loaded.bookmarkBytes())
        assertEquals(original.document(), loaded.document())
        assertEquals("AutomaticBackupConfigurationRecord(redacted)", loaded.toString())
    }
    @Test fun borrowedBookmarkBytesAreBoundedAndEncodedWithoutChangingCallerOwnership() {
        val bookmark = byteArrayOf(1, 2, 3)
        val config = assertNotNull(codec.createWithBookmark("/folder", "secret", 15, 10, false, bookmark))
        assertEquals("AQID", config.bookmarkBase64)
        assertContentEquals(byteArrayOf(1, 2, 3), bookmark)
        bookmark.fill(0)
        assertContentEquals(byteArrayOf(1, 2, 3), config.bookmarkBytes())
        assertNull(codec.createWithBookmark("/folder", "secret", 15, 10, false, byteArrayOf()))
        assertNull(codec.createWithBookmark("/folder", "secret", 15, 10, false, ByteArray(32769)))
        assertNull(assertNotNull(codec.createWithBookmark("/folder", "secret", 15, 10, false, null)).bookmarkBytes())
    }
    @Test fun vaultCopyHasNoPasswordAndBookmarkIsOptional() {
        val record = assertNotNull(codec.create("/folder", "", 1, 1, true, null))
        assertTrue(record.vaultCopy)
        assertNull(record.bookmarkBase64)
        assertNull(record.bookmarkBytes())
        assertEquals("", record.password)
        assertTrue(assertNotNull(codec.decode(record.document())).vaultCopy)
        assertNull(codec.create("/folder", "secret", 1, 1, true, null))
        assertNull(codec.create("/folder", "", 1, 1, false, null))
    }
    @Test fun invalidTimingAndBoundsNeverProjectPartialRecords() {
        for ((minutes, keep) in listOf(0 to 1, Int.MAX_VALUE to 1, 15 to 0, 15 to Int.MAX_VALUE)) {
            assertNull(codec.create("/folder", "secret", minutes, keep, false, null))
        }
        assertNull(codec.create("", "secret", 15, 10, false, null))
        assertNull(codec.create("/".repeat(4097), "secret", 15, 10, false, null))
        assertNull(codec.create("/folder", "s".repeat(1025), 15, 10, false, null))
    }
    @Test fun invalidAndOversizeBookmarksAreRejectedWithoutProjection() {
        for (bookmark in listOf("?", "A".repeat(43693), "A".repeat(43692))) {
            assertNull(codec.create("/folder", "secret", 15, 10, false, bookmark))
        }
        val maximum = "A".repeat(43691) + "="
        assertEquals(maximum, assertNotNull(codec.create("/folder", "secret", 15, 10, false, maximum)).bookmarkBase64)
    }
    @Test fun malformedDuplicateAndUnsupportedSchemasAreRejected() {
        val good = assertNotNull(codec.encode("/folder", "secret", 15, 10, false))
        for (invalid in listOf("{", good.replace("\"version\":1", "\"version\":2"),
            good.replace("\"version\":1", "\"version\":1,\"version\":1"),
            good.dropLast(1) + ",\"signingKey\":\"private\"}",
            good.dropLast(1) + ",\"requiresSigning\":true}",
            good.replace("\"minutes\":15", "\"minutes\":2147483648"))) {
            assertNull(codec.decode(invalid))
        }
    }
}
