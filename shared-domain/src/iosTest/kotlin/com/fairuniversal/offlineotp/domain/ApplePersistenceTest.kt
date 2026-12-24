@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package com.fairuniversal.offlineotp.domain

import platform.Foundation.NSFileManager
import platform.Foundation.NSTemporaryDirectory
import platform.Foundation.NSUUID
import kotlin.test.*

/** Apple runtime gate, not exercised by the desktop test runner. */
class ApplePersistenceTest {
    @Test fun nativeAtomicStoreAndExecutorCreateBackupRekeyRestore() {
        val directory = NSTemporaryDirectory() + "offlineotp-" + NSUUID().UUIDString
        try {
            val live = IosAtomicFileStore("$directory/vault")
            val backup = IosAtomicFileStore("$directory/backup")
            val crypto = VaultCryptoEngine(AppleVaultCryptoPrimitives())
            val executor = VaultPersistenceExecutor(crypto)
            val key = ByteArray(32) { 1 }; val nextKey = ByteArray(32) { 2 }
            val header = assertNotNull(VaultProtocol().makeVaultHeader(ByteArray(16), 32, 1, 1).header).bytes()
            fun sealed(key: ByteArray): ByteArray {
                val result = VaultContainerCrypto(crypto).seal("[]".encodeToByteArray(), key, header)
                return try { assertNotNull(result.bytes()) } finally { result.destroy() }
            }
            val original = sealed(key)
            assertTrue(executor.canInitialize(live, backup))
            assertTrue(executor.commit(live, backup, original, key, "[]", null, null, false, true).saved)
            val next = sealed(nextKey)
            assertTrue(executor.commit(live, backup, next, nextKey, "[]", original, key, true, false).saved)
            assertContentEquals(original, backup.read()); assertContentEquals(next, live.read())
            assertFalse(live.hasPending().value); assertFalse(backup.hasPending().value)
        } finally { NSFileManager.defaultManager.removeItemAtPath(directory, null) }
    }
    @Test fun nativeWriteAllHandlesEmptyBuffersAndReportsInvalidDescriptor() {
        writeAll(-1, byteArrayOf())
        assertFails { writeAll(-1, byteArrayOf(1)) }
        val directory = NSTemporaryDirectory() + "offlineotp-write-" + NSUUID().UUIDString
        try {
            val store = IosAtomicFileStore("$directory/vault")
            val data = ByteArray(131_073) { (it % 251).toByte() }
            store.writeAtomic(data)
            assertContentEquals(data, store.read())
        } finally { NSFileManager.defaultManager.removeItemAtPath(directory, null) }
    }
    @Test fun orphanIsPreservedAndBlocksInitialization() {
        val directory = NSTemporaryDirectory() + "offlineotp-" + NSUUID().UUIDString
        try {
            val orphan = IosAtomicFileStore("$directory/vault.pending.orphan")
            orphan.writeAtomic(byteArrayOf(1))
            val live = IosAtomicFileStore("$directory/vault")
            assertTrue(live.hasPending().value)
            val created = IosVaultPersistence().create("synthetic password", "[]", live, IosAtomicFileStore("$directory/backup"))
            assertTrue(created.failure != null)
            created.destroy()
            assertContentEquals(byteArrayOf(1), orphan.read())
        } finally { NSFileManager.defaultManager.removeItemAtPath(directory, null) }
    }
}
