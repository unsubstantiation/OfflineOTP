package com.fairuniversal.offlineotp.domain

import kotlin.test.*

class SshBossInterchangeCodecTest {
    private val codec = SshBossInterchangeCodec()
    private fun fields(document: String): Map<String, String> {
        val record = (EntryJsonText.parse(document) as EntryArray).values.first() as EntryObject
        val bytes = InterchangeEncoding.unbase32((record["secret"] as EntryText).value)
        val decoded = try { CredentialMaterialCodec().passwordDecode(bytes)!! } finally { bytes.fill(0) }
        return decoded.names.zip(decoded.values).toMap()
    }
    @Test fun plainDocumentEnrichesKeysFromMainAndTunnelLinksAndPreservesOpaqueExtensions() {
        val key = (EntryJsonText.parse(SshBossVectors.bytes(SshBossVectors.plain).decodeToString()) as EntryArray).values.single() as EntryObject
        val site = """{"host":"main","port":2222,"username":"user","tunnel":{"host":"jump","port":2200,"username":"ops","password":"jump-pass"},"tls":{"blob":"CERT"},"future":9007199254740993}"""
        val bytes = CredentialMaterialCodec().passwordEncode(listOf("url", "username", "password", SshBossInterchangeCodec.SESSION, SshBossInterchangeCodec.KEY_LABEL, SshBossInterchangeCodec.TUNNEL_LABEL, "future_column"),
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
            val roundtrip = (EntryJsonText.parse(codec.importDocument(exported.decodeToString())) as EntryArray).values
            assertEquals("9007199254740995", (roundtrip[1] as EntryObject)["extension"]!!.json())
            assertEquals(site, fields("[" + roundtrip[1].json() + "]")[SshBossInterchangeCodec.SESSION])
            assertEquals("opaque", fields("[" + roundtrip[1].json() + "]")["future_column"])
        } finally { exported.fill(0) }
    }
    @Test fun duplicateLinksKeepFirstMainAndTunnelTargetsInDocumentOrder() {
        val key = (EntryJsonText.parse(SshBossVectors.bytes(SshBossVectors.plain).decodeToString()) as EntryArray).values.single() as EntryObject
        fun login(host: String, mainLabel: String, tunnelLabel: String): EntryObject {
            val site = """{"host":"$host","port":2222,"tunnel":{"host":"$host-jump","port":2200,"username":"ops","password":"$host-tunnel-secret"}}"""
            val material = checkNotNull(CredentialMaterialCodec().passwordEncode(
                listOf("url", "username", "password", SshBossInterchangeCodec.SESSION, SshBossInterchangeCodec.KEY_LABEL, SshBossInterchangeCodec.TUNNEL_LABEL),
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
        val raw = SshBossVectors.bytes(SshBossVectors.plain).decodeToString()
        val row = (EntryJsonText.parse(raw) as EntryArray).values.single() as EntryObject
        val pair = EntryArray(listOf(row, row)).json()
        val bytes = codec.exportPlain(pair)!!
        try { assertEquals(listOf("key", "key (2)"), (EntryJsonText.parse(bytes.decodeToString()) as EntryArray).values.map { ((it as EntryObject)["label"] as EntryText).value }) }
        finally { bytes.fill(0) }
        assertNull(codec.exportPlain("[]"))
        assertEquals("key_session_1970-01-01_00-00-00.json", codec.filename(0, true))
        assertEquals("key_session_2024-02-29_00-00-00.json.aes", codec.filename(1709164800000, false))
    }
    @Test fun malformedDocumentsNeverPublishPartialImports() {
        for (input in listOf("", "{}", "[]", "[1]", "[null]", """[{"type":"SSH_KEY","label":"bad","secret":"AAAA"}]"""))
            assertFails(input) { codec.importDocument(input) }
        assertEquals("SshBossReply(redacted)", SshBossReply("secret", null).toString())
    }
    @Test fun currentSshBossMetadataAndFutureColumnsSurviveExactPayloadRoundTrip() {
        // Match the current SSHBoss service interchange constants. Blob bytes are opaque here:
        // importing a certificate must not install trust or dereference a source machine's path.
        val site = """{"name":"Full session","protocol":"sftp","host":"main.example","port":2222,"folder":"Work","key_password":"main-passphrase","proxy_password":"proxy-secret","tunnel":{"enabled":true,"host":"jump.example","port":2200,"username":"ops","password":"jump-secret","passphrase":"jump-passphrase"},"extra_fields":{"alt_hostname":"dr.example","future_option":"opaque"},"future_integer":9007199254740993}"""
        val names = listOf("url", "username", "password", SshBossInterchangeCodec.SESSION,
            "sshboss_ca_cert_b64", "sshboss_tls_cert_b64", "sshboss_tls_key_b64",
            "sshboss_cached_hostkeys_b64", "sshboss_transfer_preset_b64", "sshboss_future_blob")
        val values = listOf("sftp://main.example:2222", "alice", "login-secret", site,
            "Q0E=", "Q0VSVA==", "S0VZ", "SE9TVEtFWVM=", "UFJFU0VU", "opaque-future-material")
        val payload = checkNotNull(CredentialMaterialCodec().passwordEncode(names, values))
        val secret = try { InterchangeEncoding.base32(payload) } finally { payload.fill(0) }
        val row = EntryObject(mapOf("type" to EntryText("PASSWORD"), "label" to EntryText("Full session"),
            "secret" to EntryText(secret), "future_export_field" to EntryNumber("9007199254740995")))
        val imported = codec.importDocument(EntryArray(listOf(row)).json())
        val output = checkNotNull(codec.exportPlain(imported))
        try {
            val reopened = codec.importDocument(output.decodeToString())
            assertEquals(names.zip(values).toMap(), fields(reopened))
            val record = (EntryJsonText.parse(reopened) as EntryArray).values.single() as EntryObject
            assertEquals(secret, (record["secret"] as EntryText).value)
            assertEquals("9007199254740995", record["future_export_field"]!!.json())
        } finally { output.fill(0) }
    }

    @Test fun standaloneVaultIdentityAndPublicOnlyKeyLabelAreNotSanitizedAsIniNames() {
        val raw = (EntryJsonText.parse(SshBossVectors.bytes(SshBossVectors.plain).decodeToString()) as EntryArray).values.single() as EntryObject
        val name = "SSHBoss vault key v1:11111111111111111111111111111111:Deploy [ed25519] "
        val material = checkNotNull(CredentialMaterialCodec().sshEncode("ssh-ed25519 synthetic-public-only", ""))
        val key = try { EntryObject(raw.fields + mapOf("label" to EntryText(name),
            "secret" to EntryText(InterchangeEncoding.base32(material)))) } finally { material.fill(0) }
        val document = codec.importDocument(EntryArray(listOf(key)).json())
        val output = checkNotNull(codec.exportPlain(document))
        try {
            val reopened = (EntryJsonText.parse(codec.importDocument(output.decodeToString())) as EntryArray).values.single() as EntryObject
            assertEquals(name, (reopened["label"] as EntryText).value)
            assertEquals(key["secret"]!!.json(), reopened["secret"]!!.json())
        } finally { output.fill(0) }
    }
}
