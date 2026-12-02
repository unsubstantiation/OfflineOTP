package vault.module.consumer

import com.fairuniversal.offlineotp.Utilities.JvmVaultCryptoPrimitives
import com.fairuniversal.offlineotp.Utilities.JvmVaultKeyDecryption
import com.fairuniversal.offlineotp.Utilities.JvmVaultKeyEncryption
import com.fairuniversal.offlineotp.domain.VaultCryptoEngine
import com.fairuniversal.offlineotp.domain.VaultKeyDecryption
import com.fairuniversal.offlineotp.domain.VaultKeyEncryption
import javax.crypto.SecretKey

/** Compile separately, with no friend paths: same-package/single-module builds hide internal API bugs.
 * This is a visibility check, not Android provider or Gradle variant execution evidence. */
fun readCapability(key: SecretKey): VaultKeyDecryption = JvmVaultKeyDecryption(key)
fun writeCapability(key: SecretKey): VaultKeyEncryption = JvmVaultKeyEncryption(key)
fun engine(): VaultCryptoEngine = VaultCryptoEngine(JvmVaultCryptoPrimitives)

// Android passes an owned descriptor copy to the common journal-key-change operation.
fun descriptor(header: com.fairuniversal.offlineotp.Utilities.VaultContainer.Header): ByteArray = header.bytes
fun passwordProvider(): com.fairuniversal.offlineotp.domain.VaultPasswordDerivation =
    com.fairuniversal.offlineotp.Utilities.JvmVaultPasswordDerivation
