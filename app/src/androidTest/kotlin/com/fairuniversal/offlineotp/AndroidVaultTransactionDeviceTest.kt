package com.fairuniversal.offlineotp

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.AtomicFile
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.fairuniversal.offlineotp.Utilities.JvmVaultCryptoPrimitives
import com.fairuniversal.offlineotp.Utilities.JvmVaultKeyEncryption
import com.fairuniversal.offlineotp.domain.*
import java.io.File
import java.io.IOException
import java.security.KeyStore
import java.util.UUID
import javax.crypto.KeyGenerator
import org.junit.Assert.assertNull
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.assertFalse
import org.junit.Assert.assertArrayEquals
import org.junit.Test
import org.junit.runner.RunWith

/** Real Android IO/provider tests for common transaction owners, not process-kill evidence.
 * Unique private files/preferences and a unique Keystore alias; no production vault is touched. */
@RunWith(AndroidJUnit4::class)
class AndroidVaultTransactionDeviceTest {
    private fun isolated(test: (File, android.content.SharedPreferences, JvmVaultKeyEncryption) -> Unit) {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val token = UUID.randomUUID().toString()
        val root = File(context.getCacheDir(), "journal-device-$token")
        check(root.mkdirs())
        val prefs = context.getSharedPreferences("journal-device-$token", Context.MODE_PRIVATE)
        val alias = "offlineotp-journal-test-$token"
        val keys = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        try {
            val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
            generator.init(KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build())
            val key = generator.generateKey()
            assertNull(key.encoded)
            test(root, prefs, JvmVaultKeyEncryption(key))
        } finally {
            try { if (keys.containsAlias(alias)) keys.deleteEntry(alias) }
            finally { prefs.edit().clear().commit(); root.deleteRecursively() }
        }
    }

    private class Store(val file: File) : PersistenceByteStore {
        var afterRead: (() -> Unit)? = null
        override fun exists() = PersistenceFlag(file.exists() || File(file.path + ".bak").exists())
        override fun hasPending() = PersistenceFlag(File(file.path + ".new").exists() || File(file.path + ".bak").exists())
        override fun read() = AtomicFile(file).openRead().use { it.readBytes() }.also { afterRead?.invoke() }
        override fun writeAtomic(bytes: ByteArray) {
            val atomic = AtomicFile(file)
            val output = atomic.startWrite()
            try { output.write(bytes); output.fd.sync(); atomic.finishWrite(output) }
            catch (failure: Exception) { atomic.failWrite(output); throw failure }
        }
    }

    @Test
    fun committedPromotionFailureRecoversWithFreshOwnersAndProviderKey() = isolated { root, prefs, key ->
        val live = Store(File(root, "vault")); val backup = Store(File(root, "backup")); val staged = Store(File(root, "journal"))
        val gate = VaultMutationAdmission()
        val transactions = JournalTransactionExecutor(gate)
        val owner = VaultPersistenceExecutor(VaultCryptoEngine(JvmVaultCryptoPrimitives), gate)
        var failPromotion = true
        var callbacks = 0
        val journal = object : JournalTransactionPort {
            override fun journalHasPendingWrite() = staged.hasPending().value
            override fun journalExists() = staged.exists().value || staged.hasPending().value
            override fun readJournal() = staged.read()
            override fun writeJournal(bytes: ByteArray) = staged.writeAtomic(bytes)
            override fun committedId() = prefs.getString("marker", "") ?: ""
            override fun commitMetadata(transactionId: String): PersistenceCommit {
                callbacks++
                // Preference listeners/callbacks must not treat a live journal as startup work.
                assertFalse(JournalRecoveryExecutor.recover(this, null, transactions.blocked))
                assertEquals(JournalTransactionResult.RECOVERY_UNKNOWN,
                    transactions.publish(this, transactionId, ByteArray(28)))
                check(prefs.edit().putString("marker", transactionId).commit())
                return PersistenceCommit.COMMITTED
            }
            override fun writeVault(ciphertext: ByteArray) {
                if (failPromotion) throw IOException("injected promotion interruption")
                live.writeAtomic(ciphertext)
            }
            override fun readVault() = live.read()
            override fun deleteJournal() = AtomicFile(staged.file).delete()
        }
        val result = owner.changeKeyWithJournal(true, "[ ]", null, key, null, live, backup,
            transactions, journal, UUID.randomUUID().toString())
        assertEquals(PersistenceExecutionFailure.RECOVERY_REQUIRED, result.failure)
        assertTrue(result.metadataCommitted)
        assertTrue(gate.blocked)
        assertTrue(staged.exists().value)
        assertEquals(1, callbacks)
        assertEquals(PersistenceExecutionFailure.RECOVERY_REQUIRED, owner.saveWithKey("[]", key, live, backup).failure)
        failPromotion = false
        // Simulates reconstruction after restart, not a killed process or service restart.
        assertTrue(JournalRecoveryExecutor.recover(journal, null, false))
        assertFalse(staged.exists().value)
        val freshGate = VaultMutationAdmission()
        val fresh = VaultPersistenceExecutor(VaultCryptoEngine(JvmVaultCryptoPrimitives), freshGate)
        assertEquals("[ ]", VaultOpenExecutor().openWithKey(live, key).document)
        assertTrue(fresh.saveWithKey("[]", key, live, backup).saved)
        assertTrue(gate.blocked) // old operations stay revoked
    }

    @Test
    fun rekeyRejectsAtomicStagingDiscoveredAfterBackupBeforeReadingLiveAgain() = isolated { root, _, key ->
        val live = Store(File(root, "vault")); val backup = Store(File(root, "backup"))
        val sealed = key.seal("[]".toByteArray(), byteArrayOf())
        val original = try { sealed.nonceBytes() + sealed.ciphertextBytes() } finally { sealed.destroy() }
        live.writeAtomic(original)
        val sidecar = File(live.file.path + ".new")
        backup.afterRead = { sidecar.writeBytes(byteArrayOf(9)) }
        var journalCalls = 0
        val journal = object : JournalTransactionPort {
            fun unexpected(): Nothing { journalCalls++; error("Pending staging must block publication") }
            override fun journalExists(): Boolean = unexpected()
            override fun readJournal(): ByteArray = unexpected()
            override fun writeJournal(bytes: ByteArray): Unit = unexpected()
            override fun committedId(): String = unexpected()
            override fun commitMetadata(transactionId: String): PersistenceCommit = unexpected()
            override fun writeVault(ciphertext: ByteArray): Unit = unexpected()
            override fun readVault(): ByteArray = unexpected()
            override fun deleteJournal(): Unit = unexpected()
        }
        val gate = VaultMutationAdmission()
        val owner = VaultPersistenceExecutor(VaultCryptoEngine(JvmVaultCryptoPrimitives), gate)
        val result = owner.changeKeyWithJournal(false, null, key, key, null, live, backup,
            JournalTransactionExecutor(gate), journal, UUID.randomUUID().toString())
        assertEquals(PersistenceExecutionFailure.RECOVERY_REQUIRED, result.failure)
        assertTrue(gate.blocked)
        assertEquals(0, journalCalls)
        // Read the live file directly: AtomicFile.openRead could discard the .new evidence.
        assertArrayEquals(original, live.file.readBytes())
        assertTrue(sidecar.exists())
        original.fill(0)
    }

    @Test
    fun uncommittedJournalDiscardsWithoutReplacingLiveVault() = isolated { root, prefs, key ->
        val live = Store(File(root, "vault")); val staged = Store(File(root, "journal"))
        val prior = byteArrayOf(4, 5, 6)
        live.writeAtomic(prior)
        val sealed = key.seal("[]".toByteArray(), byteArrayOf())
        val candidate = try { sealed.nonceBytes() + sealed.ciphertextBytes() } finally { sealed.destroy() }
        staged.writeAtomic(UUID.randomUUID().toString().toByteArray() + candidate)
        val journal = object : JournalRecoveryPort {
            override fun journalHasPendingWrite() = staged.hasPending().value
            override fun journalExists() = staged.exists().value
            override fun readJournal() = staged.read()
            override fun committedId() = prefs.getString("marker", "") ?: ""
            override fun writeVault(ciphertext: ByteArray) = error("Uncommitted journal promoted")
            override fun readVault() = live.read()
            override fun deleteJournal() = AtomicFile(staged.file).delete()
        }
        assertTrue(JournalRecoveryExecutor.recover(journal, null, false))
        assertArrayEquals(prior, live.read())
        assertFalse(staged.exists().value)
        candidate.fill(0)
    }

    @Test
    fun interruptedJournalSidecarsAreRetainedWithoutAtomicReadNormalization() = isolated { root, prefs, _ ->
        val staged = Store(File(root, "journal"))
        val id = UUID.randomUUID().toString()
        val original = id.toByteArray() + ByteArray(28) { 7 }
        staged.writeAtomic(original)
        check(prefs.edit().putString("marker", id).commit())
        val journal = object : JournalRecoveryPort {
            override fun journalHasPendingWrite() = staged.hasPending().value
            override fun journalExists() = staged.exists().value
            override fun readJournal(): ByteArray = error("Atomic read would normalize pending evidence")
            override fun committedId() = prefs.getString("marker", "") ?: ""
            override fun writeVault(ciphertext: ByteArray): Unit = error("Unresolved journal promoted")
            override fun readVault(): ByteArray = error("Unexpected vault read")
            override fun deleteJournal(): Unit = error("Pending journal deleted")
        }
        for (suffix in listOf(".new", ".bak")) {
            val sidecar = File(staged.file.path + suffix)
            val evidence = byteArrayOf(9, 8, 7)
            sidecar.writeBytes(evidence)
            assertFalse(JournalRecoveryExecutor.recover(journal, null, false))
            assertArrayEquals(original, staged.file.readBytes())
            assertArrayEquals(evidence, sidecar.readBytes())
            check(sidecar.delete())
        }
    }

    @Test
    fun resetVerifiesAtomicSidecarsBeforeAllowingFreshOwners() = isolated { root, _, _ ->
        val gate = VaultMutationAdmission()
        val files = VaultResetFile.entries.associateWith { File(root, it.name) }
        files.values.forEach { file ->
            file.writeBytes(byteArrayOf(1))
            File(file.path + ".bak").writeBytes(byteArrayOf(2))
            File(file.path + ".new").writeBytes(byteArrayOf(3))
        }
        var leaveStaging = true
        val port = object : VaultResetPort {
            override fun invalidateHardware() { assertTrue(gate.blocked) }
            override fun invalidateBiometric() { assertTrue(gate.blocked) }
            override fun delete(file: VaultResetFile) {
                val target = files.getValue(file)
                AtomicFile(target).delete()
                if (leaveStaging) File(target.path + ".new").writeBytes(byteArrayOf(9))
                else File(target.path + ".new").delete()
            }
            override fun exists(file: VaultResetFile): Boolean {
                val target = files.getValue(file)
                return target.exists() || File(target.path + ".bak").exists() || File(target.path + ".new").exists()
            }
            override fun clearPendingBackup() = Unit
        }
        val reset = VaultResetExecutor(gate)
        assertFalse(reset.reset(port))
        assertTrue(gate.blocked)
        leaveStaging = false
        assertTrue(reset.reset(port))
        assertTrue(gate.blocked)
        assertTrue(VaultResetFile.entries.none { port.exists(it) })
    }
}
