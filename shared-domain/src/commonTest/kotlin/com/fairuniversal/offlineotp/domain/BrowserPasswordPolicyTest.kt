package com.fairuniversal.offlineotp.domain

import kotlin.test.*

class BrowserPasswordPolicyTest {
    @Test fun canonicalGroupingPreservesDialectOrderAndVaultIndices() {
        val plan = BrowserCsvPolicy().canonicalGroups(listOf(
            "SAFARI", "FOREIGN", "CHROME", "ARCHIVE", "NOT_PASSWORD", "FIREFOX", "CHROME", "UNKNOWN"
        ))
        assertEquals(listOf("CHROME", "FIREFOX", "SAFARI"), plan.groups.map { it.dialect })
        assertEquals(listOf(listOf(2, 6), listOf(5), listOf(0)), plan.groups.map { it.indices })
        assertEquals(1, plan.foreignPasswords)
        assertEquals(1, plan.archives)
        assertTrue(BrowserCsvPolicy().canonicalGroups(listOf("FOREIGN", "ARCHIVE")).groups.isEmpty())
    }

    // Shared naming/admission vectors: desktop/src/test/resources/golden/password-edit-contract.json.
    @Test fun commonEditContract() {
        val policy = BrowserCsvPolicy()
        assertEquals(true, policy.commonEdit(listOf("url", "username", "password")), "canonical")
        assertEquals(true, policy.commonEdit(listOf("url", "username", "password", "notes", "guid", "sshboss_session_json")), "extensions")
        assertEquals(true, policy.commonEdit(listOf("URL", "Username", "Password")), "case insensitive")
        assertEquals(false, policy.commonEdit(listOf("url", "password")), "missing username")
        assertEquals(false, policy.commonEdit(listOf("url", "username", "password", "host")), "conflicting host")
        assertEquals(false, policy.commonEdit(listOf("origin", "user", "pass")), "legacy aliases")
    }
    @Test fun createRejectsEmptyPasswordMissingIdentityNulAndOversizeFields() {
        val codec = PasswordEntryCodec()
        fun create(issuer: String = "Site", url: String = "url", password: String = "secret", note: String = "") =
            codec.create(issuer, url, "", password, note, "Default", 42)
        assertEquals(PasswordEntryFailure.EMPTY_PASSWORD, create(password = "").error)
        assertEquals(PasswordEntryFailure.MISSING_IDENTITY, create(issuer = " ", url = " ").error)
        assertNull(create(note = "x".repeat(65537)).json)
        assertNull(create(password = "a\u0000b").json)
        assertNull(create(issuer = "x".repeat(1025)).json)
        assertNull(create().error)
    }
}
