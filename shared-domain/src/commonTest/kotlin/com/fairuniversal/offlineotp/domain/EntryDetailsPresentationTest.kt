package com.fairuniversal.offlineotp.domain

import kotlin.test.*

class EntryDetailsPresentationTest {
    @Test fun metadataUsesOneOrderAndNeverNeedsPrivateMaterial() {
        val rows = EntryDetailsPresentation.metadata("SSH_KEY", "server", "deploy", "SHA1", 6, 0, 30,
            "ssh-ed25519 public-data", true, "server.example", 2222, "user")
        assertEquals(listOf("Type", "Issuer", "Account", "Host", "Port", "Username", "Key type", "Public key", "Private key"), rows.map { it.label })
        assertEquals("Keys", rows.first().value)
        assertEquals("Stored", rows.last().value)
        assertEquals("EntryDetailLine(redacted)", rows.last().toString())
        val motp = EntryDetailsPresentation.metadata("MOTP", "", "name", "SHA1", 6, 0, 30)
        assertEquals("10s", motp.last().value)
        assertFalse(motp.any { it.label == "Algorithm" })
    }
    @Test fun currentSessionCredentialsExpandWithoutTrustOrPresetRows() {
        val session = """{"protocol":"sftp","host":"example","port":22,"key_passphrase":"key-pass","hostkey":"trust","preset":"preset","proxy_host":"proxy","proxy_password":"proxy-pass","tunnel_passphrase":"jump-pass","tunnel":{"enabled":true,"host":"jump","password":"jump-secret"}}"""
        val rows = EntryDetailsPresentation.passwords(listOf("url", "password", "sshboss_session_json"),
            listOf("sftp://example", "login", session))
        assertTrue(rows.any { it.label == "Key passphrase" && it.value == "key-pass" })
        assertTrue(rows.any { it.label == "Jump-host key passphrase" && it.value == "jump-pass" })
        assertTrue(rows.any { it.label == "Proxy password" && it.value == "proxy-pass" })
        assertFalse(rows.any { it.value == "trust" || it.value == "preset" })
        assertFalse(rows.any { it.label == "sshboss_session_json" })
    }
    @Test fun ordinaryAndMalformedSessionColumnsRemainReadableWithoutPartialParsing() {
        assertEquals("custom: value", EntryDetailsPresentation.format(EntryDetailsPresentation.passwords(listOf("custom"), listOf("value"))))
        val malformed = EntryDetailsPresentation.passwords(listOf("sshboss_session_json"), listOf("invalid"))
        assertEquals("invalid", malformed.single().value)
        assertFails { EntryDetailsPresentation.passwords(listOf("a"), emptyList()) }
    }
    @Test fun emailChoicesKeepIdentityIndicesWhenEarlierPasswordsAreMissing() {
        assertEquals(listOf(-1, 1, 3), EmailCopyPolicy.selectors(true, listOf(false, true, false, true)))
        assertEquals(emptyList(), EmailCopyPolicy.selectors(false, emptyList()))
        assertEquals("Outgoing #2 password", EmailCopyPolicy.label(1, 4))
        assertEquals("Outgoing password", EmailCopyPolicy.label(0, 1))
    }
}
