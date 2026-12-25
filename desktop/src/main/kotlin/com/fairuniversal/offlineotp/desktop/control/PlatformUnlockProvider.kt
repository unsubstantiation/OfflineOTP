package com.fairuniversal.offlineotp.desktop.control

import com.fairuniversal.offlineotp.Utilities.HardwareUnlockEnvelope
import com.fairuniversal.offlineotp.desktop.storage.DesktopPlatformUnlockStore
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKey
import javax.crypto.spec.SecretKeySpec

/** The platform methods this host can enroll, by the tag their records carry. */
enum class PlatformUnlockKind(val tag: String) {
    WINDOWS_HELLO("OfflineOTP platform unlock windows-hello v1"),
    FINGERPRINT("OfflineOTP platform unlock fingerprint v1")
}

/**
 * One platform quick-unlock method for the desktop: confirm the user's presence through the
 * operating system's own prompt (Windows Hello, a fingerprint reader), then release a random
 * secret that seals the vault key into the platform record.
 *
 * Enrollment and unlock share the sealed-envelope skeleton in [BasePlatformUnlockProvider]:
 * generate a secret, confirm presence, custody-store the secret, seal the vault key under it,
 * and verify the round-trip before anything is persisted — the same rule the security-key path
 * follows. What differs per platform is only how presence is confirmed and where the secret is
 * kept between confirmations. A provider is created for the running OS only; on any other host
 * the registry returns null and the security-key path remains the quick unlock.
 *
 * Presence is a gate the operating system enforces (the Hello prompt, the reader's match), but
 * the custody of the secret is the OS user account's, not a hardware key's: these paths protect
 * the sealed record at rest and require the live user, yet a process already running as the same
 * user is not cryptographically excluded the way a FIDO2 PRF secret is. The vault password stays
 * the primary factor; quick unlock remains an alternative unlock path, never a second factor.
 */
interface PlatformUnlockProvider {
    val kind: PlatformUnlockKind

    /** Whether this host can enroll right now (reader present, provider service reachable, …). */
    fun isAvailable(): Boolean

    /** Confirms presence, then replaces the platform record with one sealing [vaultKey]. */
    fun enroll(vaultKey: SecretKey, token: HardwareKeyManager.CancelToken): HardwareKeyManager.Result<Unit>

    /** Confirms presence, then returns the vault key the platform record seals (owned by the caller). */
    fun unlock(token: HardwareKeyManager.CancelToken): HardwareKeyManager.Result<SecretKey>

    /** Drops this provider's custody of [record]'s secret; a record of another kind is left alone. */
    fun discard(record: DesktopPlatformUnlockStore.Record)
}

abstract class BasePlatformUnlockProvider(
    override val kind: PlatformUnlockKind,
    protected val store: DesktopPlatformUnlockStore,
    private val random: SecureRandom = SecureRandom()
) : PlatformUnlockProvider {

    /** Runs the platform's presence prompt; true only when the user actually confirmed. */
    protected abstract fun confirmPresence(token: HardwareKeyManager.CancelToken): Boolean

    /** Custody-stores [secret] under [binding]; returns the bytes to persist in the record. */
    protected abstract fun wrapSecret(binding: ByteArray, secret: ByteArray,
                                      token: HardwareKeyManager.CancelToken): ByteArray?

    /** Recovers the secret [record] was sealed with, after this provider's presence check. */
    protected abstract fun unwrapSecret(record: DesktopPlatformUnlockStore.Record,
                                        token: HardwareKeyManager.CancelToken): ByteArray?

    /** Deletes the custody entry for [record]'s binding, when this platform keeps secrets elsewhere. */
    protected abstract fun discardCustody(record: DesktopPlatformUnlockStore.Record)

    final override fun enroll(vaultKey: SecretKey, token: HardwareKeyManager.CancelToken): HardwareKeyManager.Result<Unit> {
        if (token.isCanceled()) return HardwareKeyManager.Result.Canceled
        if (!confirmPresence(token)) return if (token.isCanceled()) HardwareKeyManager.Result.Canceled else HardwareKeyManager.Result.Failed
        val secret = ByteArray(SECRET_BYTES).also(random::nextBytes)
        try {
            val binding = ByteArray(DesktopPlatformUnlockStore.BINDING_BYTES).also(random::nextBytes)
            val wrapped = wrapSecret(binding, secret, token) ?: return HardwareKeyManager.Result.Failed
            val keyBytes = vaultKey.encoded ?: return HardwareKeyManager.Result.Failed
            try {
                val salt = ByteArray(HardwareUnlockEnvelope.SALT_BYTES).also(random::nextBytes)
                val envelope = HardwareUnlockEnvelope.seal(kind.tag.toByteArray(Charsets.UTF_8), salt, secret, keyBytes)
                val recovered = HardwareUnlockEnvelope.open(envelope, secret)
                try {
                    if (recovered == null || !MessageDigest.isEqual(recovered, keyBytes)) {
                        envelope.fill(0)
                        return HardwareKeyManager.Result.Failed
                    }
                } finally { recovered?.fill(0) }
                if (token.isCanceled()) {
                    envelope.fill(0)
                    return HardwareKeyManager.Result.Canceled
                }
                val record = DesktopPlatformUnlockStore.Record(kind.tag, binding, envelope, wrapped)
                return if (store.write(record)) HardwareKeyManager.Result.Ok(Unit) else HardwareKeyManager.Result.Failed
            } finally { keyBytes.fill(0) }
        } finally { secret.fill(0) }
    }

    final override fun unlock(token: HardwareKeyManager.CancelToken): HardwareKeyManager.Result<SecretKey> {
        if (token.isCanceled()) return HardwareKeyManager.Result.Canceled
        val record = store.read() ?: return HardwareKeyManager.Result.Failed
        if (record.kindTag != kind.tag) return HardwareKeyManager.Result.Failed
        val secret = unwrapSecret(record, token)
            ?: return if (token.isCanceled()) HardwareKeyManager.Result.Canceled else HardwareKeyManager.Result.Failed
        try {
            if (token.isCanceled()) return HardwareKeyManager.Result.Canceled
            val keyBytes = HardwareUnlockEnvelope.open(record.envelope, secret)
                ?: return HardwareKeyManager.Result.Failed
            try {
                // SecretKeySpec copies the bytes; ours is wiped on the way out.
                return HardwareKeyManager.Result.Ok(SecretKeySpec(keyBytes, "AES"))
            } finally { keyBytes.fill(0) }
        } finally { secret.fill(0) }
    }

    final override fun discard(record: DesktopPlatformUnlockStore.Record) {
        if (record.kindTag == kind.tag) discardCustody(record)
    }

    companion object {
        const val SECRET_BYTES = 32
    }
}

/** The one desktop provider for the running OS, or null where the OS offers none. */
object PlatformUnlocks {
    fun forDesktop(
        osName: String = System.getProperty("os.name", ""),
        store: DesktopPlatformUnlockStore,
        systemBus: () -> DBusConnection? = { defaultBus(SocketDBusConnection.systemBusPath()) },
        sessionBus: () -> DBusConnection? = { defaultBus(SocketDBusConnection.sessionBusPath()) }
    ): PlatformUnlockProvider? = when {
        osName.startsWith("Windows", ignoreCase = true) -> WindowsHelloUnlock(store)
        osName.startsWith("Linux", ignoreCase = true) -> FprintdUnlock(store, systemBus, sessionBus)
        else -> null
    }

    private fun defaultBus(path: String?): DBusConnection? {
        if (path == null) return null
        val uid = SocketDBusConnection.currentUid()
        if (uid < 0) return null
        return try { SocketDBusConnection.connect(path, uid) } catch (_: Exception) { null }
    }
}
