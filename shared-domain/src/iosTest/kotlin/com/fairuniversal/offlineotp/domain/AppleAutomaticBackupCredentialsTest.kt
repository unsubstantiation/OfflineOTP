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

/** Typed native service replaces the deleted Swift configuration/store wrapper tests. */
class AppleRememberedAutomaticBackupTest {
    @Test fun typedConfigurationRoundTripWrongKeyAndExplicitForget() {
        val root = NSTemporaryDirectory() + "offlineotp-typed-credentials-" + NSUUID().UUIDString
        check(NSFileManager.defaultManager.createDirectoryAtPath(root, true, null, null))
        val key = ByteArray(32) { 7 }
        try {
            val engine = IosAutomaticBackupCredentials()
            val config = engine.createConfiguration(NSURL.fileURLWithPath(root, isDirectory = true), "synthetic-secret", 15, 10, false)
            engine.saveConfiguration(root, key, config) { true }
            val raw = IosAtomicFileStore("$root/automatic-backup.credentials").read()
            assertFalse(raw.decodeToString().contains("synthetic-secret"))
            val loaded = assertNotNull(engine.loadConfiguration(root, key))
            assertEquals(config.document(), loaded.document())
            assertEquals("synthetic-secret", loaded.password); assertEquals(15, loaded.minutes)
            assertEquals("file", engine.destination(loaded).scheme)
            assertFails { engine.loadConfiguration(root, ByteArray(32)) }
            assertContentEquals(raw, IosAtomicFileStore("$root/automatic-backup.credentials").read())
            assertTrue(engine.exists(root)); engine.forget(root); assertFalse(engine.exists(root))
            assertNull(engine.loadConfiguration(root, key))
        } finally { key.fill(0); NSFileManager.defaultManager.removeItemAtPath(root, null) }
    }
    @Test fun authenticatedMalformedSchemaAndUnresolvableBookmarkNeverFallbackOrDelete() {
        val root = NSTemporaryDirectory() + "offlineotp-typed-invalid-" + NSUUID().UUIDString
        val key = ByteArray(32) { 3 }
        val engine = IosAutomaticBackupCredentials()
        val good = """{"version":1,"folder":"/synthetic","password":"secret","minutes":15,"keep":10}"""
        try {
            for (text in listOf(good.dropLast(1) + ",\"requiresSigning\":true}",
                good.dropLast(1) + ",\"bookmark\":\"AQID\"}",
                good.replace("\"version\":1", "\"version\":1,\"version\":1"),
                good.replace("\"version\":1", "\"version\":2"))) {
                val encrypted = engine.sealRandom(key, text.encodeToByteArray())
                val record = IosAtomicFileStore("$root/automatic-backup.credentials")
                record.writeAtomic(encrypted)
                assertFails { engine.loadConfiguration(root, key) }
                assertTrue(engine.exists(root)); assertContentEquals(encrypted, record.read())
            }
        } finally { key.fill(0); NSFileManager.defaultManager.removeItemAtPath(root, null) }
    }
    @Test fun modesBoundsAndMutationTimeRevocationUseTypedProductionService() {
        val root = NSTemporaryDirectory() + "offlineotp-typed-admission-" + NSUUID().UUIDString
        check(NSFileManager.defaultManager.createDirectoryAtPath(root, true, null, null))
        val key = ByteArray(32) { 3 }; val engine = IosAutomaticBackupCredentials()
        val url = NSURL.fileURLWithPath(root, isDirectory = true)
        try {
            assertFails { engine.createConfiguration(url, "", 15, 10, false) }
            assertFails { engine.createConfiguration(url, "secret", 15, 10, true) }
            assertFails { engine.createConfiguration(url, "secret", 0, 10, false) }
            val config = engine.createConfiguration(url, "", 15, 10, true)
            assertTrue(config.vaultCopy)
            var checks = 0
            assertFails { engine.saveConfiguration(root, key, config) { ++checks < 3 } }
            assertEquals(3, checks); assertFalse(engine.exists(root))
            engine.saveConfiguration(root, key, config) { true }
            assertTrue(assertNotNull(engine.loadConfiguration(root, key)).vaultCopy)
        } finally { key.fill(0); NSFileManager.defaultManager.removeItemAtPath(root, null) }
    }
}
