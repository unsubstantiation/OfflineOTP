@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package com.fairuniversal.offlineotp.domain

import platform.Foundation.*
import platform.posix.symlink
import kotlin.test.*

/** Requires the actual Apple backend/filesystem; not exercised by the desktop runner. */
class AppleAutomaticBackupCredentialsTest {
    private val document = """{"version":1,"folder":"/synthetic","password":"secret","minutes":15,"keep":10}"""
    @Test fun nativeServiceRoundTripWrongKeyPreservationAndExplicitForget() {
        val root = NSTemporaryDirectory() + "offlineotp-credentials-" + NSUUID().UUIDString
        try {
            val engine = IosAutomaticBackupCredentials(); val key = ByteArray(32) { 3 }
            assertNull(engine.load(root, key))
            engine.save(root, key, document)
            val raw = IosAtomicFileStore("$root/automatic-backup.credentials").read()
            assertEquals(AutomaticBackupConfigurationCodec().canonical(document), engine.load(root, key))
            assertFails { engine.load(root, ByteArray(32)) }
            assertTrue(engine.exists(root))
            assertContentEquals(raw, IosAtomicFileStore("$root/automatic-backup.credentials").read())
            engine.forget(root); assertFalse(engine.exists(root))
        } finally { NSFileManager.defaultManager.removeItemAtPath(root, null) }
    }
    @Test fun symlinkRecordIsNeverReadReplacedOrDeleted() {
        val root = NSTemporaryDirectory() + "offlineotp-credentials-" + NSUUID().UUIDString
        try {
            val target = "$root/unrelated"
            IosAtomicFileStore(target).writeAtomic(byteArrayOf(7))
            check(symlink(target, "$root/automatic-backup.credentials") == 0)
            val engine = IosAutomaticBackupCredentials(); val key = ByteArray(32)
            assertFails { engine.load(root, key) }
            assertFails { engine.save(root, key, document) }
            assertFails { engine.forget(root) }
            assertTrue(engine.exists(root))
            assertContentEquals(byteArrayOf(7), IosAtomicFileStore(target).read())
        } finally { NSFileManager.defaultManager.removeItemAtPath(root, null) }
    }
}
