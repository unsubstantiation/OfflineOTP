package com.fairuniversal.offlineotp.domain

import kotlin.test.*

class VaultPasswordSettingsTest {
    private val settings = VaultPasswordSettings()
    private val salt = mapOf("auth_salt" to "AAECAwQFBgcICQoLDA0ODw==")
    private fun hex(value: String) = value.chunked(2).map { it.toInt(16).toByte() }.toByteArray()

    @Test fun absentKdfBuildsExactLegacyDescriptorWithoutVerifier() {
        val before = salt.toMap()
        val bytes = settings.descriptor(salt, emptyMap())
        assertContentEquals(hex("4f5450564c540d0a01010200000000000000753000000000000102030405060708090a0b0c0d0e0f"), bytes)
        assertEquals(before, salt)
        assertEquals(ProtocolKdf.PBKDF2_SHA1, assertNotNull(VaultProtocol().vaultDescriptor(bytes).header).kdf)
    }
    @Test fun normalizedArgonUsesExistingWriterDefaultsAndIndependentCopies() {
        val strings = salt + ("auth_kdf" to " ARGON2ID \n")
        val bytes = settings.descriptor(strings, emptyMap())
        assertContentEquals(hex("4f5450564c540d0a01010100000100000000000300000004000102030405060708090a0b0c0d0e0f"), bytes)
        bytes.fill(0)
        assertEquals(40, settings.descriptor(strings, emptyMap()).size)
        assertEquals(79, settings.descriptor(strings, emptyMap())[0].toInt())
    }
    @Test fun explicitValuesAreAuthoritativeAndLegacyIgnoresArgonFields() {
        val argon = assertNotNull(VaultProtocol().vaultDescriptor(settings.descriptor(salt + ("auth_kdf" to "argon2id"),
            mapOf("auth_memory_kib" to 32, "auth_iterations" to 2, "auth_parallelism" to 1))).header)
        assertEquals(32, argon.memoryKiB); assertEquals(2, argon.iterations); assertEquals(1, argon.parallelism)
        val legacy = assertNotNull(VaultProtocol().vaultDescriptor(settings.descriptor(salt,
            mapOf("auth_memory_kib" to -1, "auth_iterations" to 4096, "auth_parallelism" to -1))).header)
        assertEquals(0, legacy.memoryKiB); assertEquals(4096, legacy.iterations); assertEquals(0, legacy.parallelism)
    }
    @Test fun invalidMetadataAndParametersCannotBecomeDescriptors() {
        for (strings in listOf(emptyMap(), salt + ("auth_kdf" to "unknown"), salt + ("auth_salt" to "invalid!"),
            salt + ("auth_salt" to "AAECAwQFBgc="), salt + ("auth_salt" to ""))) {
            assertFailsWith<IllegalArgumentException> { settings.descriptor(strings, emptyMap()) }
        }
        for (integers in listOf(mapOf("auth_iterations" to 0), mapOf("auth_iterations" to 20000001))) {
            assertFailsWith<IllegalArgumentException> { settings.descriptor(salt, integers) }
        }
        assertFailsWith<IllegalArgumentException> {
            settings.descriptor(salt + ("auth_kdf" to "argon2id"), mapOf("auth_memory_kib" to 1))
        }
    }
    @Test fun sidecarVerifierIsNotNeededOrTrustedForHeaderConstruction() {
        assertContentEquals(settings.descriptor(salt, emptyMap()),
            settings.descriptor(salt + ("auth_credentials" to "malformed verifier"), emptyMap()))
        assertEquals("VaultPasswordSettings(redacted)", settings.toString())
    }
}
