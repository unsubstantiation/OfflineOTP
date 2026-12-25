package com.fairuniversal.offlineotp.Utilities

import java.io.IOException

/**
 * Native JVM port for one replaceable, crash-safe byte file (vault, backup or journal).
 * The shared VaultPersistenceExecutor controls sequencing; this adapter owns bytes and durability.
 * A post-promotion verification/acknowledgment failure may mean the new target is installed;
 * callers must preserve the rollback copy rather than assume failure means no mutation.
 *
 * The Android adapter is backed by `android.util.AtomicFile`; the desktop adapter uses a
 * `java.nio` temp-file-and-move pair. Implementations must guarantee that a failed write never
 * leaves a partially promoted target and that [read] enforces the document size bound, so the
 * portable [PasswordVault] engine stays identical on both platforms.
 */
interface AtomicByteStore {
    /** True when a promoted target (or a still-recoverable staging file) exists. */
    fun exists(): Boolean

    /** Recoverable staging/journal state must prevent ordinary replacement. */
    fun hasPending(): Boolean = false

    /**
     * Reads the whole target, bounded by [BoundedInputReader.MAX_DOCUMENT_BYTES]. Throws
     * [IOException] for an I/O failure or an oversized document.
     */
    @Throws(IOException::class)
    fun read(): ByteArray

    /**
     * Writes [data] through a synced staging file, promotes it atomically, and verifies the
     * promoted bytes equal [data]. A failed promotion must not corrupt the previous target.
     */
    @Throws(IOException::class)
    fun writeAtomic(data: ByteArray)

    /** Removes the target and any staging files; a missing target is not an error. */
    fun delete()
}

/**
 * Platform port for the small, flat key/value surface a password vault needs. The Android adapter
 * is a `SharedPreferences` view; the desktop adapter is a properties file. Values are restricted
 * to strings and ints, which keeps every stored encoding portable.
 */
interface KeyValueSettings {
    fun getString(key: String, default: String): String

    fun putString(key: String, value: String)

    fun getInt(key: String, default: Int): Int

    fun putInt(key: String, value: Int)

    fun remove(key: String)

    /**
     * The keys this store currently holds.
     *
     * The preferences export uses it to tell an *absent* setting from one stored at its default,
     * and to report stored keys this build does not understand. An adapter that cannot enumerate
     * its store keeps the empty default: an export then writes every known default and reports
     * nothing as skipped.
     */
    fun keys(): Set<String> = emptySet()

    /**
     * The vault key was replaced, so anything stored next to the vault that wraps the *previous*
     * key is dead and must not be offered again — the FIDO2 hardware-unlock envelope, a biometric
     * wrapper, a keychain item.
     *
     * Defaulted to nothing for an adapter with no such records. The desktop properties adapter deletes its sibling envelope here; Android's equivalent
     * invalidation happens inside its vault transaction (`Settings.commitVaultSettings`). One rule,
     * two platform-shaped places to carry it out.
     */
    fun vaultKeyReplaced() {}
}
