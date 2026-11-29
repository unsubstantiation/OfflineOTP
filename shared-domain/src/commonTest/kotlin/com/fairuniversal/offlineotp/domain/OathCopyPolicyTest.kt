package com.fairuniversal.offlineotp.domain

import kotlin.test.*

class OathCopyPolicyTest {
    private val policy = OathCopyPolicy()
    // Contract vectors from desktop/src/test/resources/golden/hardware-oath-copy.json.
    @Test fun namingAndParameterContract() {
        assertEquals("Issuer:alice", policy.names("TOTP", 6, 30L, 0L, "Issuer", "alice")?.identifier, "default")
        assertEquals("60/Issuer:alice", policy.names("TOTP", 6, 60L, 0L, "Issuer", "alice")?.identifier, "nondefault period")
        assertEquals("30/60/Issuer:alice", policy.names("TOTP", 6, 30L, 0L, "60/Issuer", "alice")?.identifier, "leading period issuer")
        assertEquals("30/60/alice", policy.names("TOTP", 6, 30L, 0L, "", "60/alice")?.identifier, "leading period account")
        assertEquals("60/alice", policy.names("HOTP", 6, 30L, 0L, "", "60/alice")?.identifier, "hotp leading slash")
        assertEquals(null, policy.names("TOTP", 6, 30L, 0L, "A:B", "alice")?.identifier, "issuer colon ambiguous")
        assertEquals(null, policy.names("TOTP", 6, 30L, 0L, "", "a:b")?.identifier, "account colon without issuer")
        assertEquals("Issuer:a:b", policy.names("TOTP", 6, 30L, 0L, "Issuer", "a:b")?.identifier, "account colon with issuer")
        assertEquals(null, policy.names("TOTP", 6, 30L, 0L, "Issuer", "")?.identifier, "empty account")
        assertEquals(null, policy.names("TOTP", 6, 30L, 0L, "Issuer", "alice\n")?.identifier, "control character")
        assertEquals(null, policy.names("TOTP", 6, 30L, 0L, "Issuer", "a\u200bb")?.identifier, "unicode format")
        assertEquals(null, policy.names("TOTP", 6, 30L, 0L, "Issuer", "a\u2028b")?.identifier, "unicode line separator")
        assertEquals("i:xxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxx", policy.names("TOTP", 6, 30L, 0L, "i", "xxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxx")?.identifier, "id 64 bytes")
        assertEquals(null, policy.names("TOTP", 6, 30L, 0L, "i", "xxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxx")?.identifier, "id 65 bytes")
        assertEquals("i:\u00e9\u00e9\u00e9\u00e9\u00e9\u00e9\u00e9\u00e9\u00e9\u00e9\u00e9\u00e9\u00e9\u00e9\u00e9\u00e9\u00e9\u00e9\u00e9\u00e9\u00e9\u00e9\u00e9\u00e9\u00e9\u00e9\u00e9\u00e9\u00e9\u00e9\u00e9", policy.names("TOTP", 6, 30L, 0L, "i", "\u00e9\u00e9\u00e9\u00e9\u00e9\u00e9\u00e9\u00e9\u00e9\u00e9\u00e9\u00e9\u00e9\u00e9\u00e9\u00e9\u00e9\u00e9\u00e9\u00e9\u00e9\u00e9\u00e9\u00e9\u00e9\u00e9\u00e9\u00e9\u00e9\u00e9\u00e9")?.identifier, "utf8 boundary")
        assertEquals(null, policy.names("TOTP", 6, 30L, 0L, "i", "\u00e9\u00e9\u00e9\u00e9\u00e9\u00e9\u00e9\u00e9\u00e9\u00e9\u00e9\u00e9\u00e9\u00e9\u00e9\u00e9\u00e9\u00e9\u00e9\u00e9\u00e9\u00e9\u00e9\u00e9\u00e9\u00e9\u00e9\u00e9\u00e9\u00e9\u00e9\u00e9")?.identifier, "utf8 exceeds boundary")
        assertEquals(null, policy.names("TOTP", 5, 30L, 0L, "Issuer", "alice")?.identifier, "unsupported digits five")
        assertEquals(null, policy.names("TOTP", 9, 30L, 0L, "Issuer", "alice")?.identifier, "unsupported digits nine")
        assertEquals("Issuer:alice", policy.names("HOTP", 6, 30L, 2147483647L, "Issuer", "alice")?.identifier, "hotp counter max")
        assertEquals(null, policy.names("HOTP", 6, 30L, 2147483648L, "Issuer", "alice")?.identifier, "hotp counter exceeds native parity")
    }
    @Test fun onlyTotpAndHotpAreEligible() {
        for (kind in listOf("NOTE", "PASSWORD", "EMAIL", "STEAM", "MOTP", "SSH_KEY", "PASSWORD_ARCHIVE", "", "totp")) {
            assertNull(policy.names(kind, 6, 30, 0, "", "alice"))
        }
    }
    @Test fun exactCounterAndPeriodBoundsAndSdkArguments() {
        assertNotNull(policy.names("HOTP", 8, 86400, Int.MAX_VALUE.toLong(), "", "alice"))
        for (counter in listOf(-1L, Int.MAX_VALUE.toLong() + 1, Long.MAX_VALUE)) {
            assertNull(policy.names("HOTP", 6, 30, counter, "", "alice"))
        }
        for (kind in listOf("HOTP", "TOTP")) {
            for (period in listOf(0L, -1L, 86401L, Long.MAX_VALUE)) {
                assertNull(policy.names(kind, 6, period, 0, "", "alice"))
            }
            for (digits in listOf(0, 5, 9, Int.MAX_VALUE)) {
                assertNull(policy.names(kind, digits, 30, 0, "", "alice"))
            }
        }
        val names = policy.names("TOTP", 6, 30, 0, "60/example", "alice")!!
        assertEquals("30/60/example", names.issuer, "escaped SDK issuer")
        assertEquals("alice", names.account, "SDK account")
        assertEquals("30/60/example:alice", names.identifier, "expected SDK template ID")
        assertNotNull(policy.names("TOTP", 6, 30, Long.MAX_VALUE, "", "alice"))
        assertNull(policy.names("HOTP", 6, 30, 0, "", "a\u202eb"))
    }
}
