@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package com.fairuniversal.offlineotp.domain

import platform.Foundation.*
import kotlin.test.*

/** Actual plist/NSNumber/native filesystem gate; the host test codec is not plist evidence. */
class ApplePropertyListSettingsTest {
    @Test fun typedMergePreservesUnknownValuesAndReopensAndDeletes() {
        val root = NSTemporaryDirectory() + "offlineotp-settings-" + NSUUID().UUIDString
        val path = "$root/settings.plist"
        try {
            val store = IosPropertyListSettings(path)
            store.setString("auth_salt", "synthetic")
            store.setInteger("ui_inactivity_lock_seconds", 45)
            store.merge(mapOf("future_list" to listOf("a", "b"), "ui_sort_mode" to "LABEL"))
            val reopened = IosPropertyListSettings(path)
            assertEquals("synthetic", reopened.string("auth_salt"))
            assertEquals(45L, reopened.integer("ui_inactivity_lock_seconds"))
            assertTrue("future_list" in reopened.keys())
            reopened.remove("ui_sort_mode")
            assertNull(IosPropertyListSettings(path).string("ui_sort_mode"))
        } finally { NSFileManager.defaultManager.removeItemAtPath(root, null) }
    }
    @Test fun corruptExistingFileIsPreservedInsteadOfReplacedWithDefaults() {
        val root = NSTemporaryDirectory() + "offlineotp-settings-" + NSUUID().UUIDString
        val path = "$root/settings.plist"
        try {
            val file = IosAtomicFileStore(path); val invalid = byteArrayOf(1, 2, 3)
            file.writeAtomic(invalid)
            val store = IosPropertyListSettings(path)
            assertFails { store.setString("replacement", "no") }
            assertContentEquals(invalid, file.read())
        } finally { NSFileManager.defaultManager.removeItemAtPath(root, null) }
    }
    @Test fun failedCredentialBatchQuarantinesPersistenceAndPreservesCorruptSettings() {
        val root = NSTemporaryDirectory() + "offlineotp-publication-" + NSUUID().UUIDString
        val path = "$root/settings.plist"
        try {
            val file = IosAtomicFileStore(path)
            val original = byteArrayOf(1, 2, 3)
            file.writeAtomic(original)
            val store = IosPropertyListSettings(path)
            val persistence = IosVaultPersistence()
            val key = ByteArray(16) { 1 }
            val candidate = IosVaultCrypto().sealRandom("[]".encodeToByteArray(), key)
            val live = IosAtomicFileStore("$root/vault")
            val backup = IosAtomicFileStore("$root/backup")
            val result = persistence.commit(live, backup, candidate, key, "[]", null, null, false, true,
                object : VaultSettingsPublication {
                override fun publish() { store.merge(mapOf("auth_salt" to "synthetic", "auth_iterations" to 3)) }
            })
            assertEquals(PersistenceExecutionFailure.RECOVERY_REQUIRED, result.failure)
            assertTrue(persistence.recoveryRequired)
            assertContentEquals(original, file.read())
            var retried = false
            assertFalse(persistence.commit(live, backup, candidate, key, "[]", candidate, null, false, false,
                object : VaultSettingsPublication {
                override fun publish() { retried = true }
            }).saved)
            assertFalse(retried)
        } finally { NSFileManager.defaultManager.removeItemAtPath(root, null) }
    }

}
