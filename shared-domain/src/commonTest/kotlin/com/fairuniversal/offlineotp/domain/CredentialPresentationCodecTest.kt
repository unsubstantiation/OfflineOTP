package com.fairuniversal.offlineotp.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CredentialPresentationCodecTest {
    private val codec = CredentialPresentationCodec()
    private fun password(user: String = "alice", secret: String = "synthetic") = PasswordEntryCodec().create(
        "Site", "https://example.test", user, secret, "", "Default", 1).json!!
    private val account = """{"name":"Mail","pop":true,"host":"imap.test","port":993,"starttls":true,"auth_type":1,"user":"alice","password":"incoming","future":{"large":9007199254740997,"nil":null},"list":[true,1]}"""
    private val identity = """{"email":"alice@example.test","name":"Alice","host":"smtp.test","port":465,"encryption":0,"auth_type":1,"user":"alice","password":"outgoing","primary":true}"""
    private fun email(): String = EntryDraftCodec().email(account,
        "[$identity,${identity.replace("true", "false").replace("alice@example.test", "alias@example.test")} ,$identity]", "Default", 1).json!!
    @Test fun browserNamesUseTheSharedDialectVocabulary() {
        assertEquals("Chrome", codec.browserName("CHROME"))
        assertEquals("Firefox", codec.browserName("FIREFOX"))
        assertEquals("Safari", codec.browserName("SAFARI"))
        assertEquals("", codec.browserName("UNKNOWN"))
    }
    @Test fun passwordReadsAndBrowserAdmissionAreSharedAndLossless() {
        val document = password()
        val fields = codec.passwordFields(document)!!
        assertEquals(listOf("name", "url", "username", "password", "note"), fields.names)
        assertEquals("synthetic", fields.values[3])
        assertEquals("CHROME", codec.browserSupport(document))
        assertTrue(codec.browserCommonEdit(document))
        assertEquals("alice", codec.accountToCopy(document))
        assertEquals("synthetic", codec.passwordChoices(document).single().secret)
        assertEquals("CredentialFields(redacted)", fields.toString())
        assertEquals("CredentialCopyChoice(redacted)", codec.passwordChoices(document).single().toString())
    }
    @Test fun normalizedLookupRetainsForeignColumnsButRefusesBrowserExport() {
        val bytes = CredentialMaterialCodec().passwordEncode(listOf(" URL ", "Username", "PASSWORD", "origin"), listOf("url", "alice", "synthetic", "opaque"))!!
        val source = """[{"secret":"${InterchangeEncoding.base32(bytes)}","label":"Foreign","type":"PASSWORD"}]"""
        bytes.fill(0)
        assertEquals(mapOf("url" to "url", "username" to "alice", "password" to "synthetic", "origin" to "opaque"), codec.passwordValues(source))
        assertEquals("FOREIGN", codec.browserSupport(source))
        assertFalse(codec.browserCommonEdit(source))
        assertEquals("alice", codec.accountToCopy(source))
        assertEquals("FIREFOX", codec.agreedDialect(source, "FIREFOX"))
        assertEquals(" URL ", codec.passwordFields(source)!!.names.first())
    }
    @Test fun copyFallbackAndEmptySecretsRemainCompatible() {
        val bytes = CredentialMaterialCodec().passwordEncode(listOf("url", "username", "password"), listOf("", "", ""))!!
        val cleared = """[{"secret":"${InterchangeEncoding.base32(bytes)}","label":"Password","type":"PASSWORD","hidden_label":"fallback"}]"""
        bytes.fill(0)
        assertEquals("Password", codec.accountToCopy(cleared))
        assertEquals("fallback", codec.passwordChoices(cleared).single().secret)
        assertEquals(emptyList(), codec.passwordChoices("""[{"secret":"MY","label":"Note","type":"NOTE"}]"""))
    }
    @Test fun emailViewsDeriveLegacyModesTypedOpaqueFieldsAndIdentityPermissions() {
        val view = codec.email(email())!!
        assertEquals(1, view.protocolMode)
        assertEquals(1, view.incoming.encryption)
        assertEquals(listOf(1), view.removable)
        assertEquals("Mail", view.name)
        assertEquals("alice@example.test", view.address)
        assertEquals("OBJECT", view.accountFields.single { it.name == "future" }.kind)
        assertEquals("{\"large\":9007199254740997,\"nil\":null}", view.accountFields.single { it.name == "future" }.value)
        assertEquals("ARRAY", view.accountFields.single { it.name == "list" }.kind)
        assertEquals(view.accountFields.map { it.name }.sorted(), view.accountFields.map { it.name })
        assertEquals("EmailAccountView(redacted)", view.toString())
        assertEquals("alice@example.test", codec.accountToCopy(email()))
    }
    @Test fun detailsMaskEveryPasswordAndLabelEveryIdentityWithoutLosingModes() {
        val masked = codec.emailDetails(email(), false)
        assertEquals(4, masked.count { it.secret })
        assertTrue(masked.filter { it.secret }.all { it.value == "********" })
        assertEquals("STARTTLS", masked.single { it.label == "Incoming (POP) encryption" }.value)
        assertTrue(masked.any { it.label == "Outgoing (SMTP) #3 password" })
        val revealed = codec.emailDetails(email(), true)
        assertEquals("incoming", revealed.first { it.secret }.value)
        assertEquals("CredentialDetail(redacted)", revealed.first().toString())
        assertEquals(listOf("Incoming password", "Outgoing #1 password", "Outgoing #2 password", "Outgoing #3 password"), codec.passwordChoices(email()).map { it.label })
    }
    @Test fun linkedFieldsSynchronizeBothDirectionsAndLeaveOpaqueValuesUntouched() {
        for ((first, second) in listOf("protocol" to "pop", "encryption" to "starttls")) {
            val fields = listOf(EmailFieldDraft(first, "0", "NUMBER"), EmailFieldDraft(second, "false", "BOOLEAN"), EmailFieldDraft("future", "9007199254740997", "NUMBER"))
            val updated = codec.updatedFields(fields, 0, "1")
            assertEquals(listOf("1", "true", "9007199254740997"), updated.map { it.value })
            assertEquals(listOf("0", "false", "9007199254740997"), codec.updatedFields(updated, 1, "false").map { it.value })
            assertEquals("0", fields[0].value)
            assertEquals(fields, codec.updatedFields(fields, -1, "true"))
        }
    }
    @Test fun dialectConsensusDefaultsOnlyForMixedOrNoExportableEntries() {
        val chrome = password()
        val safari = PasswordEntryCodec().importFile("safari.csv", "Title,URL,Username,Password\r\nSite,https://example.test,alice,synthetic\r\n".encodeToByteArray(), false, 1).json!!
        assertEquals("CHROME", codec.agreedDialect(chrome, "FIREFOX"))
        assertEquals("SAFARI", codec.agreedDialect(safari, "FIREFOX"))
        assertEquals("FIREFOX", codec.agreedDialect(chrome.dropLast(1) + "," + safari.drop(1), "FIREFOX"))
        assertEquals("FIREFOX", codec.agreedDialect(email(), "FIREFOX"))
        assertEquals("NOT_PASSWORD", codec.browserSupport(email()))
        assertFalse(codec.browserCommonEdit(email()))
    }
    @Test fun malformedWrongKindAndMultiEntryInputsFailClosedWithoutNativeFallback() {
        for (input in listOf("bad", "[]", password().dropLast(1) + "," + password().drop(1))) {
            assertNull(codec.passwordFields(input))
            assertNull(codec.email(input))
            assertEquals(emptyList(), codec.emailDetails(input, true))
            assertEquals(emptyList(), codec.passwordChoices(input))
            assertEquals("", codec.accountToCopy(input))
        }
        assertNull(codec.email(password()))
        assertNull(codec.emailMaterial("{}"))
        assertNull(codec.emailMaterial("x".repeat(128 * 1024 + 1)))
        assertEquals("alice", codec.passwordArtworkSeed(" ", " ", " alice "))
    }
}
