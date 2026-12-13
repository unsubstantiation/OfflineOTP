package com.fairuniversal.offlineotp.domain

import kotlin.test.*

class BrowserPasswordPolicyTest {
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
            codec.create(issuer, url, "", password, note, emptyList(), "Default", 42)
        assertEquals(PasswordEntryFailure.EMPTY_PASSWORD, create(password = "").error)
        assertEquals(PasswordEntryFailure.MISSING_IDENTITY, create(issuer = " ", url = " ").error)
        assertNull(create(note = "x".repeat(65537)).json)
        assertNull(create(password = "a\u0000b").json)
        assertNull(create(issuer = "x".repeat(1025)).json)
        assertNull(create().error)
    }
}
