package com.fairuniversal.offlineotp.ui.portable

import com.fairuniversal.offlineotp.domain.PasswordEditFieldPolicy
import kotlin.test.*

class EditorDraftSeedsTest {
    @Test fun manualDefaultsMatchTheSharedFormAndDoNotPreloadSshSecrets() {
        val defaults = PortableEntryDraft()
        val seeded = EditorDraftSeeds.manual("SSH_KEY", mapOf("type" to "NOTE", "privateKey" to "private",
            "sshPassword" to "password", "publicKey" to "public"))
        assertEquals("SSH_KEY", seeded["type"])
        assertEquals(defaults.digits, seeded["digits"])
        assertEquals(defaults.period, seeded["period"])
        assertEquals("", seeded["privateKey"])
        assertEquals("", seeded["sshPassword"])
        assertEquals("public", seeded["publicKey"])
        assertEquals("explicit-seed", EditorDraftSeeds.manual("TOTP", mapOf("secret" to "explicit-seed"))["secret"])
    }
    @Test fun creationDefaultsComeFromTheSamePortableDraftsAsTheForms() {
        val email = PortableEmailAccountDraft()
        val seeded = EditorDraftSeeds.emailCreate()
        assertEquals(email.incomingPort, seeded["inPort"])
        assertEquals(email.outgoingPort, seeded["outPort"])
        assertEquals(email.incomingAuth, seeded["inAuth"])
        assertEquals("", seeded["inPass"])
        assertEquals("", seeded["outPass"])
        assertEquals("", EditorDraftSeeds.passwordCreate()["password"])
    }
    @Test fun customPasswordColumnsRetainTheirOrderButNeverSeedSecrets() {
        val names = listOf("url", "username", "password", " PASSphrase ", "note")
        val columns = names.map { PortableEmailField(it, "stored-$it", PortableEmailField.KIND_TEXT) }
        val common = EditorDraftSeeds.passwordSnapshot(emptyMap(), columns, true, false, 0)
        assertEquals("", common["password"])
        assertEquals("", common["pwColVal:0"])
        assertEquals("stored-note", common["pwColVal:1"])
        val custom = EditorDraftSeeds.passwordSnapshot(emptyMap(), columns, false, false, 0)
        assertEquals("stored-url", custom["pwColVal:0"])
        assertEquals("", custom["pwColVal:2"])
        assertEquals("", custom["pwColVal:3"])
        for (name in listOf("PASSWORD", "pass", "login_password", "passphrase", "pwd", "secret"))
            assertTrue(PasswordEditFieldPolicy.secret(name))
        assertFalse(PasswordEditFieldPolicy.secret("note"))
    }
    @Test fun emailEditMasksSecretKindsAndKeepsIdentityFieldIndices() {
        val value = PortableEmailEditDraft(account = listOf(PortableEmailField("host", "mail", "TEXT"),
            PortableEmailField("password", "incoming", "TEXT")), identities = listOf(listOf(
                PortableEmailField("oauth_token", "outgoing", PortableEmailField.KIND_SECRET))))
        val seeded = EditorDraftSeeds.emailEdit(value)
        assertEquals("mail", seeded["acctVal:0"])
        assertEquals("", seeded["acctVal:1"])
        assertEquals("", seeded["idVal:0:0"])
        assertFalse(seeded.values.contains("incoming"))
        assertFalse(seeded.values.contains("outgoing"))
    }
    @Test fun settingsSeedPreservesConnectionIndicesAndOptionalAuthenticationFallback() {
        val value = PortableEmailSettingsDraft(incoming = PortableEmailConnectionDraft(host = "imap"),
            outgoing = listOf(PortableEmailConnectionDraft(host = "smtp")), removableIdentities = setOf(2, 1))
        val seeded = EditorDraftSeeds.emailSettings(value)
        assertEquals("imap", seeded["inHost"])
        assertEquals("smtp", seeded["outHost:0"])
        assertEquals("0", seeded["inAuth"])
        assertEquals("1,2", seeded["removableIndices"])
    }
}
