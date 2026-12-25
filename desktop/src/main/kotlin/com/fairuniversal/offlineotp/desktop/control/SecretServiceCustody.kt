package com.fairuniversal.offlineotp.desktop.control

import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * The Linux custody for a platform secret: the user's Secret Service collection (GNOME Keyring,
 * KWallet's secret-service face, KeePassXC's, …) over the session bus. The item is addressed by
 * the platform record's random binding, so reinstalling or re-enrolling replaces exactly one
 * item and another vault's record never reads this one's secret.
 *
 * This is user-account custody, honestly scoped: the collection is unlocked at login and a
 * same-user process can ask for the item without a fingerprint. The fingerprint check in
 * [FprintdUnlock] is the gate this app applies before asking; the keyring's own at-rest
 * encryption (tied to the login password) is what protects the secret off a powered-down disk.
 * Every failure collapses to false/null — no D-Bus error text, which can name collections and
 * items, reaches the UI.
 */
internal class SecretServiceCustody(private val connect: () -> DBusConnection?) {

    fun store(binding: ByteArray, secret: ByteArray, token: HardwareKeyManager.CancelToken): Boolean =
        runCatching {
            connect()?.use { conn ->
                val session = openSession(conn)
                val collection = defaultCollection(conn) ?: return@runCatching false
                val properties = DBusStruct(listOf(
                    ITEM_LABEL,
                    attributes(binding),
                    DBusStruct(listOf(session, emptyList<Byte>(), secret.toList(), CONTENT_TYPE))
                ))
                val reply = conn.call(SERVICE, collection, COLLECTION_IFACE, "CreateItem",
                    "(sa{sv}(oayys))b", listOf(properties, true))
                val prompt = reply.values.getOrNull(1) as? String
                if (prompt != null && prompt != "/") awaitPrompt(conn, prompt, token)
                true
            } ?: false
        }.getOrDefault(false)

    fun load(binding: ByteArray, token: HardwareKeyManager.CancelToken): ByteArray? = runCatching {
        connect()?.use { conn ->
            val session = openSession(conn)
            val (unlocked, locked) = search(conn, binding)
            val items = unlocked + locked
            if (items.isEmpty()) return@runCatching null
            if (locked.isNotEmpty()) {
                val reply = conn.call(SERVICE, SERVICE_PATH, SERVICE_IFACE, "Unlock", "ao", listOf(locked))
                val prompt = reply.values.getOrNull(1) as? String
                if (prompt != null && prompt != "/") awaitPrompt(conn, prompt, token)
            }
            val reply = conn.call(SERVICE, SERVICE_PATH, SERVICE_IFACE, "GetSecrets", "aoo",
                listOf(items, session))
            val secrets = reply.values.getOrNull(0) as? Map<*, *> ?: return@runCatching null
            val prepared = secrets.values.firstOrNull() as? DBusStruct ?: return@runCatching null
            val bytes = prepared.values.getOrNull(2) as? List<*> ?: return@runCatching null
            ByteArray(bytes.size) { (bytes[it] as Byte) }
        }
    }.getOrNull()

    fun delete(binding: ByteArray) {
        runCatching {
            connect()?.use { conn ->
                val (unlocked, locked) = search(conn, binding)
                for (path in unlocked + locked) {
                    runCatching { conn.call(SERVICE, path, ITEM_IFACE, "Delete", "") }
                }
            }
        }
    }

    private fun openSession(conn: DBusConnection): String {
        val reply = conn.call(SERVICE, SERVICE_PATH, SERVICE_IFACE, "OpenSession", "sv",
            listOf("plain", DBusVariant("u", 0L)))
        return reply.values[1] as String
    }

    private fun defaultCollection(conn: DBusConnection): String? {
        fun property(name: String): Any? = runCatching {
            conn.call(SERVICE, SERVICE_PATH, "org.freedesktop.DBus.Properties", "Get", "ss",
                listOf(SERVICE_IFACE, name)).values.firstOrNull()
        }.getOrNull()
        (property("DefaultCollection") as? DBusVariant)?.value?.let { return it as? String }
        val collections = (property("Collections") as? DBusVariant)?.value as? List<*>
        return collections?.firstOrNull() as? String
    }

    private fun search(conn: DBusConnection, binding: ByteArray): Pair<List<String>, List<String>> {
        val reply = conn.call(SERVICE, SERVICE_PATH, SERVICE_IFACE, "SearchItems", "a{sa{sv}}",
            listOf(attributes(binding)))
        @Suppress("UNCHECKED_CAST")
        val unlocked = reply.values.getOrNull(0) as? List<String> ?: emptyList()
        @Suppress("UNCHECKED_CAST")
        val locked = reply.values.getOrNull(1) as? List<String> ?: emptyList()
        return unlocked to locked
    }

    private fun attributes(binding: ByteArray): Map<String, DBusVariant> = mapOf(
        "application" to DBusVariant("s", APPLICATION),
        "binding" to DBusVariant("s", binding.joinToString("") { "%02x".format(it.toInt() and 0xFF) })
    )

    private fun awaitPrompt(conn: DBusConnection, promptPath: String, token: HardwareKeyManager.CancelToken): Boolean {
        val latch = CountDownLatch(1)
        val unsubscribe = conn.addSignalListener("Completed", "org.freedesktop.secrets.Prompt") { signal ->
            if (signal.path == promptPath) latch.countDown()
        }
        try {
            val deadline = System.nanoTime() + PROMPT_TIMEOUT_MS * 1_000_000L
            while (System.nanoTime() < deadline) {
                if (latch.await(200, TimeUnit.MILLISECONDS)) return true
                if (token.isCanceled()) return false
            }
            return false
        } finally {
            unsubscribe()
        }
    }

    private companion object {
        const val SERVICE = "org.freedesktop.secrets"
        const val SERVICE_PATH = "/org/freedesktop/secrets"
        const val SERVICE_IFACE = "org.freedesktop.secrets.Service"
        const val COLLECTION_IFACE = "org.freedesktop.secrets.Collection"
        const val ITEM_IFACE = "org.freedesktop.secrets.Item"
        const val APPLICATION = "OfflineOTP"
        const val ITEM_LABEL = "OfflineOTP quick unlock"
        const val CONTENT_TYPE = "application/octet-stream"
        const val PROMPT_TIMEOUT_MS = 30_000L
    }
}
