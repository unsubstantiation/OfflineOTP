package com.fairuniversal.offlineotp

import android.content.ContextWrapper
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.fairuniversal.offlineotp.Utilities.Constants
import com.fairuniversal.offlineotp.Utilities.DatabaseHelper
import com.fairuniversal.offlineotp.domain.PersistenceReadFailure
import com.fairuniversal.offlineotp.Utilities.VaultReadResult
import java.io.File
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

/** Real AtomicFile/AndroidKeyStore evidence when executed, never touches the user's vault. */
@RunWith(AndroidJUnit4::class)
class AndroidVaultReadDeviceTest {
    @Test
    fun commonReadUsesNonExportableKeyAndRejectsMalformedAuthenticatedDocuments() {
        synchronized(DatabaseHelper.DatabaseFileLock) {
            val target = InstrumentationRegistry.getInstrumentation().targetContext
            val root = File(target.getCacheDir(), "common-read-${UUID.randomUUID()}")
            check(root.mkdirs())
            val context = object : ContextWrapper(target) {
                override fun getFilesDir(): File = root
            }
            val alias = "offlineotp-read-test-${UUID.randomUUID()}"
            val keys = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
            try {
                val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
                generator.init(KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build())
                val key = generator.generateKey()
                assertNull(key.encoded)
                assertEquals(PersistenceReadFailure.MISSING, (DatabaseHelper.readVault(context, null) as VaultReadResult.Unavailable).error)
                val file = File(root, Constants.FILENAME_DATABASE)
                // The provider chooses the random nonce for encryption with this device key.
                fun write(document: ByteArray) {
                    val cipher = javax.crypto.Cipher.getInstance("AES/GCM/NoPadding")
                    cipher.init(javax.crypto.Cipher.ENCRYPT_MODE, key)
                    file.writeBytes(cipher.iv + cipher.doFinal(document))
                }
                write("[]".toByteArray())
                assertEquals(PersistenceReadFailure.MISSING_KEY, (DatabaseHelper.readVault(context, null) as VaultReadResult.Unavailable).error)
                (DatabaseHelper.readVault(context, key) as VaultReadResult.Loaded).use {
                    assertTrue(it.takeEntries().isEmpty())
                }
                assertEquals(com.fairuniversal.offlineotp.Utilities.VaultWriteResult.Saved,
                    DatabaseHelper.saveVault(context, arrayListOf(), key))
                assertNull(key.encoded)
                (DatabaseHelper.readVault(context, key) as VaultReadResult.Loaded).use {
                    assertTrue(it.takeEntries().isEmpty())
                }
                write(byteArrayOf(0xc3.toByte(), 0x28))
                assertEquals(PersistenceReadFailure.CORRUPT, (DatabaseHelper.readVault(context, key) as VaultReadResult.Unavailable).error)
                write("not JSON".toByteArray())
                assertEquals(PersistenceReadFailure.CORRUPT, (DatabaseHelper.readVault(context, key) as VaultReadResult.Unavailable).error)
                write("[]".toByteArray())
                val tampered = file.readBytes().also { it[it.lastIndex] = (it.last().toInt() xor 1).toByte() }
                file.writeBytes(tampered)
                assertEquals(PersistenceReadFailure.AUTHENTICATION_FAILED,
                    (DatabaseHelper.readVault(context, key) as VaultReadResult.Unavailable).error)
                assertArrayEquals(tampered, file.readBytes())
            } finally {
                if (keys.containsAlias(alias)) keys.deleteEntry(alias)
                root.deleteRecursively()
            }
        }
    }
}
