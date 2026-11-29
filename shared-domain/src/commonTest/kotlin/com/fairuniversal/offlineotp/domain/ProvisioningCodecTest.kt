package com.fairuniversal.offlineotp.domain

import kotlin.test.*

/** Portable replacements for the retired Swift URI parser/serializer tests. */
class ProvisioningCodecTest {
    private val seed = "JBSWY3DPEHPK3PXP"
    private fun success(text: String, block: (PortableOtp) -> Unit) {
        val result = ProvisioningCodec.parse(text)
        assertTrue(result is ProvisioningResult.Success)
        try { block(result.value) } finally { result.value.destroy() }
    }
    private fun error(text: String?, expected: ProvisioningError) {
        val result = ProvisioningCodec.parse(text)
        assertTrue(result is ProvisioningResult.Failure)
        assertEquals(expected, result.error)
    }
    @Test fun metadataDecodingAndUnknownParametersRemainCompatible() {
        success("otpauth://totp/Example:alice%40example.test?secret=$seed&issuer=Example&tags=work&tags=personal&image=ignored") {
            assertEquals("alice@example.test", it.label)
            assertEquals("Example", it.issuer)
            assertEquals(listOf("work", "personal"), it.tags)
            assertEquals(30, it.period)
            assertEquals(6, it.digits)
        }
        success("otpauth://totp/a+b?secret=$seed&issuer=Acme+Inc") {
            assertEquals("a+b", it.label)
            assertEquals("Acme Inc", it.issuer)
        }
        success("otpauth://TOTP/a b?secret=$seed") { assertEquals("a b", it.label) }
        success("otpauth://steam/Steam:player?secret=$seed&issuer=Steam") { assertEquals(5, it.digits); assertEquals("player", it.label) }
        success("otpauth://steam/Steam:player?secret=$seed") { assertEquals("Steam:player", it.label) }
        success("otpauth://motp/x?secret=4c6f72656d697073756d") {
            val bytes = it.secretBytesSnapshot()
            try { assertEquals("4c6f72656d697073756d", bytes.decodeToString()) } finally { bytes.fill(0) }
        }
    }
    @Test fun malformedInputsReportClosedErrorCodes() {
        for (text in listOf(null, "", "https://example.test", "otpauth:/totp/x?secret=$seed", "OTPAUTH://totp/x?secret=$seed",
            "otpauth://totp/x?", "otpauth://totp/x?secret=$seed#fragment", "otpauth://totp/a%zz?secret=$seed", "otpauth://totp/a%C3?secret=$seed")) error(text, ProvisioningError.INVALID_URI)
        error("otpauth://yandex/x?secret=$seed", ProvisioningError.UNSUPPORTED_TYPE)
        error("otpauth://totp/x", ProvisioningError.MISSING_SECRET)
        error("otpauth://hotp/x?secret=$seed", ProvisioningError.MISSING_COUNTER)
        for (secret in listOf("not-base32!", "JBSWY3DPEHPK3PX")) error("otpauth://totp/x?secret=$secret", ProvisioningError.INVALID_SECRET)
        for (secret in listOf("abc", seed)) error("otpauth://motp/x?secret=$secret", ProvisioningError.INVALID_SECRET)
        error("otpauth://totp/x?secret=$seed&secret=$seed", ProvisioningError.DUPLICATE_PARAMETER)
        error("otpauth://totp/x?secret=$seed&period=30&period=60", ProvisioningError.DUPLICATE_PARAMETER)
        for (parameter in listOf("period=0", "period=86401", "digits=0")) error("otpauth://totp/x?secret=$seed&$parameter", ProvisioningError.INVALID_PARAMETERS)
        for (counter in listOf("-1", Long.MAX_VALUE.toString())) error("otpauth://hotp/x?secret=$seed&counter=$counter", ProvisioningError.INVALID_PARAMETERS)
        error("otpauth://hotp/x?secret=$seed&counter=99999999999999999999", ProvisioningError.INVALID_NUMBER)
        error("otpauth://totp/x?secret=$seed&period=thirty", ProvisioningError.INVALID_NUMBER)
        error("otpauth://totp/x?secret=$seed&algorithm=MD5", ProvisioningError.INVALID_ALGORITHM)
        error("otpauth://steam/x?secret=$seed&digits=6", ProvisioningError.INVALID_PARAMETERS)
        error("otpauth://totp/" + "x".repeat(16384), ProvisioningError.INPUT_TOO_LONG)
        error("otpauth://totp/x?secret=$seed&" + (0..32).joinToString("&") { "tags=t$it" }, ProvisioningError.TOO_MANY_TAGS)
    }
    @Test fun serializerPreservesFieldOrderEscapingAndAllOtpKinds() {
        val links = listOf("otpauth://totp/Example:alice%40example.test?secret=$seed&issuer=Example&tags=work",
            "otpauth://totp/a+b?secret=$seed&issuer=Acme+Inc", "otpauth://totp/x?secret=$seed&period=60&digits=8&algorithm=SHA512",
            "otpauth://hotp/Acme:seed?secret=$seed&issuer=Acme&counter=3&digits=8&algorithm=SHA256",
            "otpauth://steam/z?secret=$seed", "otpauth://motp/w?secret=4c6f72656d697073756d")
        for (link in links) success(link) { first ->
            val bytes = first.secretBytesSnapshot()
            val encoded = try { ProvisioningCodec.encode(first.kind.name, bytes, first.period, first.digits, first.counter,
                first.issuer, first.label, first.algorithm.name, first.tags)!! } finally { bytes.fill(0) }
            success(encoded) { second ->
                assertEquals(first.kind, second.kind); assertEquals(first.issuer, second.issuer); assertEquals(first.label, second.label)
                assertEquals(first.period, second.period); assertEquals(first.counter, second.counter); assertEquals(first.digits, second.digits)
                assertEquals(first.algorithm, second.algorithm); assertEquals(first.tags, second.tags)
            }
            if (first.label == "alice@example.test") assertEquals("otpauth://totp/alice%40example.test?secret=$seed&issuer=Example&tags=work", encoded)
            if (first.label == "a+b") assertEquals("otpauth://totp/a%2Bb?secret=$seed&issuer=Acme%20Inc", encoded)
        }
        assertNull(ProvisioningCodec.encode("NOTE", byteArrayOf(1), 30, 6, 0, "", "", "SHA1", emptyList()))
    }
}
