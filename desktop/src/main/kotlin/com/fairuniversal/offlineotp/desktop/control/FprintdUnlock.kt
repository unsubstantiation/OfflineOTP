package com.fairuniversal.offlineotp.desktop.control

import com.fairuniversal.offlineotp.desktop.storage.DesktopPlatformUnlockStore
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference

/**
 * Debian/Linux quick unlock through the fingerprint reader fprintd manages: claim the device,
 * start a verify for any enrolled finger, and wait for the `verify-matched` signal. Presence is
 * the gate; the secret it releases lives in the user's Secret Service collection (see
 * [SecretServiceCustody] for the honest limits of that custody). Enrolling a finger itself stays
 * the operating system's job (GNOME Settings, `fprintd-enroll`); this provider only ever asks
 * the reader to confirm a finger that is already enrolled and fails closed, untimed and
 * unmessaged, when none is.
 *
 * Both buses are connected per operation and closed after it, so a missing daemon or keyring is
 * simply "not available" and never a held socket or a reader thread.
 */
internal class FprintdUnlock(
    store: DesktopPlatformUnlockStore,
    private val systemBus: () -> DBusConnection?,
    sessionBus: () -> DBusConnection?
) : BasePlatformUnlockProvider(PlatformUnlockKind.FINGERPRINT, store) {

    private val custody = SecretServiceCustody(sessionBus)

    override fun isAvailable(): Boolean = runCatching {
        systemBus()?.use { conn ->
            val device = resolveDevice(conn) ?: return@use false
            // When the daemon can say, require at least one enrolled finger; older daemons that
            // lack the list simply answer at verify time instead.
            enrolledFingerCount(conn, device)?.let { it > 0 } ?: true
        } ?: false
    }.getOrDefault(false)

    override fun confirmPresence(token: HardwareKeyManager.CancelToken): Boolean = runCatching {
        systemBus()?.use { conn ->
            val device = resolveDevice(conn) ?: return@use false
            val user = System.getProperty("user.name")?.takeIf { it.isNotEmpty() } ?: return@use false
            if (runCatching { conn.call(SERVICE, device, DEVICE_IFACE, "Claim", "s", listOf(user)) }.isFailure) {
                return@use false
            }
            try {
                verifyOnce(conn, device, token)
            } finally {
                runCatching { conn.call(SERVICE, device, DEVICE_IFACE, "VerifyStop", "") }
                runCatching { conn.call(SERVICE, device, DEVICE_IFACE, "Release", "") }
            }
        } ?: false
    }.getOrDefault(false)

    override fun wrapSecret(binding: ByteArray, secret: ByteArray,
                            token: HardwareKeyManager.CancelToken): ByteArray? =
        if (custody.store(binding, secret, token)) ByteArray(0) else null

    override fun unwrapSecret(record: DesktopPlatformUnlockStore.Record,
                              token: HardwareKeyManager.CancelToken): ByteArray? {
        // Presence first, custody second (the base enroll path confirms before wrapping, too).
        if (!confirmPresence(token)) return null
        return custody.load(record.binding, token)
    }

    override fun discardCustody(record: DesktopPlatformUnlockStore.Record) {
        custody.delete(record.binding)
    }

    private fun resolveDevice(conn: DBusConnection): String? {
        runCatching {
            conn.call(SERVICE, MANAGER_PATH, MANAGER_IFACE, "DefaultDevice", "")
                .values.firstOrNull()?.let { return it as? String }
        }
        return runCatching {
            val devices = conn.call(SERVICE, MANAGER_PATH, MANAGER_IFACE, "GetDevices", "")
                .values.firstOrNull() as? List<*>
            devices?.firstOrNull() as? String
        }.getOrNull()
    }

    private fun enrolledFingerCount(conn: DBusConnection, device: String): Int? = runCatching {
        (conn.call(SERVICE, device, DEVICE_IFACE, "ListEnrolledFingers", "")
            .values.firstOrNull() as? List<*>)?.size
    }.getOrNull()

    private fun verifyOnce(conn: DBusConnection, device: String, token: HardwareKeyManager.CancelToken): Boolean {
        val outcome = AtomicReference<Boolean?>()
        val latch = CountDownLatch(1)
        val unsubscribe = conn.addSignalListener("VerifyStatus", DEVICE_IFACE) { signal ->
            val status = signal.values.firstOrNull() as? String ?: return@addSignalListener
            when {
                status == "verify-matched" -> { outcome.set(true); latch.countDown() }
                isTerminalFailure(status) -> { outcome.set(false); latch.countDown() }
                else -> Unit // not-matched and friends: the reader is still listening.
            }
        }
        try {
            conn.call(SERVICE, device, DEVICE_IFACE, "VerifyStart", "s", listOf(ANY_FINGER))
            val deadline = System.nanoTime() + VERIFY_TIMEOUT_MS * 1_000_000L
            while (System.nanoTime() < deadline) {
                if (latch.await(200, TimeUnit.MILLISECONDS)) break
                if (token.isCanceled()) return false
            }
            return outcome.get() == true
        } finally {
            unsubscribe()
        }
    }

    private fun isTerminalFailure(status: String): Boolean =
        status.contains("disconnected") || status.contains("no-enrolled")

    private companion object {
        const val SERVICE = "org.freedesktop.Fprint"
        const val MANAGER_PATH = "/org/freedesktop/Fprint/Manager"
        const val MANAGER_IFACE = "org.freedesktop.Fprint.Manager"
        const val DEVICE_IFACE = "org.freedesktop.Fprint.Device"
        const val ANY_FINGER = "any"
        const val VERIFY_TIMEOUT_MS = 30_000L
    }
}
