package com.fairuniversal.offlineotp.domain

import kotlin.test.*

class LinScpInterchangeCodecTest {
    private val codec = LinScpInterchangeCodec()
    private class NoCrypto : LinScpCrypto {
        override fun derive(password: String, salt: ByteArray): ByteArray = error("Unexpected crypto")
        override fun open(key: ByteArray, nonce: ByteArray, ciphertext: ByteArray, aad: ByteArray): ByteArray = error("Unexpected crypto")
        override fun seal(key: ByteArray, nonce: ByteArray, plaintext: ByteArray, aad: ByteArray): ByteArray = error("Unexpected crypto")
        override fun hmac(key: ByteArray, data: ByteArray): ByteArray = error("Unexpected crypto")
    }
    private fun imported(text: String): String {
        val result = LinScpTransport(NoCrypto()).importFile(text.encodeToByteArray(), null, null)
        assertNull(result.error); return result.json!!
    }
    private fun fields(document: String): Map<String, String> {
        val record = (EntryJsonText.parse(document) as EntryArray).values.first() as EntryObject
        val bytes = InterchangeEncoding.unbase32((record["secret"] as EntryText).value)
        val decoded = try { CredentialMaterialCodec().passwordDecode(bytes)!! } finally { bytes.fill(0) }
        return decoded.names.zip(decoded.values).toMap()
    }
    @Test fun iniPreservesCredentialsMetadataEmbeddedMaterialUnknownFieldsAndExactIntegers() {
        val ini = """
            [Prod]
            protocol=webdavs
            host=2001:db8::1
            username=alice
            password=login
            private_key=/keys/main
            local_directory=/local
            remote_directory=/remote
            last_used=9007199254740993
            proxy_password=proxy
            key_password=key-passphrase
            tunnel=yes
            tunnel_host=jump
            tunnel_username=ops
            tunnel_password=jump-secret
            tunnel_private_key=/keys/jump
            tunnel_passphrase=jump-phrase
            tunnel_port=2222
            s3_access_key=ACCESS
            s3_secret_key=SECRET
            tls_certificate_blob_b64=CERTIFICATE
            tls_private_key_blob_b64=PRIVATE
            future_setting=opaque\nline
        """.trimIndent()
        val doc = imported(ini)
        val material = fields(doc)
        assertEquals("webdavs://[2001:db8::1]:443", material["url"])
        assertEquals("alice", material["username"]); assertEquals("login", material["password"])
        val site = EntryJsonText.parse(material.getValue(LinScpInterchangeCodec.SESSION)) as EntryObject
        assertEquals("9007199254740993", site["last_used"]!!.json())
        assertEquals("\"/keys/main\"", site["private_key"]!!.json()); assertEquals("\"/local\"", site["local_directory"]!!.json())
        assertEquals("\"key-passphrase\"", site["key_password"]!!.json()); assertEquals("\"proxy\"", site["proxy_password"]!!.json())
        val tunnel = site["tunnel"] as EntryObject
        assertEquals("\"jump-secret\"", tunnel["password"]!!.json()); assertEquals("\"/keys/jump\"", tunnel["private_key"]!!.json())
        val extra = site["extra_fields"] as EntryObject
        assertEquals("\"CERTIFICATE\"", extra["tls_certificate_blob_b64"]!!.json()); assertEquals("\"PRIVATE\"", extra["tls_private_key_blob_b64"]!!.json())
        assertEquals("\"opaque\\nline\"", extra["future_setting"]!!.json())
        val exported = codec.exportPlain(doc)!!
        try { assertEquals(material, fields(imported(exported.decodeToString()))) } finally { exported.fill(0) }
    }
    @Test fun protocolsDefaultsDuplicateSectionsEscapesAndS3CredentialsMatchTheSupportedContract() {
        val doc = imported("[First]\nhost=old\n[Second]\nprotocol=s3\ns3_access_key=access\ns3_secret_key=secret\n[First]\nprotocol=rdps\nhost=new\n")
        val rows = (EntryJsonText.parse(doc) as EntryArray).values
        assertEquals(listOf("First", "Second"), rows.map { ((it as EntryObject)["label"] as EntryText).value })
        assertEquals("rdp://new:3389", fields(doc)["url"])
        val second = "[" + rows[1].json() + "]"
        assertEquals("access", fields(second)["username"]); assertEquals("secret", fields(second)["password"])
        assertEquals("linscp://saved-session", fields(second)["url"])
        assertEquals("sftp://number:22", fields(imported("[123]\nhost=number\n"))["url"])
        assertEquals("sftp://quoted:22", fields(imported("[\"name\"]\nhost=quoted\n"))["url"])
    }
    @Test fun plainDocumentEnrichesKeysFromMainAndTunnelLinksAndPreservesOpaqueExtensions() {
        val key = (EntryJsonText.parse(LinScpVectors.bytes(LinScpVectors.plain).decodeToString()) as EntryArray).values.single() as EntryObject
        val site = """{"host":"main","port":2222,"username":"user","tunnel":{"host":"jump","port":2200,"username":"ops","password":"jump-pass"},"tls":{"blob":"CERT"},"future":9007199254740993}"""
        val bytes = CredentialMaterialCodec().passwordEncode(listOf("url", "username", "password", LinScpInterchangeCodec.SESSION, LinScpInterchangeCodec.KEY_LABEL, LinScpInterchangeCodec.TUNNEL_LABEL, "future_column"),
            listOf("sftp://main:2222", "user", "login", site, "key", "jump-key", "opaque"))!!
        val login = EntryObject(mapOf("type" to EntryText("PASSWORD"), "label" to EntryText("session"), "secret" to EntryText(InterchangeEncoding.base32(bytes)), "extension" to EntryNumber("9007199254740995")))
        bytes.fill(0)
        val jump = EntryObject(key.fields + ("label" to EntryText("jump-key")))
        val doc = codec.importDocument(EntryArray(listOf(key, login, jump)).json())
        val rows = (EntryJsonText.parse(doc) as EntryArray).values.map { it as EntryObject }
        assertEquals("\"main\"", rows[0]["ssh_host"]!!.json()); assertEquals("\"login\"", rows[0]["ssh_password"]!!.json())
        assertEquals("\"jump\"", rows[2]["ssh_host"]!!.json()); assertEquals("\"jump-pass\"", rows[2]["ssh_password"]!!.json())
        assertEquals("{\"n\":9007199254740993}", rows[0]["future"]!!.json())
        val exported = codec.exportPlain(doc)!!
        try {
            val roundtrip = (EntryJsonText.parse(imported(exported.decodeToString())) as EntryArray).values
            assertEquals("9007199254740995", (roundtrip[1] as EntryObject)["extension"]!!.json())
            assertEquals(site, fields("[" + roundtrip[1].json() + "]")[LinScpInterchangeCodec.SESSION])
            assertEquals("opaque", fields("[" + roundtrip[1].json() + "]")["future_column"])
        } finally { exported.fill(0) }
    }
    @Test fun duplicateLinksKeepFirstMainAndTunnelTargetsInDocumentOrder() {
        val key = (EntryJsonText.parse(LinScpVectors.bytes(LinScpVectors.plain).decodeToString()) as EntryArray).values.single() as EntryObject
        fun login(host: String, mainLabel: String, tunnelLabel: String): EntryObject {
            val site = """{"host":"$host","port":2222,"tunnel":{"host":"$host-jump","port":2200,"username":"ops","password":"$host-tunnel-secret"}}"""
            val material = checkNotNull(CredentialMaterialCodec().passwordEncode(
                listOf("url", "username", "password", LinScpInterchangeCodec.SESSION, LinScpInterchangeCodec.KEY_LABEL, LinScpInterchangeCodec.TUNNEL_LABEL),
                listOf("sftp://$host:2222", "$host-user", "$host-secret", site, mainLabel, tunnelLabel)))
            return try {
                EntryObject(mapOf("type" to EntryText("PASSWORD"), "label" to EntryText(host), "secret" to EntryText(InterchangeEncoding.base32(material))))
            } finally { material.fill(0) }
        }
        val jumpKey = EntryObject(key.fields + ("label" to EntryText("jump-key")))
        val rows = (EntryJsonText.parse(codec.importDocument(EntryArray(listOf(
            key, jumpKey, login("first", "key", "jump-key"), login("second", "key", "jump-key")
        )).json())) as EntryArray).values.map { it as EntryObject }
        assertEquals("\"first\"", rows[0]["ssh_host"]!!.json())
        assertEquals("\"first-user\"", rows[0]["ssh_username"]!!.json())
        assertEquals("\"first-secret\"", rows[0]["ssh_password"]!!.json())
        assertEquals("\"first-jump\"", rows[1]["ssh_host"]!!.json())
        assertEquals("\"first-tunnel-secret\"", rows[1]["ssh_password"]!!.json())
        // Within a single session, the main target is encountered before the tunnel target.
        val shared = (EntryJsonText.parse(codec.importDocument(EntryArray(listOf(
            key, login("main", "key", "key")
        )).json())) as EntryArray).values.first() as EntryObject
        assertEquals("\"main\"", shared["ssh_host"]!!.json())
    }
    @Test fun selectionFilteringAndLabelDeduplicationDoNotRewriteLinkedNames() {
        val raw = LinScpVectors.bytes(LinScpVectors.plain).decodeToString()
        val row = (EntryJsonText.parse(raw) as EntryArray).values.single() as EntryObject
        val pair = EntryArray(listOf(row, row)).json()
        val bytes = codec.exportPlain(pair)!!
        try { assertEquals(listOf("key", "key (2)"), (EntryJsonText.parse(bytes.decodeToString()) as EntryArray).values.map { ((it as EntryObject)["label"] as EntryText).value }) }
        finally { bytes.fill(0) }
        assertNull(codec.exportPlain("[]"))
        assertEquals("key_session_1970-01-01_00-00-00.json", codec.filename(0, true))
        assertEquals("key_session_2024-02-29_00-00-00.json.aes", codec.filename(1709164800000, false))
    }
    @Test fun malformedDocumentsKeysAndMissingSecretsNeverPublishPartialImports() {
        val transport = LinScpTransport(NoCrypto())
        for (input in listOf("[]", "[1]", "[null]", "{}", "{\"version\":2,\"sessions_ini\":\"[x]\"}", "not an ini", "[x]\nhost=valid\n[broken", "[x]\ninvalid")) {
            val reply = transport.importFile(input.encodeToByteArray(), null, null)
            assertNotNull(reply.error, input); assertNull(reply.json)
        }
        val encrypted = "[x]\nhost=server\npassword=${LinScpVectors.token}"
        assertTrue(codec.needsMasterKey(encrypted.encodeToByteArray()))
        assertEquals("MISSING_MASTER_KEY", transport.importFile(encrypted.encodeToByteArray(), null, null).error)
        assertEquals("INVALID_MASTER_KEY", transport.importFile(encrypted.encodeToByteArray(), null, byteArrayOf(1)).error)
        assertEquals("INVALID_PASSWORD", transport.importFile(LinScpVectors.bytes(LinScpVectors.encrypted), null, null).error)
        assertFalse(codec.needsMasterKey(LinScpVectors.bytes(LinScpVectors.encrypted)))
        assertEquals("LinScpReply(redacted)", transport.importFile(byteArrayOf(), null, null).toString())
    }
}
