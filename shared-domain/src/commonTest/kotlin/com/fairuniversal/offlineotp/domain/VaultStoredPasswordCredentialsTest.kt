package com.fairuniversal.offlineotp.domain

import kotlin.test.*

class VaultStoredPasswordCredentialsTest {
    private class Derivation : VaultPasswordDerivation {
        var calls = 0
        var algorithm = ""
        var parameters = emptyList<Int>()
        var saltCopy = byteArrayOf()
        private fun raw(salt: ByteArray, size: Int): ByteArray {
            calls++; saltCopy = salt.copyOf()
            return ByteArray(size) { 1 }
        }
        override fun argon2id(password: String, salt: ByteArray, memoryKiB: Int, iterations: Int, parallelism: Int): ByteArray {
            algorithm = "argon2id"; parameters = listOf(memoryKiB, iterations, parallelism)
            return raw(salt, 64)
        }
        override fun pbkdf2(password: String, salt: ByteArray, iterations: Int): ByteArray {
            algorithm = "pbkdf2"; parameters = listOf(iterations)
            return raw(salt, 32)
        }
    }
    private val legacy = mapOf("auth_salt" to "AAECAwQFBgc=", "auth_credentials" to "AQEBAQEBAQEBAQEBAQEBAQ==")
    private val argon = legacy + mapOf("auth_kdf" to " ARGON2ID ", "auth_salt" to "AAECAwQFBgcICQoLDA0ODw==",
        "auth_credentials" to "AQEBAQEBAQEBAQEBAQEBAQEBAQEBAQEBAQEBAQEBAQE=")

    @Test fun missingAndBlankKdfUseLegacyDefaultsAndAcceptUnpaddedMetadata() {
        for (kdf in listOf(null, "", " \t\n")) {
            val provider = Derivation()
            val strings = legacy.mapValues { it.value.trimEnd('=') }.toMutableMap()
            if (kdf != null) strings["auth_kdf"] = kdf
            val before = strings.toMap()
            val credentials = assertNotNull(VaultStoredPasswordCredentials(VaultPasswordCredentials(provider))
                .authenticate("password", strings, emptyMap()))
            try { assertEquals(16, credentials.keyBytes().size) } finally { credentials.destroy() }
            assertEquals("pbkdf2", provider.algorithm); assertEquals(listOf(30000), provider.parameters)
            assertContentEquals(ByteArray(8) { it.toByte() }, provider.saltCopy)
            assertEquals(before, strings); assertEquals(1, provider.calls)
        }
    }
    @Test fun argonDefaultsAndExplicitParametersBelongToCommonReader() {
        for (parameters in listOf(emptyMap(), mapOf("auth_memory_kib" to 32, "auth_iterations" to 1, "auth_parallelism" to 1))) {
            val provider = Derivation()
            val credentials = assertNotNull(VaultStoredPasswordCredentials(VaultPasswordCredentials(provider))
                .authenticate("password", argon, parameters))
            credentials.destroy()
            assertEquals("argon2id", provider.algorithm)
            assertEquals(if (parameters.isEmpty()) listOf(65536, 3, 4) else listOf(32, 1, 1), provider.parameters)
            assertEquals(1, provider.calls)
        }
    }
    @Test fun lineBreaksWrittenByAndroidsEncoderAreIgnored() {
        // android.util.Base64 ends a value with a newline, and wraps long ones, unless told not to.
        val wrapped = argon.mapValues { (name, value) ->
            if (name == "auth_kdf") value else value.chunked(20).joinToString("\r\n", postfix = "\n")
        }
        assertNotNull(VaultStoredPasswordCredentials(VaultPasswordCredentials(Derivation()))
            .authenticate("password", wrapped, emptyMap())).destroy()
    }
    @Test fun malformedOrMissingMetadataAndUnknownKdfNeverExecuteDerivation() {
        val cases = listOf(emptyMap(), legacy - "auth_salt", legacy - "auth_credentials",
            legacy + ("auth_salt" to ""), legacy + ("auth_credentials" to ""),
            legacy + ("auth_salt" to "A"), legacy + ("auth_salt" to "AA$="),
            legacy + ("auth_credentials" to "AQ==="), legacy + ("auth_kdf" to "unknown"))
        for (strings in cases) {
            val provider = Derivation()
            assertFailsWith<IllegalArgumentException> {
                VaultStoredPasswordCredentials(VaultPasswordCredentials(provider)).authenticate("password", strings, emptyMap())
            }
            assertEquals(0, provider.calls)
        }
    }
    @Test fun invalidExplicitParametersDoNotFallBackToDefaults() {
        for (parameters in listOf(mapOf("auth_iterations" to 0), mapOf("auth_iterations" to -1))) {
            val provider = Derivation()
            assertFailsWith<IllegalArgumentException> {
                VaultStoredPasswordCredentials(VaultPasswordCredentials(provider)).authenticate("password", legacy, parameters)
            }
            assertEquals(0, provider.calls)
        }
    }
    @Test fun wrongVerifierReturnsNullWithoutRetryAndUrlSafeAlphabetIsAccepted() {
        val provider = Derivation()
        assertNull(VaultStoredPasswordCredentials(VaultPasswordCredentials(provider)).authenticate("password",
            legacy + mapOf("auth_salt" to "__________8=", "auth_credentials" to "AAAAAAAAAAAAAAAAAAAAAA=="), emptyMap()))
        assertEquals(1, provider.calls)
        assertContentEquals(ByteArray(8) { -1 }, provider.saltCopy)
    }
}
