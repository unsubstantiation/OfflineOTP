package com.fairuniversal.offlineotp.Utilities

import com.fairuniversal.offlineotp.Database.Entry
import com.fairuniversal.offlineotp.Database.VaultJson
import com.fairuniversal.offlineotp.domain.VaultOpenException
import com.fairuniversal.offlineotp.domain.VaultOpenExecutor
import com.fairuniversal.offlineotp.domain.VaultOpenPort
import com.fairuniversal.offlineotp.domain.PersistenceFlag

import java.io.IOException
import java.nio.charset.StandardCharsets
import java.security.GeneralSecurityException
import java.util.ArrayList
import java.util.Arrays
import java.util.Base64
import javax.crypto.BadPaddingException
import javax.crypto.SecretKey
import javax.crypto.spec.SecretKeySpec

/**
 * Password-encrypted vault engine, shared by the Android file store's password mode and the
 * desktop client. It owns only portable work — Argon2id (and legacy PBKDF2) credentials, AES-GCM
 * vault framing and the [VaultJson] document — and reaches the platform through [AtomicByteStore]
 * and [KeyValueSettings] ports, so the on-disk formats are identical everywhere.
 *
 * On-disk layout:
 *  - `secrets.dat`: nonce-prefixed AES-256-GCM over the compact `VaultJson` document, keyed by the
 *    lower 256 bits (32 bytes) of the 512-bit Argon2id output (legacy PBKDF2 vaults use the lower
 *    128 bits of the 256-bit PBKDF2 output);
 *  - settings: `auth_kdf = "argon2id"` (absent or `"pbkdf2"` on legacy vaults), a 16-byte salt,
 *    the Argon2id memory/iteration/parallelism parameters (or legacy PBKDF2 iteration count), and
 *    the Base64 URL-safe verifier (the upper 256 bits for Argon2id, upper 128 bits for legacy
 *    PBKDF2), compared in constant time.
 *
 * Android KeyStore vaults have no portable equivalent and are intentionally out of scope here.
 */
class PasswordVault(
    private val vaultFile: AtomicByteStore,
    private val backupFile: AtomicByteStore,
    private val settings: KeyValueSettings
) {
    /** Outcome of [open]: unlocked entries plus the session key, or a typed failure. */
    sealed class Open {
        class Unlocked(val entries: ArrayList<Entry>, val key: SecretKey) : Open()
        data class Failed(val error: VaultReadError) : Open()
    }

    /** Outcome of [changePassword]: the preserved entries re-keyed under [key], or a failure. */
    sealed class ReKey {
        class Changed(val entries: ArrayList<Entry>, val key: SecretKey) : ReKey()
        data class Failed(val error: VaultWriteError) : ReKey()
    }

    fun isInitialized(): Boolean = vaultFile.exists()

    /**
     * The client's key/value settings beside the vault (the same file that holds the salt and
     * verifier). Only client preferences such as the list sort order belong there; this class
     * keeps ownership of the vault's own keys.
     */
    val preferences: KeyValueSettings get() = settings

    /**
     * Provisions fresh credentials and writes an encrypted vault (empty unless restore entries are
     * supplied). Fails with [VaultWriteError.ALREADY_EXISTS] if a vault or backup is already present.
     */
    fun create(password: String): VaultWriteResult = create(password, ArrayList())

    /** Provisions a new vault directly from a fully decoded restore; never creates a partial empty vault. */
    @Synchronized
    fun create(password: String, initialEntries: ArrayList<Entry>): VaultWriteResult {
        if (!com.fairuniversal.offlineotp.domain.PersistenceRecoveryPolicy.canInitialize(vaultFile.exists(), backupFile.exists(), false))
            return VaultWriteResult.Rejected(VaultWriteError.ALREADY_EXISTS)
        return try {
            require(password.isNotEmpty() && password.length <= InputPolicy.MAX_TEXT_CHARS && StandardCharsets.UTF_8.newEncoder().canEncode(password)) {
                "Invalid vault password"
            }
            val candidateSettings = CredentialSettings()
            val key = provisionCredentials(password, candidateSettings)
            writeEncrypted(key, initialEntries, VaultContainer.fromSettings(candidateSettings))
            candidateSettings.publish(settings)
            VaultWriteResult.Saved
        } catch (error: IllegalArgumentException) {
            VaultWriteResult.Rejected(VaultWriteError.INVALID_INPUT)
        } catch (error: Exception) {
            VaultWriteResult.Rejected(VaultWriteError.IO_FAILURE)
        }
    }

    /**
     * Verifies [password] against the stored verifier and decrypts the vault. A wrong password
     * maps to [VaultReadError.AUTHENTICATION_FAILED]; missing/malformed settings or documents to
     * the same error categories [com.fairuniversal.offlineotp.Utilities.DatabaseHelper] uses.
     */
    @Synchronized
    fun open(password: String): Open {
        return openDocument { bytes ->
            if (password.isEmpty() || password.length > InputPolicy.MAX_TEXT_CHARS)
                throw VaultOpenException(VaultReadError.AUTHENTICATION_FAILED)
            try {
                if (VaultContainer.isContainer(bytes)) VaultContainer.deriveKey(password, VaultContainer.header(bytes))
                else deriveSessionKey(password)
            } catch (error: BadPaddingException) {
                throw VaultOpenException(VaultReadError.AUTHENTICATION_FAILED)
            } catch (error: GeneralSecurityException) {
                throw VaultOpenException(VaultReadError.IO_FAILURE)
            }
        }
    }

    /** Hardware unlock uses the same common read/authenticate/validate transaction as password
     * unlock. This operation never publishes a session key; its caller must admit the result. */
    @Synchronized
    fun openWithKey(key: SecretKey): Open = openDocument { key }

    private fun openDocument(derive: (ByteArray) -> SecretKey): Open {
        var key: SecretKey? = null
        val result = VaultOpenExecutor().open(
            object : VaultOpenPort {
                override fun exists(): PersistenceFlag = storage {
                    PersistenceFlag(vaultFile.exists())
                }
                override fun read(): ByteArray = storage { vaultFile.read() }
                override fun decrypt(ciphertext: ByteArray): ByteArray {
                    val derived = derive(ciphertext)
                    key = derived
                    return try {
                        if (VaultContainer.isContainer(ciphertext)) VaultContainer.openWithKey(derived, ciphertext)
                        else CryptoPrimitives.decrypt(derived, ciphertext)
                    } catch (_: BadPaddingException) {
                        throw VaultOpenException(VaultReadError.AUTHENTICATION_FAILED)
                    } catch (_: IOException) {
                        throw VaultOpenException(VaultReadError.IO_FAILURE)
                    }
                }
            })
        result.failure?.let { return Open.Failed(it) }
        return try {
            Open.Unlocked(VaultJson.stringToEntries(checkNotNull(result.document)), checkNotNull(key))
        } catch (_: Exception) { Open.Failed(VaultReadError.CORRUPT) }
    }

    private inline fun <T> storage(operation: () -> T): T = try { operation() }
    catch (_: Exception) { throw VaultOpenException(VaultReadError.IO_FAILURE) }

    /** Serializes [entries], encrypts them under [key] and promotes the vault atomically. */
    @Synchronized
    fun save(key: SecretKey, entries: ArrayList<Entry>?): VaultWriteResult {
        return try {
            writeEncrypted(key, entries)
            VaultWriteResult.Saved
        } catch (error: VaultJson.MalformedVaultException) {
            VaultWriteResult.Rejected(VaultWriteError.INVALID_INPUT)
        } catch (error: IllegalArgumentException) {
            VaultWriteResult.Rejected(VaultWriteError.INVALID_INPUT)
        } catch (error: Exception) {
            VaultWriteResult.Rejected(VaultWriteError.IO_FAILURE)
        }
    }

    /** Byte-for-byte, authenticated full backup. No settings file or re-encryption is needed.
     * Legacy files must first be explicitly migrated with a verified recovery password.
     */
    @Synchronized
    fun snapshot(key: SecretKey): ByteArray {
        val bytes = vaultFile.read()
        require(VaultContainer.isContainer(bytes)) { "Migrate the legacy vault before copying it as a portable backup" }
        VaultContainer.openWithKey(key, bytes).fill(0)
        return bytes
    }

    /** Explicit, atomic migration: keep the original bytes in .bck before promoting the container.
     * Opening or saving a legacy vault never silently migrates it.
     */
    @Synchronized
    @JvmOverloads
    fun migrateToContainer(password: String, permitted: () -> Boolean = { true }): VaultWriteResult {
        if (!permitted()) return VaultWriteResult.Rejected(VaultWriteError.CANCELED)
        val opened = when (val result = open(password)) {
            is Open.Unlocked -> result
            is Open.Failed -> return VaultWriteResult.Rejected(when (result.error) {
                VaultReadError.AUTHENTICATION_FAILED -> VaultWriteError.AUTHENTICATION_FAILED
                VaultReadError.IO_FAILURE -> VaultWriteError.IO_FAILURE
                else -> VaultWriteError.CORRUPT
            })
        }
        try {
            val prior = vaultFile.read()
            if (VaultContainer.isContainer(prior)) return VaultWriteResult.Saved
            val header = VaultContainer.fromSettings(settings)
            val plaintext = CryptoPrimitives.decrypt(opened.key, prior)
            val migrated = try { VaultContainer.seal(opened.key, header, plaintext) } finally { plaintext.fill(0) }
            // Authenticate a complete container before any persistent mutation.
            VaultContainer.open(password, migrated).fill(0)
            val workflow = com.fairuniversal.offlineotp.domain.PersistenceWorkflow(true, false)
            if (!workflow.verified(permitted())) return VaultWriteResult.Rejected(VaultWriteError.CANCELED)
            try { backupFile.writeAtomic(prior) } catch (_: Exception) { return VaultWriteResult.Rejected(VaultWriteError.BACKUP_FAILED) }
            check(workflow.backedUp())
            if (!workflow.beginPromotion(permitted())) return VaultWriteResult.Rejected(VaultWriteError.CANCELED)
            vaultFile.writeAtomic(migrated)
            check(workflow.promoted())
            return VaultWriteResult.Saved
        } catch (_: IllegalArgumentException) { return VaultWriteResult.Rejected(VaultWriteError.INVALID_INPUT) }
        catch (_: Exception) { return VaultWriteResult.Rejected(VaultWriteError.IO_FAILURE) }
        finally { opened.entries.forEach { it.destroy() } }
    }

    /** Copies the current vault bytes to the backup store through its own atomic promotion. */
    @Synchronized
    fun backup(): Boolean = try {
        backupFile.writeAtomic(vaultFile.read())
        true
    } catch (error: RuntimeException) {
        false
    } catch (error: IOException) {
        false
    }

    /** Promotes the backup bytes back over the vault. */
    @Synchronized
    fun restoreBackup(): Boolean = try {
        vaultFile.writeAtomic(backupFile.read())
        true
    } catch (error: RuntimeException) {
        false
    } catch (error: IOException) {
        false
    }

    /**
     * Verifies [currentPassword], provisions fresh Argon2id credentials for [newPassword], and
     * re-encrypts the vault atomically. Credential settings remain untouched until a verified,
     * self-contained replacement is promoted. An ambiguous promotion is never overwritten by
     * an automatic rollback; the prior bytes remain in `.bck` and the candidate is recoverable
     * with the new password even if publishing compatibility settings fails.
     */
    @Synchronized
    fun changePassword(currentPassword: String, newPassword: String): ReKey {
        if (newPassword.isEmpty() || newPassword.length > InputPolicy.MAX_TEXT_CHARS || !StandardCharsets.UTF_8.newEncoder().canEncode(newPassword)) {
            return ReKey.Failed(VaultWriteError.INVALID_INPUT)
        }
        val unlocked = when (val opened = open(currentPassword)) {
            is Open.Unlocked -> opened
            is Open.Failed -> return ReKey.Failed(when (opened.error) {
                VaultReadError.MISSING, VaultReadError.MISSING_KEY -> VaultWriteError.MISSING
                VaultReadError.AUTHENTICATION_FAILED -> VaultWriteError.AUTHENTICATION_FAILED
                VaultReadError.CORRUPT, VaultReadError.RECOVERY_REQUIRED -> VaultWriteError.CORRUPT
                VaultReadError.IO_FAILURE -> VaultWriteError.IO_FAILURE
            })
        }
        val workflow = com.fairuniversal.offlineotp.domain.PersistenceWorkflow(true, false)
        check(workflow.verified(true))
        if (!backup()) {
            unlocked.entries.forEach { it.destroy() }
            return ReKey.Failed(VaultWriteError.BACKUP_FAILED)
        }
        check(workflow.backedUp())
        return try {
            val candidateSettings = CredentialSettings()
            val newKey = provisionCredentials(newPassword, candidateSettings)
            try {
                check(workflow.beginPromotion(true))
                writeEncrypted(newKey, unlocked.entries, VaultContainer.fromSettings(candidateSettings))
                check(workflow.promoted())
                candidateSettings.publish(settings)
                ReKey.Changed(unlocked.entries, newKey)
            } catch (error: Exception) {
                workflow.promotionFailed()
                unlocked.entries.forEach { it.destroy() }
                ReKey.Failed(VaultWriteError.IO_FAILURE)
            }
        } catch (error: IllegalArgumentException) {
            unlocked.entries.forEach { it.destroy() }
            ReKey.Failed(VaultWriteError.INVALID_INPUT)
        } catch (error: Exception) {
            unlocked.entries.forEach { it.destroy() }
            ReKey.Failed(VaultWriteError.IO_FAILURE)
        }
    }

    /**
     * Generates the Argon2id salt/verifier/parameter settings for a new password and returns the
     * matching AES key.
     */
    private val credentialOwner = com.fairuniversal.offlineotp.domain.VaultPasswordCredentials(JvmVaultPasswordDerivation)

    private fun provisionCredentials(password: String, target: KeyValueSettings): SecretKey {
        val salt = CryptoPrimitives.generateRandom(Constants.ARGON2_SALT_LENGTH)
        val memoryKiB = Constants.ARGON2_MEMORY_KIB
        val iterations = Constants.ARGON2_ITERATIONS
        val parallelism = Constants.ARGON2_PARALLELISM
        val derived = try { credentialOwner.derive(password, Constants.KDF_ARGON2ID, salt, memoryKiB, iterations, parallelism) }
        catch (error: Exception) { salt.fill(0); throw error }
        try {
            target.putString(VaultSettingsKeys.AUTH_METHOD,
                Constants.AuthMethod.PASSWORD.name.lowercase())
            target.putString(VaultSettingsKeys.ENCRYPTION,
                Constants.EncryptionType.PASSWORD.name.lowercase())
            target.putString(VaultSettingsKeys.AUTH_KDF, Constants.KDF_ARGON2ID)
            val verifier = derived.verifierBytes()
            try { target.putString(VaultSettingsKeys.AUTH_CREDENTIALS, base64Url(verifier)) }
            finally { verifier.fill(0) }
            target.putString(VaultSettingsKeys.AUTH_SALT, base64Url(salt))
            target.putInt(VaultSettingsKeys.AUTH_MEMORY_KIB, memoryKiB)
            target.putInt(VaultSettingsKeys.AUTH_ITERATIONS, iterations)
            target.putInt(VaultSettingsKeys.AUTH_PARALLELISM, parallelism)
            // SecretKeySpec copies the bytes, so wiping the derived material leaves the key intact.
            val key = derived.keyBytes()
            return try { SecretKeySpec(key, "AES") } finally { key.fill(0) }
        } finally { derived.destroy(); salt.fill(0) }
    }

    private fun deriveSessionKey(password: String): SecretKey {
        val salt = base64UrlDecode(settings.getString(VaultSettingsKeys.AUTH_SALT, ""))
        val verifier = base64UrlDecode(settings.getString(VaultSettingsKeys.AUTH_CREDENTIALS, ""))
        if (salt.isEmpty() || verifier.isEmpty()) throw IllegalStateException("Missing vault credentials")

        val kdf = settings.getString(VaultSettingsKeys.AUTH_KDF, Constants.KDF_PBKDF2)
            .trim()
            .lowercase()
            .ifEmpty { Constants.KDF_PBKDF2 }

        try {
            val derived = credentialOwner.authenticate(password, kdf, salt, verifier,
                settings.getInt(VaultSettingsKeys.AUTH_MEMORY_KIB, Constants.ARGON2_MEMORY_KIB),
                settings.getInt(VaultSettingsKeys.AUTH_ITERATIONS,
                    if (kdf == Constants.KDF_ARGON2ID) Constants.ARGON2_ITERATIONS else Constants.PBKDF2_MIN_AUTH_ITERATIONS),
                settings.getInt(VaultSettingsKeys.AUTH_PARALLELISM, Constants.ARGON2_PARALLELISM))
                ?: throw BadPaddingException("Vault password verification failed")
            try {
                val key = derived.keyBytes()
                return try { SecretKeySpec(key, "AES") } finally { key.fill(0) }
            } finally { derived.destroy() }
        } finally { salt.fill(0); verifier.fill(0) }
    }

    private fun writeEncrypted(key: SecretKey, entries: ArrayList<Entry>?, newHeader: VaultContainer.Header? = null) {
        val plain = VaultJson.entriesToString(entries).toByteArray(StandardCharsets.UTF_8)
        try {
            // Match DatabaseHelper.encryptedEntries: leave room for nonce/tag and the staged UUID.
            if (plain.size > BoundedInputReader.MAX_DOCUMENT_BYTES - 64)
                throw IllegalArgumentException("Vault too large")
            val prior = if (newHeader == null && vaultFile.exists()) vaultFile.read() else null
            val header = newHeader ?: prior?.takeIf { VaultContainer.isContainer(it) }?.let {
                // Authenticate existing metadata before preserving it with a new document.
                VaultContainer.openWithKey(key, it).fill(0)
                VaultContainer.header(it)
            }
            val ciphertext = if (header != null) VaultContainer.seal(key, header, plain)
                else CryptoPrimitives.encrypt(key, plain)
            // Authenticate the complete candidate before allowing a persistent promotion.
            (if (header != null) VaultContainer.openWithKey(key, ciphertext)
                else CryptoPrimitives.decrypt(key, ciphertext)).fill(0)
            val workflow = com.fairuniversal.offlineotp.domain.PersistenceWorkflow(false, false)
            check(workflow.verified(true)); check(workflow.beginPromotion(true))
            try { vaultFile.writeAtomic(ciphertext); check(workflow.promoted()) }
            catch (error: Exception) { workflow.promotionFailed(); throw error }
        } finally {
            Arrays.fill(plain, 0.toByte())
        }
    }

    /** Credential generation is memory-only until the self-contained file is promoted. */
    private class CredentialSettings : KeyValueSettings {
        private val strings = linkedMapOf<String, String>()
        private val ints = linkedMapOf<String, Int>()
        override fun getString(key: String, default: String) = strings[key] ?: default
        override fun getInt(key: String, default: Int) = ints[key] ?: default
        override fun putString(key: String, value: String) { strings[key] = value }
        override fun putInt(key: String, value: Int) { ints[key] = value }
        override fun remove(key: String) { strings.remove(key); ints.remove(key) }
        fun publish(target: KeyValueSettings) {
            strings.forEach { (key, value) -> target.putString(key, value) }
            ints.forEach { (key, value) -> target.putInt(key, value) }
        }
    }

    private fun base64Url(bytes: ByteArray): String = Base64.getUrlEncoder().encodeToString(bytes)

    private fun base64UrlDecode(value: String): ByteArray =
        if (value.isEmpty()) ByteArray(0) else Base64.getUrlDecoder().decode(value)
}
