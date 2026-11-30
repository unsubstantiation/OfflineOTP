package com.fairuniversal.offlineotp.Utilities

import android.content.Context
import java.nio.charset.StandardCharsets
import java.util.UUID
import java.util.concurrent.locks.ReentrantLock
import com.fairuniversal.offlineotp.domain.AutomaticBackupMutex
import com.fairuniversal.offlineotp.domain.PendingBackupMarker
import com.fairuniversal.offlineotp.domain.PendingBackupStage
import com.fairuniversal.offlineotp.domain.PendingBackupOwner
import com.fairuniversal.offlineotp.domain.PendingBackupStore
import javax.crypto.Mac
import javax.crypto.SecretKey
import javax.crypto.spec.SecretKeySpec

/**
 * A non-secret, durable retry marker. The optional keyed digest records the vault immediately
 * before the first pending change, so an interrupted failed save does not produce a new backup.
 * Marker changes are serialized with vault mutations; no entries or passwords are persisted here.
 */
internal object PendingAutomaticBackup {
    private const val TOKEN = "internal_pending_automatic_backup"
    private const val BEFORE = "internal_pending_backup_before_hmac"
    private val domain = "OfflineOTP automatic backup pending v1".toByteArray(StandardCharsets.UTF_8)
    // Context is supplied only while holding MutationLock; never retain an Activity or a store
    // callback on detached workers. The shared owner retains only non-secret claim tokens.
    private var storageContext: Context? = null
    private val owner = PendingBackupOwner(object : PendingBackupStore {
        override fun read(): PendingBackupMarker? {
            val prefs = AppPreferences.getDefaultSharedPreferences(checkNotNull(storageContext))
            val token = prefs.getString(TOKEN, null) ?: return null
            return PendingBackupMarker(token, prefs.getString(BEFORE, null))
        }
        override fun write(marker: PendingBackupMarker?): Boolean {
            val edit = AppPreferences.getDefaultSharedPreferences(checkNotNull(storageContext)).edit()
            if (marker == null) edit.remove(TOKEN).remove(BEFORE)
            else {
                edit.putString(TOKEN, marker.token)
                if (marker.before == null) edit.remove(BEFORE) else edit.putString(BEFORE, marker.before)
            }
            return edit.commit()
        }
    }, object : AutomaticBackupMutex {
        private val native = ReentrantLock()
        override fun lock() = native.lock()
        override fun unlock() = native.unlock()
    }, { UUID.randomUUID().toString() })

    private fun <T> stored(context: Context, action: () -> T): T = synchronized(VaultSession.MutationLock) {
        val previous = storageContext
        storageContext = context.getApplicationContext()
        try { action() } finally { storageContext = previous }
    }
    fun read(context: Context): PendingBackupMarker? = stored(context) { owner.read() }
    fun claim(context: Context, token: String): Boolean = stored(context) { owner.claim(token) }
    // Cancellation must never acquire MutationLock while the task callback lock is held.
    fun release(token: String) = owner.release(token)
    fun stage(context: Context, before: String?): PendingBackupStage = stored(context) { owner.stage(before) }
    fun rollback(context: Context, stage: PendingBackupStage) = stored(context) { owner.rollback(stage) }
    fun canDropReverted(context: Context, marker: PendingBackupMarker, digest: String?): Boolean =
        stored(context) { owner.canDropReverted(marker, digest) }
    fun complete(context: Context, token: String) = stored(context) { owner.complete(token) }
    fun clear(context: Context) = stored(context) { owner.clear() }

    /** Returns null for non-exportable legacy Keystore keys; retry then errs toward preserving data. */
    fun fingerprint(serialized: String, key: SecretKey): String? {
        // Some providers may return an aliased encoding. Wipe only our own copy, never the
        // provider's array, which might also be the active vault key.
        val encoded = try { key.encoded } catch (_: RuntimeException) { null } ?: return null
        val raw = encoded.clone()
        var derived: ByteArray? = null
        var plaintext: ByteArray? = null
        try {
            val mac = Mac.getInstance("HmacSHA256")
            mac.init(SecretKeySpec(raw, "HmacSHA256"))
            derived = mac.doFinal(domain)
            mac.init(SecretKeySpec(derived, "HmacSHA256"))
            plaintext = serialized.toByteArray(StandardCharsets.UTF_8)
            return mac.doFinal(plaintext).joinToString("") { "%02x".format(it.toInt() and 0xff) }
        } catch (_: Exception) {
            return null
        } finally {
            raw.fill(0)
            derived?.fill(0)
            plaintext?.fill(0)
        }
    }
}
