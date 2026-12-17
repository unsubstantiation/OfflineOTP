package com.fairuniversal.offlineotp.domain

import kotlin.test.*

class VerifiedSettingsStoreTest {
    /** Test codec only; actual plist encoding must run on Apple. */
    private class Codec : SettingsSnapshotCodec {
        override fun encode(values: Map<String, Any>) = values.entries.joinToString("\n") { "${it.key}=${it.value}" }.encodeToByteArray()
        override fun decode(bytes: ByteArray): Map<String, Any> {
            val text = bytes.decodeToString(throwOnInvalidSequence = true)
            check(text.contains('='))
            return text.lines().associate { it.substringBefore('=') to it.substringAfter('=') }
        }
    }
    private class File : PersistenceByteStore {
        var bytes: ByteArray? = null; var pending = false
        var before = false; var after = false; var corrupt = false
        var writes = 0
        override fun exists() = PersistenceFlag(bytes != null)
        override fun hasPending() = PersistenceFlag(pending)
        override fun read() = checkNotNull(bytes).copyOf()
        override fun writeAtomic(bytes: ByteArray) {
            writes++; check(!before)
            this.bytes = bytes.copyOf().also { if (corrupt) it[0]++ }
            check(!after)
        }
    }
    @Test fun mergePreservesUnmentionedFieldsAndReopensAndRemovePersists() {
        val file = File(); val store = VerifiedSettingsStore(file, Codec())
        store.merge(mapOf("auth_salt" to "synthetic", "future_key" to "keep"))
        store.merge(mapOf("ui_card_layout" to "full"))
        assertEquals("synthetic", store.snapshot()["auth_salt"])
        assertEquals(store.snapshot(), VerifiedSettingsStore(file, Codec()).snapshot())
        store.remove("ui_card_layout")
        assertFalse("ui_card_layout" in VerifiedSettingsStore(file, Codec()).snapshot())
        assertEquals("keep", store.snapshot()["future_key"])
    }
    @Test fun failuresNeverPublishAndUncertainWritesQuarantineWithoutRollback() {
        for (mode in 0..2) {
            val file = File(); val store = VerifiedSettingsStore(file, Codec())
            store.merge(mapOf("prior" to "retained"))
            file.before = mode == 0; file.after = mode == 1; file.corrupt = mode == 2
            assertFails { store.merge(mapOf("next" to "unpublished")) }
            assertTrue(store.blocked); assertEquals(mapOf("prior" to "retained"), store.snapshot())
            assertFails { store.merge(mapOf("next" to "again")) }; assertEquals(2, file.writes)
            if (mode == 1) assertTrue(file.bytes!!.decodeToString().contains("unpublished"))
        }
    }
    @Test fun unreadableAndPendingFilesCannotBeSilentlyOverwritten() {
        for (pending in listOf(false, true)) {
            val file = File().also { it.bytes = if (pending) "prior=keep".encodeToByteArray() else byteArrayOf(0xff.toByte()); it.pending = pending }
            val prior = file.bytes!!.copyOf(); val store = VerifiedSettingsStore(file, Codec())
            assertTrue(store.blocked)
            assertFails { store.merge(mapOf("replacement" to "no")) }
            assertContentEquals(prior, file.bytes); assertEquals(0, file.writes)
        }
    }
    @Test fun encodingFailureDoesNotPoisonPriorSnapshotOrReachStorage() {
        val file = File()
        val broken = object : SettingsSnapshotCodec {
            override fun encode(values: Map<String, Any>): ByteArray = error("unsupported")
            override fun decode(bytes: ByteArray) = emptyMap<String, Any>()
        }
        val store = VerifiedSettingsStore(file, broken)
        assertFails { store.merge(mapOf("key" to "value")) }
        assertFalse(store.blocked); assertTrue(store.snapshot().isEmpty()); assertEquals(0, file.writes)
    }
}
