package com.fairuniversal.offlineotp.domain

import kotlin.test.*

class OathRenamePolicyTest {
    private val policy = OathRenamePolicy()
    // Naming contract vectors from desktop/src/test/resources/golden/hardware-oath-rename.json.
    @Test fun namingContract() {
        assertEquals("alice", policy.names(false, 30L, "", "alice")?.identifier, "simple")
        assertEquals("example:alice", policy.names(false, 30L, "example", "alice")?.identifier, "issuer")
        assertEquals("60/example:alice", policy.names(false, 60L, "example", "alice")?.identifier, "nondefault")
        assertEquals("example:alice", policy.names(true, 0L, "example", "alice")?.identifier, "hotp-keeps-counter")
        assertEquals("30/60/alice", policy.names(false, 30L, "", "60/alice")?.identifier, "literal-period-account")
        assertEquals("30/60/example:alice", policy.names(false, 30L, "60/example", "alice")?.identifier, "literal-period-issuer")
        assertEquals("60/alice", policy.names(true, 0L, "", "60/alice")?.identifier, "hotp-literal")
        assertEquals("example:a:b", policy.names(false, 30L, "example", "a:b")?.identifier, "account-colon-with-issuer")
        assertEquals(null, policy.names(false, 30L, "", "a:b")?.identifier, "ambiguous-colon")
        assertEquals(null, policy.names(false, 30L, "a:b", "alice")?.identifier, "issuer-colon")
        assertEquals(null, policy.names(false, 30L, "", "")?.identifier, "empty-account")
        assertEquals("aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa", policy.names(false, 30L, "", "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa")?.identifier, "exact-ascii-limit")
        assertEquals(null, policy.names(false, 30L, "", "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa")?.identifier, "ascii-overflow")
        assertEquals("\u00e9\u00e9\u00e9\u00e9\u00e9\u00e9\u00e9\u00e9\u00e9\u00e9\u00e9\u00e9\u00e9\u00e9\u00e9\u00e9\u00e9\u00e9\u00e9\u00e9\u00e9\u00e9\u00e9\u00e9\u00e9\u00e9\u00e9\u00e9\u00e9\u00e9\u00e9\u00e9", policy.names(false, 30L, "", "\u00e9\u00e9\u00e9\u00e9\u00e9\u00e9\u00e9\u00e9\u00e9\u00e9\u00e9\u00e9\u00e9\u00e9\u00e9\u00e9\u00e9\u00e9\u00e9\u00e9\u00e9\u00e9\u00e9\u00e9\u00e9\u00e9\u00e9\u00e9\u00e9\u00e9\u00e9\u00e9")?.identifier, "utf8-exact")
        assertEquals(null, policy.names(false, 30L, "", "\u00e9\u00e9\u00e9\u00e9\u00e9\u00e9\u00e9\u00e9\u00e9\u00e9\u00e9\u00e9\u00e9\u00e9\u00e9\u00e9\u00e9\u00e9\u00e9\u00e9\u00e9\u00e9\u00e9\u00e9\u00e9\u00e9\u00e9\u00e9\u00e9\u00e9\u00e9\u00e9\u00e9")?.identifier, "utf8-overflow")
        assertEquals(null, policy.names(false, 60L, "", "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa")?.identifier, "prefix-overflow")
        assertEquals(null, policy.names(false, 0L, "", "alice")?.identifier, "invalid-period")
        assertEquals(null, policy.names(false, 30L, "", "a\u202eb")?.identifier, "directional")
        assertEquals(null, policy.names(false, 30L, "", "a\u2028b")?.identifier, "line-separator")
        assertEquals(null, policy.names(false, 30L, "a\u0000b", "alice")?.identifier, "control")
    }
    @Test fun sdkArgumentsAndOldIdentifierRemainDistinct() {
        val account = policy.names(false, 30, "", "60/alice")!!
        assertEquals("30/60/alice", account.account, "escaped SDK account")
        assertNull(account.issuer)
        val issuer = policy.names(false, 30, "60/example", "alice")!!
        assertEquals("30/60/example", issuer.issuer, "escaped SDK issuer")
        assertEquals("alice", issuer.account, "unchanged SDK account")
        assertEquals("alice", policy.sdkIdentifier(false, 30, null, "alice"), "old canonical ID")
        assertTrue("30/alice" != policy.sdkIdentifier(false, 30, null, "alice"))
        assertEquals("60/example:alice", policy.sdkIdentifier(false, 60, "example", "alice"), "old nondefault ID")
    }
    @Test fun unicodeAndBoundarySafety() {
        for (bad in listOf("\u007f", "\u0085", "\u2029", "\u200d", "\udb40\udc01", "\ud834\udd73", "\ud800", "\udc00")) {
            assertNull(policy.names(false, 30, "", "a${bad}b"))
            assertNull(policy.names(false, 30, "a${bad}b", "alice"))
        }
        assertNotNull(policy.names(false, 30, "", "\ud83d\ude00".repeat(16)))
        assertNull(policy.names(false, 30, "", "\ud83d\ude00".repeat(17)))
        assertNull(policy.names(false, Long.MAX_VALUE, "", "alice"))
        assertNotNull(policy.names(false, 86400, "", "alice"))
        assertNotNull(policy.names(true, 0, "", "60/alice"))
    }
}
