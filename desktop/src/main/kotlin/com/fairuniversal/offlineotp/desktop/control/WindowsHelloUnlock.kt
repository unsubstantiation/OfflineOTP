package com.fairuniversal.offlineotp.desktop.control

import com.fairuniversal.offlineotp.desktop.storage.DesktopPlatformUnlockStore
import java.lang.foreign.Arena
import java.lang.foreign.FunctionDescriptor
import java.lang.foreign.Linker
import java.lang.foreign.MemorySegment
import java.lang.foreign.SymbolLookup
import java.lang.foreign.ValueLayout
import java.lang.invoke.MethodHandle
import java.nio.charset.StandardCharsets
import java.security.SecureRandom

/**
 * Windows quick unlock through Windows Hello: the app holds a non-exportable ECDSA key in the
 * Microsoft Passport key storage provider, and *using* that key makes Windows prompt for Hello
 * (face, fingerprint or PIN, as the user configured). Signing a fresh challenge is therefore the
 * presence confirmation — the signature itself is discarded. The platform secret is wrapped with
 * DPAPI-NG for the current user's SID, so the stored record is useless off this account, while a
 * process already running as the user could in principle unwrap it without signing (see the
 * threat-model note on [PlatformUnlockProvider]).
 *
 * Native calls go through the JDK's Foreign Function &amp; Memory API against `ncrypt.dll`,
 * `advapi32.dll` and `kernel32.dll` — no third-party native library to extract or sign. The
 * class is only loaded on Windows, where it needs a JDK 22+ runtime and
 * `--enable-native-access=ALL-UNNAMED` for the restricted downcalls. Every failure collapses to
 * the same untyped outcome; no native error text (which can carry account data) ever surfaces.
 */
internal class WindowsHelloUnlock(
    store: DesktopPlatformUnlockStore,
    private val random: SecureRandom = SecureRandom()
) : BasePlatformUnlockProvider(PlatformUnlockKind.WINDOWS_HELLO, store) {

    private val native = WindowsHelloNative()

    @Volatile private var availableProbe: Boolean? = null
    @Volatile private var cachedSid: String? = null

    override fun isAvailable(): Boolean {
        availableProbe?.let { return it }
        val result = runCatching { native.providerOpens() }.getOrDefault(false)
        availableProbe = result
        return result
    }

    override fun confirmPresence(token: HardwareKeyManager.CancelToken): Boolean {
        val challenge = ByteArray(32).also(random::nextBytes)
        try {
            return runCatching { native.signChallenge(challenge, createIfMissing = true) }.getOrDefault(false)
        } finally { challenge.fill(0) }
    }

    override fun wrapSecret(binding: ByteArray, secret: ByteArray,
                            token: HardwareKeyManager.CancelToken): ByteArray? {
        val sid = userSid() ?: return null
        return runCatching { native.dpapiProtect(secret, sid) }.getOrNull()
    }

    override fun unwrapSecret(record: DesktopPlatformUnlockStore.Record,
                              token: HardwareKeyManager.CancelToken): ByteArray? {
        // Presence first: the Passport signing is what raises the Hello prompt.
        if (!confirmPresence(token)) return null
        val sid = userSid() ?: return null
        return runCatching { native.dpapiUnprotect(record.wrapped) }.getOrNull()
    }

    override fun discardCustody(record: DesktopPlatformUnlockStore.Record) {
        // The wrapped secret lives inside the record itself; removing it is the whole custody
        // story. The (non-exportable) Passport key is deleted best-effort so a later enrollment
        // starts from a clean name.
        runCatching { native.deleteKey() }
    }

    private fun userSid(): String? {
        cachedSid?.let { return it }
        val sid = runCatching { native.currentUserSid() }.getOrNull() ?: return null
        cachedSid = sid
        return sid
    }
}

/** The raw NCrypt/DPAPI/token surface, one confined arena per operation. */
private class WindowsHelloNative {
    private val linker: Linker = Linker.nativeLinker()
    private val ncrypt: SymbolLookup by lazy { SymbolLookup.libraryLookup("ncrypt", Arena.global()) }
    private val advapi32: SymbolLookup by lazy { SymbolLookup.libraryLookup("advapi32", Arena.global()) }
    private val kernel32: SymbolLookup by lazy { SymbolLookup.libraryLookup("kernel32", Arena.global()) }

    private val openStorageProvider: MethodHandle by lazy {
        handle(ncrypt, "NCryptOpenStorageProvider", intFn(ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.JAVA_INT))
    }
    private val closeStorageProvider: MethodHandle by lazy {
        handle(ncrypt, "NCryptCloseStorageProvider", intFn(ValueLayout.ADDRESS))
    }
    private val createPersistedKey: MethodHandle by lazy {
        // (provider, key out, algorithm, name, legacy spec, flags) — six parameters.
        handle(ncrypt, "NCryptCreatePersistedKey", intFn(ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.JAVA_INT, ValueLayout.JAVA_INT))
    }
    private val openKey: MethodHandle by lazy {
        // (provider, key out, name, parameter list, flags) — the list is a pointer, not an int.
        handle(ncrypt, "NCryptOpenKey", intFn(ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.JAVA_INT))
    }
    private val setProperty: MethodHandle by lazy {
        handle(ncrypt, "NCryptSetProperty", intFn(ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.JAVA_INT, ValueLayout.JAVA_INT))
    }
    private val finalizeKey: MethodHandle by lazy {
        handle(ncrypt, "NCryptFinalizeKey", intFn(ValueLayout.ADDRESS, ValueLayout.JAVA_INT))
    }
    private val freeObject: MethodHandle by lazy {
        handle(ncrypt, "NCryptFreeObject", intFn(ValueLayout.ADDRESS))
    }
    private val ncryptDeleteKey: MethodHandle by lazy {
        handle(ncrypt, "NCryptDeleteKey", intFn(ValueLayout.ADDRESS))
    }
    private val signHash: MethodHandle by lazy {
        handle(ncrypt, "NCryptSignHash",
            intFn(ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.JAVA_INT,
                ValueLayout.ADDRESS, ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.JAVA_INT))
    }
    private val protectSecret: MethodHandle by lazy {
        handle(ncrypt, "NCryptProtectSecret",
            intFn(ValueLayout.ADDRESS, ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.JAVA_INT,
                ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.ADDRESS))
    }
    private val unprotectSecret: MethodHandle by lazy {
        // (blob, blob size, flags, allocator, parameter list, blob out, size out) — seven
        // parameters; unlike ProtectSecret there is no protection-descriptor argument.
        handle(ncrypt, "NCryptUnprotectSecret",
            intFn(ValueLayout.ADDRESS, ValueLayout.JAVA_INT, ValueLayout.JAVA_INT, ValueLayout.ADDRESS,
                ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.ADDRESS))
    }
    private val openProcessToken: MethodHandle by lazy {
        handle(advapi32, "OpenProcessToken", intFn(ValueLayout.ADDRESS, ValueLayout.JAVA_INT, ValueLayout.ADDRESS))
    }
    private val getTokenInformation: MethodHandle by lazy {
        handle(advapi32, "GetTokenInformation",
            intFn(ValueLayout.ADDRESS, ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.JAVA_INT, ValueLayout.ADDRESS))
    }
    private val convertSidToStringSid: MethodHandle by lazy {
        handle(advapi32, "ConvertSidToStringSidW", intFn(ValueLayout.ADDRESS, ValueLayout.ADDRESS))
    }
    private val getCurrentProcess: MethodHandle by lazy {
        handle(kernel32, "GetCurrentProcess", FunctionDescriptor.of(ValueLayout.ADDRESS))
    }
    private val closeHandle: MethodHandle by lazy {
        handle(kernel32, "CloseHandle", intFn(ValueLayout.ADDRESS))
    }
    private val localFree: MethodHandle by lazy {
        handle(kernel32, "LocalFree", FunctionDescriptor.of(ValueLayout.ADDRESS, ValueLayout.ADDRESS))
    }

    private fun intFn(vararg layouts: ValueLayout): FunctionDescriptor = FunctionDescriptor.of(ValueLayout.JAVA_INT, *layouts)

    private fun handle(library: SymbolLookup, name: String, descriptor: FunctionDescriptor): MethodHandle =
        linker.downcallHandle(library.find(name).orElseThrow { UnsatisfiedLinkError(name) }, descriptor)

    // invokeWithArguments rather than a spread into invokeExact, which Kotlin forbids for
    // signature-polymorphic calls; the conversions it performs are the identity for these shapes.
    private fun callInt(handle: MethodHandle, vararg args: Any?): Int =
        (handle.invokeWithArguments(args.asList()) as Number).toInt()

    private fun wide(arena: Arena, value: String): MemorySegment =
        arena.allocateFrom(value, StandardCharsets.UTF_16LE)

    /** The probe behind `isAvailable`: the Passport provider opens. */
    fun providerOpens(): Boolean = Arena.ofConfined().use { arena ->
        val provider = arena.allocate(ValueLayout.ADDRESS)
        val status = callInt(openStorageProvider, provider, wide(arena, PASSPORT_PROVIDER), 0)
        if (status != 0) return@use false
        val handle = provider.get(ValueLayout.ADDRESS, 0)
        callInt(closeStorageProvider, handle)
        true
    }

    /**
     * Opens (or, when [createIfMissing], creates) the app's Passport key and signs [challenge]
     * with it. Signing a Passport key is the operation Windows answers with a Hello prompt, so a
     * consenting user is the only way this returns true.
     */
    fun signChallenge(challenge: ByteArray, createIfMissing: Boolean): Boolean = Arena.ofConfined().use { arena ->
        val provider = arena.allocate(ValueLayout.ADDRESS)
        if (callInt(openStorageProvider, provider, wide(arena, PASSPORT_PROVIDER), 0) != 0) return@use false
        val providerHandle = provider.get(ValueLayout.ADDRESS, 0)
        try {
            val key = arena.allocate(ValueLayout.ADDRESS)
            var status = callInt(openKey, providerHandle, key, wide(arena, KEY_NAME), MemorySegment.NULL, 0)
            if (status != 0) {
                if (!createIfMissing) return@use false
                status = callInt(createPersistedKey, providerHandle, key,
                    wide(arena, ECDSA_P256), wide(arena, KEY_NAME), 0, 0)
                if (status != 0) return@use false
                val created = key.get(ValueLayout.ADDRESS, 0)
                val policy = arena.allocate(ValueLayout.JAVA_INT)
                policy.set(ValueLayout.JAVA_INT, 0, 0)
                // Export Policy = 0 (best effort; Passport keys are non-exportable regardless):
                // the key never leaves the provider.
                callInt(setProperty, created, wide(arena, EXPORT_POLICY), policy, 4, 0)
                if (callInt(finalizeKey, created, 0) != 0) {
                    callInt(freeObject, created)
                    return@use false
                }
            }
            val keyHandle = key.get(ValueLayout.ADDRESS, 0)
            try {
                val data = arena.allocate(challenge.size.toLong())
                MemorySegment.copy(challenge, 0, data, ValueLayout.JAVA_BYTE, 0, challenge.size)
                val signature = arena.allocate(SIGNATURE_BYTES.toLong())
                val signatureLength = arena.allocate(ValueLayout.JAVA_INT)
                val signed = callInt(signHash, keyHandle, MemorySegment.NULL, data, challenge.size,
                    signature, SIGNATURE_BYTES, signatureLength, 0)
                signed == 0 && signatureLength.get(ValueLayout.JAVA_INT, 0) > 0
            } finally {
                callInt(freeObject, keyHandle)
            }
        } finally {
            callInt(closeStorageProvider, providerHandle)
        }
    }

    fun deleteKey() {
        Arena.ofConfined().use { arena ->
            val provider = arena.allocate(ValueLayout.ADDRESS)
            if (callInt(openStorageProvider, provider, wide(arena, PASSPORT_PROVIDER), 0) != 0) return
            val providerHandle = provider.get(ValueLayout.ADDRESS, 0)
            try {
                val key = arena.allocate(ValueLayout.ADDRESS)
                if (callInt(openKey, providerHandle, key, wide(arena, KEY_NAME), MemorySegment.NULL, 0) == 0) {
                    val keyHandle = key.get(ValueLayout.ADDRESS, 0)
                    callInt(ncryptDeleteKey, keyHandle)
                    callInt(freeObject, keyHandle)
                }
            } finally {
                callInt(closeStorageProvider, providerHandle)
            }
        }
    }

    fun dpapiProtect(secret: ByteArray, sid: String): ByteArray? = Arena.ofConfined().use { arena ->
        val data = arena.allocate(secret.size.toLong())
        MemorySegment.copy(secret, 0, data, ValueLayout.JAVA_BYTE, 0, secret.size)
        val out = arena.allocate(ValueLayout.ADDRESS)
        val outLength = arena.allocate(ValueLayout.JAVA_INT)
        val status = callInt(protectSecret, data, secret.size, wide(arena, "sid://$sid"), 0,
            MemorySegment.NULL, MemorySegment.NULL, out, outLength)
        if (status != 0) return@use null
        copyOutAndFree(out.get(ValueLayout.ADDRESS, 0), outLength.get(ValueLayout.JAVA_INT, 0))
    }

    fun dpapiUnprotect(blob: ByteArray): ByteArray? = Arena.ofConfined().use { arena ->
        val data = arena.allocate(blob.size.toLong())
        MemorySegment.copy(blob, 0, data, ValueLayout.JAVA_BYTE, 0, blob.size)
        val out = arena.allocate(ValueLayout.ADDRESS)
        val outLength = arena.allocate(ValueLayout.JAVA_INT)
        val status = callInt(unprotectSecret, data, blob.size, 0, MemorySegment.NULL,
            MemorySegment.NULL, out, outLength)
        if (status != 0) return@use null
        copyOutAndFree(out.get(ValueLayout.ADDRESS, 0), outLength.get(ValueLayout.JAVA_INT, 0))
    }

    private fun copyOutAndFree(segment: MemorySegment, length: Int): ByteArray? {
        if (length <= 0) return null
        val result = ByteArray(length)
        segment.asByteBuffer().get(result)
        callInt(localFree, segment)
        return result
    }

    fun currentUserSid(): String? = Arena.ofConfined().use { arena ->
        val process = getCurrentProcess.invokeExact() as MemorySegment
        val tokenSlot = arena.allocate(ValueLayout.ADDRESS)
        if (callInt(openProcessToken, process, TOKEN_QUERY, tokenSlot) != 0) return@use null
        val token = tokenSlot.get(ValueLayout.ADDRESS, 0)
        try {
            val needed = arena.allocate(ValueLayout.JAVA_INT)
            callInt(getTokenInformation, token, TOKEN_USER, MemorySegment.NULL, 0, needed)
            val size = needed.get(ValueLayout.JAVA_INT, 0)
            if (size <= 0) return@use null
            val buffer = arena.allocate(size.toLong())
            if (callInt(getTokenInformation, token, TOKEN_USER, buffer, size, needed) == 0) return@use null
            val sid = buffer.get(ValueLayout.ADDRESS, 0)
            val textSlot = arena.allocate(ValueLayout.ADDRESS)
            if (callInt(convertSidToStringSid, sid, textSlot) == 0) return@use null
            val text = textSlot.get(ValueLayout.ADDRESS, 0)
            try {
                text.getString(0, StandardCharsets.UTF_16LE)
            } finally {
                callInt(localFree, text)
            }
        } finally {
            callInt(closeHandle, token)
        }
    }

    private companion object {
        const val PASSPORT_PROVIDER = "Microsoft Passport Key Storage Provider"
        const val KEY_NAME = "OfflineOTP.PlatformUnlock.v1"
        const val ECDSA_P256 = "ECDSA_P256"
        const val EXPORT_POLICY = "Export Policy"
        const val SIGNATURE_BYTES = 128
        const val TOKEN_QUERY = 8
        const val TOKEN_USER = 1
    }
}
