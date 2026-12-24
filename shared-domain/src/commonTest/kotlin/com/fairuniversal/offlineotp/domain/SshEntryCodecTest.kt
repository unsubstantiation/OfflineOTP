package com.fairuniversal.offlineotp.domain

import kotlin.test.*

class SshEntryCodecTest {
    private val material = CredentialMaterialCodec()
    private val codec = SshEntryCodec()
    private fun document(extra: Map<String, EntryValue> = emptyMap()): String {
        val bytes = material.sshEncode("public", "private")!!
        val secret = try { InterchangeEncoding.base32(bytes) } finally { bytes.fill(0) }
        return EntryArray(listOf(EntryObject(mapOf("type" to EntryText("SSH_KEY"), "label" to EntryText("key"),
            "secret" to EntryText(secret)) + extra))).json()
    }
    @Test fun aFullSizeFrameIsTheLimit() {
        val key = "x".repeat(CredentialMaterialCodec.MAX_SSH_KEY_BYTES)
        val frame = material.sshEncode(key, key)!!
        try {
            assertEquals(CredentialMaterialCodec.MAX_SSH_ENCODED_BYTES, frame.size)
            assertEquals(listOf(key, key), material.sshDecode(frame)!!.values)
            assertNull(material.sshDecode(frame + byteArrayOf(0)))
            // A prefixed frame is not a second format.
            assertNull(material.sshDecode("SSH1".encodeToByteArray() + frame))
        } finally { frame.fill(0) }
    }
    @Test fun framingPreservesDecodedTextAndBorrowedBytes() {
        val bytes = material.sshEncode("  ssh-ed25519 AAAA user@host\n", "\nPRIVATE\nKEY\n")!!
        val borrowed = bytes.copyOf()
        try {
            assertEquals(listOf("  ssh-ed25519 AAAA user@host\n", "\nPRIVATE\nKEY\n"), material.sshDecode(bytes)!!.values)
            assertContentEquals(borrowed, bytes)
            val padded = byteArrayOf(0, 0, 0, 3, 32, 65, 32, 0, 0, 0, 0)
            assertEquals(listOf(" A ", ""), material.sshDecode(padded)!!.values)
        } finally { bytes.fill(0); borrowed.fill(0) }
    }
    @Test fun keyStoragePreservesLineEndingsWhitespaceAndEmptyCompanionFields() {
        for ((publicKey, privateKey) in listOf(
            "ssh-ed25519 example public\n" to "-----BEGIN OPENSSH PRIVATE KEY-----\r\nbody\r\n-----END OPENSSH PRIVATE KEY-----\r\n",
            "" to " \tPRIVATE\nKEY\n ",
            "  PUBLIC\r\n " to "",
            "PUBLIC" to " \n\t"
        )) {
            val bytes = material.sshEncode(publicKey, privateKey)!!
            try { assertEquals(listOf(publicKey, privateKey), material.sshDecode(bytes)!!.values) }
            finally { bytes.fill(0) }
        }
        // Bounds apply to the verbatim text, not a smaller trimmed representation.
        assertNull(material.sshEncode("x".repeat(32768) + "\n", ""))
        assertNull(material.sshEncode("", " " + "x".repeat(32768)))
    }
    @Test fun invalidMaterialIsRefusedAndUtf8ByteBoundsAreEnforced() {
        assertNull(material.sshEncode(" \n", ""))
        assertNull(material.sshEncode("public\u0000", "private"))
        assertNull(material.sshEncode("", "\u0000"))
        assertNull(material.sshEncode("é".repeat(16385), ""))
        val edge = material.sshEncode("é".repeat(16384), "x".repeat(32768))!!
        try { assertNotNull(material.sshDecode(edge)); assertEquals(65544, edge.size) } finally { edge.fill(0) }
        // The per-key byte ceiling also applies to incoming frames, even when UTF-16 is shorter.
        val over = "é".repeat(16385).encodeToByteArray()
        val length = over.size
        val framed = byteArrayOf((length ushr 24).toByte(), (length ushr 16).toByte(), (length ushr 8).toByte(), length.toByte()) + over + byteArrayOf(0, 0, 0, 0)
        try { assertNull(material.sshDecode(framed)) } finally { over.fill(0); framed.fill(0) }
        for (bad in listOf(byteArrayOf(), byteArrayOf(0, 0, 0, 0, 0, 0, 0, 0),
            byteArrayOf(-1, -1, -1, -1, 0, 0, 0, 0), byteArrayOf(0, 0, 0, 1, -1, 0, 0, 0, 0),
            byteArrayOf(0, 0, 0, 1, 0, 0, 0, 0, 0), byteArrayOf(0, 0, 0, 1, 65, 0, 0, 0, 0, 1))) {
            assertNull(material.sshDecode(bad))
        }
    }
    @Test fun portInputIsAsciiOnlyBoundedAndHasAnUnsetValue() {
        for (text in listOf("", " \n")) assertEquals(0, codec.parsePort(text))
        assertEquals(22, codec.parsePort(" 00022 ")); assertEquals(65535, codec.parsePort("65535"))
        for (text in listOf("0", "65536", "-1", "+22", "２２", "2 2", "22.0", "99999999999999999999")) assertNull(codec.parsePort(text))
    }
    @Test fun connectionIdentityExcludesPasswordButPreservesUnsetVersusExplicitPort() {
        val target = document(mapOf("ssh_host" to EntryText(" host "), "ssh_username" to EntryText(" ops "), "ssh_password" to EntryText(" pass ")))
        val connection = codec.connection(target)!!
        assertEquals("ops@host", connection.summary)
        assertEquals(" pass ", connection.password); assertEquals(listOf("host", "0", "ops"), connection.identityKey)
        assertEquals(connection.identityKey, codec.identity(target))
        val explicit = codec.connection(document(mapOf("ssh_host" to EntryText("host"), "ssh_port" to EntryNumber("22"))))!!
        assertEquals("host", explicit.summary); assertEquals(listOf("host", "22", ""), explicit.identityKey)
        assertEquals("ops@host:2222", codec.connection(document(mapOf("ssh_host" to EntryText("host"), "ssh_username" to EntryText("ops"), "ssh_port" to EntryText("2222"))))!!.summary)
        assertNull(codec.connection(document())); assertEquals(emptyList(), codec.identity(document()))
        val passwordOnly = codec.connection(document(mapOf("ssh_password" to EntryText("secret"))))!!
        assertNull(passwordOnly.summary); assertEquals(listOf("", "0", ""), passwordOnly.identityKey)
        assertEquals("SshDestination(redacted)", passwordOnly.toString())
    }
    @Test fun aTypedDestinationIsTrimmedBoundedAndFreeOfControlCharacters() {
        assertNull(codec.destination("  ", 0, " ", "   "))
        val typed = codec.destination(" example.com\n", 22, "alice\r", "correct horse")!!
        assertEquals(listOf("example.com", "alice", "correct horse"), listOf(typed.host, typed.username, typed.password))
        assertEquals(255, codec.destination("h".repeat(255), 0, "u".repeat(128), "p".repeat(256))!!.host.length)
        for (refused in listOf<() -> Unit>({ codec.destination("exam ple.com", 0, "", "") }, { codec.destination("a\u00a0b", 0, "", "") },
            { codec.destination("h", 0, "al\tice", "") }, { codec.destination("h", 0, "u", "line\nbreak") },
            { codec.destination("h", -1, "", "") }, { codec.destination("h", 65536, "", "") },
            { codec.destination("h".repeat(256), 0, "", "") }, { codec.destination("h", 0, "u".repeat(129), "") },
            { codec.destination("h", 0, "", "p".repeat(257)) })) assertFailsWith<IllegalArgumentException> { refused() }
    }
    @Test fun documentLoadingRejectsInvalidTargetsRatherThanOnlyRejectingInTheForm() {
        for (fields in listOf(mapOf("ssh_host" to EntryText("bad host")), mapOf("ssh_username" to EntryText("bad\u007fuser")),
            mapOf("ssh_password" to EntryText("bad\u0000pass")), mapOf("ssh_host" to EntryText("x".repeat(256))),
            mapOf("ssh_username" to EntryText("x".repeat(129))), mapOf("ssh_password" to EntryText("x".repeat(257))),
            mapOf("ssh_host" to EntryNumber("42")), mapOf("ssh_port" to EntryNumber("0")),
            mapOf("ssh_port" to EntryNumber("65536")), mapOf("ssh_port" to EntryText("22.0")), mapOf("ssh_port" to EntryBoolean(true)))) {
            val text = document(fields)
            assertNull(EntryDocumentCodec().decode(text).document)
            assertNull(codec.connection(text)); assertNull(codec.identity(text)); assertNull(codec.keys(text))
        }
        assertNull(codec.keys("[]")); assertNull(codec.identity("[]")); assertNull(codec.keys("invalid"))
        val text = document(mapOf("ssh_port" to EntryText("0022")))
        val parsed = EntryDocumentCodec().decode(text).document!!
        try { assertTrue(parsed.entries.single().materialJson()!!.contains("\"ssh_port\":22")) }
        finally { parsed.destroy() }
        assertEquals(listOf("public", "private"), codec.keys(document())!!.values)
    }
    @Test fun sharedDraftBuildsCompleteSshEntryAndMetadataEditsStayLossless() {
        val fields = mapOf("issuer" to "Prod Bastion", "label" to "deploy", "publicKey" to " PUBLIC \n", "privateKey" to "PRIVATE",
            "sshHost" to " host ", "sshPort" to "2222", "sshUsername" to " deploy ", "sshPassword" to " secret ")
        val result = EntryDraftCodec().create("SSH_KEY", fields, "Server", true, 9007199254740993)
        assertNull(result.error)
        val json = result.json!!
        // Key text is stored verbatim; only the connection fields are trimmed.
        assertEquals(listOf(" PUBLIC \n", "PRIVATE"), codec.keys(json)!!.values)
        assertEquals("deploy@host:2222", codec.connection(json)!!.summary)
        val withExtension = json.replace("\"type\":\"SSH_KEY\"", "\"future\":{\"n\":9007199254740993},\"type\":\"SSH_KEY\"")
        val replacement = EntryDraftCodec().create("SSH_KEY", fields + ("privateKey" to "ROTATED"), "Default", false, 0).json!!
        val edited = EntryDraftCodec().preservingMetadata(withExtension, replacement, "Default", null, true)
        assertNull(edited.error)
        assertTrue(edited.json!!.contains("9007199254740993")); assertTrue(edited.json.contains("future"))
        assertEquals(listOf(" PUBLIC \n", "ROTATED"), codec.keys(edited.json)!!.values)
        for ((change, failure) in listOf(mapOf("sshPort" to "+22") to EntryDraftFailure.INVALID_SSH_PORT,
            mapOf("sshHost" to "bad host") to EntryDraftFailure.INVALID_SSH_CONNECTION,
            mapOf("publicKey" to "", "privateKey" to "") to EntryDraftFailure.SSH_KEY_REQUIRED)) {
            assertEquals(failure, EntryDraftCodec().create("SSH_KEY", fields + change, "Default", true, 0).error)
        }
    }
}
