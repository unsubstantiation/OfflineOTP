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
}
