package com.fairuniversal.offlineotp

import android.content.ContextWrapper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.fairuniversal.offlineotp.Utilities.Constants
import com.fairuniversal.offlineotp.Utilities.CryptoPrimitives
import com.fairuniversal.offlineotp.Utilities.DatabaseHelper
import com.fairuniversal.offlineotp.domain.PersistenceReadFailure
import com.fairuniversal.offlineotp.Utilities.VaultReadResult
import java.io.File
import java.util.UUID
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.assertArrayEquals
import org.junit.Test
import org.junit.runner.RunWith

/** Real AtomicFile evidence when executed, never touches the user's vault. */
@RunWith(AndroidJUnit4::class)
class AndroidVaultReadDeviceTest {
    @Test
    fun commonReadRejectsMalformedAuthenticatedDocuments() {
        synchronized(DatabaseHelper.DatabaseFileLock) {
            val target = InstrumentationRegistry.getInstrumentation().targetContext
            val root = File(target.getCacheDir(), "common-read-${UUID.randomUUID()}")
            check(root.mkdirs())
            val context = object : ContextWrapper(target) {
                override fun getFilesDir(): File = root
            }
            try {
                val credentials = DatabaseHelper.provisionPassword("read test passphrase")
                val key = credentials.key
                assertEquals(PersistenceReadFailure.MISSING, (DatabaseHelper.readVault(context, null) as VaultReadResult.Unavailable).error)
                val file = File(root, Constants.FILENAME_DATABASE)
                fun write(document: ByteArray) {
                    val nonce = CryptoPrimitives.generateRandom(Constants.ENCRYPTION_IV_LENGTH)
                    file.writeBytes(credentials.header + nonce +
                        CryptoPrimitives.encryptWithAad(key, nonce, document, credentials.header))
                }
                write("[]".toByteArray())
                assertEquals(PersistenceReadFailure.MISSING_KEY, (DatabaseHelper.readVault(context, null) as VaultReadResult.Unavailable).error)
                (DatabaseHelper.readVault(context, key) as VaultReadResult.Loaded).use {
                    assertTrue(it.takeEntries().isEmpty())
                }
                assertEquals(com.fairuniversal.offlineotp.Utilities.VaultWriteResult.Saved,
                    DatabaseHelper.saveVault(context, arrayListOf(), key))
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
                root.deleteRecursively()
            }
        }
    }
}
