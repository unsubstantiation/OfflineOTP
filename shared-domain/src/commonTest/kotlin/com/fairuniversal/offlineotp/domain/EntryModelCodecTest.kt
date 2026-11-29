package com.fairuniversal.offlineotp.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class EntryModelCodecTest {
    private val codec = EntryModelCodec()
    private val source = """[{"secret":"MY======","label":"Synthetic","future":{"wide":1e9999,"exact":9007199254740997},"tags":["a","a"],"last_used":"9007199254740993"}]"""
    private fun model(json: String = source) = codec.decode(json).models!!.single()
    @Test fun sharedDefaultsAreTypedWithoutAddingMissingStoredFields() {
        val value = model()
        assertEquals("TOTP", value.kind)
        assertEquals("SHA1", value.algorithm)
        assertEquals(30, value.period)
        assertEquals(6, value.digits)
        assertEquals(0, value.counter)
        assertEquals(9007199254740993, value.lastUsed)
        assertEquals("Default", value.thumbnail)
        assertFalse(value.recordJson.contains("\"digits\""))
        assertFalse(value.recordJson.contains("\"type\""))
        assertEquals("EntryModelSnapshot(redacted)", value.toString())
        assertEquals("EntryModelsResult(redacted)", codec.decode(source).toString())
    }
    @Test fun completeSnapshotOutlivesDestroyedParserRecordAndNeverLosesOpaqueNumbers() {
        val document = EntryDocumentCodec().decode(source).document!!
        val snapshot = EntryModelSnapshot(document.entries.single())
        document.destroy()
        assertEquals("{\"wide\":1e9999,\"exact\":9007199254740997}", snapshot.extensionFieldsJson["future"])
        assertTrue(snapshot.recordJson.contains("1e9999"))
        assertEquals(snapshot.recordJson, codec.decode(codec.encodeRecords(listOf(snapshot.recordJson))!!).models!!.single().recordJson)
        val bytes = snapshot.payloadBytes(); bytes.fill(0)
        assertEquals(listOf(102.toByte()), snapshot.payloadBytes().toList())
        assertEquals("f", snapshot.rawSecretText())
    }
    @Test fun metadataEditsDoNotChangeAccountIdentityOrHashAndOriginalStaysImmutable() {
        val original = model()
        val edited = EntryMutationCodec().setTags(source, listOf("new")).json!!
        val candidate = model(EntryMutationCodec().setDetailsVisible(edited, true).json!!)
        assertTrue(original.sameAccount(candidate))
        assertEquals(original, candidate)
        assertEquals(original.accountHash(), candidate.accountHash())
        assertEquals(listOf("a", "a"), original.tags)
        assertEquals(listOf("new"), candidate.tags)
        assertEquals(1, setOf(original, candidate).size)
        assertNotEquals(original.recordJson, candidate.recordJson)
        assertEquals(original, model(source.replace("MY======", "my")))
    }
    @Test fun everyAccountDimensionIsOwnedByKotlinIncludingExactUnicodeAndSecret() {
        val original = model()
        for (changed in listOf(source.replace("Synthetic", "Other"), source.replace("MY======", "ME======"),
            source.replace("\"label\"", "\"issuer\":\"Other\",\"label\""), source.replace("\"label\"", "\"hidden_label\":\"Other\",\"label\""),
            source.replace("\"label\"", "\"digits\":8,\"label\""), source.replace("\"label\"", "\"period\":60,\"label\""),
            source.replace("\"label\"", "\"algorithm\":\"SHA256\",\"label\""))) {
            assertFalse(original.sameAccount(model(changed)))
        }
        assertNotEquals(model(source.replace("Synthetic", "é")), model(source.replace("Synthetic", "e\u0301")))
    }
    @Test fun sshIdentityIncludesTargetButNotConnectionPasswordOrMetadata() {
        fun ssh(host: String, password: String): EntryModelSnapshot = model(EntryDraftCodec().create("SSH_KEY", mapOf(
            "issuer" to "Server", "label" to "Key", "publicKey" to "public", "sshHost" to host,
            "sshPort" to "22", "sshUsername" to "alice", "sshPassword" to password), emptyList(), "Default", false, 1).json!!)
        val original = ssh("example.test", "synthetic")
        assertEquals(original, ssh("example.test", "different"))
        assertNotEquals(original, ssh("other.test", "synthetic"))
        assertEquals("example.test", original.sshHost)
        assertEquals(22, original.sshPort)
    }
    @Test fun materialValidationIsAllOrNothingAndCannotBeBypassedByEncoding() {
        val malformedPassword = """{"secret":"MY","label":"bad","type":"PASSWORD"}"""
        assertNull(codec.decode("[$malformedPassword]").models)
        assertNull(codec.decode(source.dropLast(1) + "," + malformedPassword + "]").models)
        assertNull(codec.encodeRecords(listOf(model().recordJson, malformedPassword)))
        assertNull(codec.encodeRecords(listOf(model().recordJson + "," + model().recordJson)))
        assertNull(codec.decode("[{\"secret\":\"MY\",\"label\":\"x\",\"type\":\"HOTP\"}]").models)
        assertNull(codec.decode(source.replace("MY======", "MZ======")).models)
        assertEquals("[]", codec.encodeRecords(emptyList()))
        assertNull(codec.encodeRecords(List(EntryDocumentCodec.MAX_ENTRIES + 1) { "{}" }))
    }
    @Test fun immutableReplacementValidatesMaterialAndPreservesEveryUntouchedLexeme() {
        val original = model()
        val updated = codec.replacingField(original.recordJson, "label", "\"edited\"")!!
        assertEquals("Synthetic", original.label)
        assertEquals("edited", updated.label)
        assertEquals(original.extensionFieldsJson, updated.extensionFieldsJson)
        assertNull(codec.replacingField(original.recordJson, "secret", "\"bad!\""))
        assertNull(codec.replacingField(original.recordJson, "label", null))
        assertNull(codec.replacingField(original.recordJson, "future", "[1,]"))
        assertNull(codec.replacingField(original.recordJson, "", "true"))
        assertEquals(emptyMap(), codec.replacingField(original.recordJson, "future", null)!!.extensionFieldsJson)
        val returnedTags = original.tags as MutableList<String>
        returnedTags.clear()
        assertEquals(listOf("a", "a"), original.tags)
        val returnedExtensions = original.extensionFieldsJson as MutableMap<String, String>
        try { returnedExtensions.clear() } catch (_: UnsupportedOperationException) { /* Immutable platform collection is also safe. */ }
        assertTrue(original.extensionFieldsJson.isNotEmpty())
    }
    @Test fun canonicalSerializationAndNonApplicableFieldsRemainLossless() {
        val value = model("""[{"label":"x","z":true,"secret":"MY","pin":"opaque-unused","a":null,"thumbnail":false}]""")
        assertEquals("", value.pin)
        assertEquals("Default", value.thumbnail)
        assertTrue(value.recordJson.contains("\"pin\":\"opaque-unused\""))
        assertTrue(value.recordJson.contains("\"thumbnail\":false"))
        assertTrue(value.recordJson.indexOf("\"secret\"") < value.recordJson.indexOf("\"label\""))
        assertTrue(value.recordJson.indexOf("\"a\"") < value.recordJson.indexOf("\"z\""))
        assertNotNull(codec.decode("[${value.recordJson}]").models)
    }
}
