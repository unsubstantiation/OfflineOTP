package com.fairuniversal.offlineotp.ui.vault

import com.fairuniversal.offlineotp.Database.Entry
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import com.fairuniversal.offlineotp.Utilities.EmailSettingsInput
import com.fairuniversal.offlineotp.Utilities.AddedEmailIdentityInput
import com.fairuniversal.offlineotp.Utilities.EmailConnectionInput

class EmailSettingsInputTest {
    private fun entry(): Entry {
        val seed = EmailEntryInput(address = "alice@example.com", incomingHost = "imap.example.com",
            outgoingHost = "smtp.example.com", incomingPassword = "incoming-token", outgoingPassword = "smtp-token").build()
        try {
            val account = seed.getEmailAccount()
            account.account.put("provider_extra", "keep").put("pop", false).put("starttls", false)
            val extra = JSONObject(account.identity.toString()).put("email", "alias@example.com").put("password", "alias-token")
            return Entry.email(account.account, account.identity, listOf(account.identity, extra)).also {
                it.setLabel("custom"); it.setIssuer("custom issuer", false); it.setHiddenLabel("protected")
                it.setThumbnailName("Google"); it.setUsedFrequency(7); it.setLastUsed(123L)
            }
        } finally { seed.destroy() }
    }
    @Test fun editsConnectionsButPreservesAllCredentialsIdentitiesAndEnvelopeFields() {
        val original = entry()
        try {
            val initial = EmailSettingsInput.fromEntry(original)
            val input = initial.copy(protocol = 1, incoming = initial.incoming.copy(host = "pop.example.com", port = "995", encryption = 1),
                outgoing = initial.outgoing.mapIndexed { i, c -> if (i == 1) c.copy(host = "alias-smtp.example.com", port = "587", username = "alias-user") else c })
            val edited = input.build(original)
            try {
                val account = edited.getEmailAccount(); val old = original.getEmailAccount()
                assertEquals("pop.example.com", account.account.getString("host"))
                assertEquals(995, account.account.getInt("port"))
                assertTrue(account.account.optBoolean("pop")); assertTrue(account.account.optBoolean("starttls"))
                assertEquals("incoming-token", account.account.getString("password"))
                assertEquals("keep", account.account.getString("provider_extra"))
                assertEquals(old.account.getInt("auth_type"), account.account.getInt("auth_type"))
                assertEquals(old.identities[0].toString(), account.identities[0].toString())
                assertEquals("alias-token", account.identities[1].getString("password"))
                assertEquals("alias@example.com", account.identities[1].getString("email"))
                assertEquals("alias-user", account.identities[1].getString("user"))
                assertEquals("imap.example.com", old.account.getString("host"))
                val a = original.toJSON().put("secret", "redacted"); val b = edited.toJSON().put("secret", "redacted")
                assertEquals(a.toString(), b.toString())
            } finally { edited.destroy() }
        } finally { original.destroy() }
    }
    @Test fun editsExistingIdentityMetadataWithoutChangingCredentialsOrOtherIdentities() {
        val original = entry()
        try {
            val input = EmailSettingsInput.fromEntry(original)
            val identities = input.identities!!
            val edited = input.copy(identities = identities.mapIndexed { i, old ->
                if (i == 1) old.copy(name = "New sender", address = "new@example.com") else old
            }).build(original)
            try {
                val before = original.getEmailAccount(); val after = edited.getEmailAccount()
                assertEquals(before.identities[0].toString(), after.identities[0].toString())
                val expected = JSONObject(before.identities[1].toString()).put("name", "New sender").put("email", "new@example.com")
                assertEquals(expected.toString(), after.identities[1].toString())
                assertEquals(before.account.toString(), after.account.toString())
                assertEquals("alias@example.com", original.getEmailAccount().identities[1].getString("email"))
                assertEquals("EmailIdentityInput(redacted)", identities[1].toString())
            } finally { edited.destroy() }
            for (address in listOf("missing", "@example.com", "a@", "a@@b", "a b@example.com", "a\n@example.com")) {
                var rejected = false
                try { input.copy(identities = identities.map { it.copy(address = address) }).build(original).destroy() }
                catch (_: IllegalArgumentException) { rejected = true }
                assertTrue(rejected)
            }
            var rejected = false
            try { input.copy(identities = emptyList()).build(original).destroy() }
            catch (_: IllegalArgumentException) { rejected = true }
            assertTrue(rejected)
        } finally { original.destroy() }
    }
    @Test fun accountNameEditPreservesEnvelopeCredentialsAndIdentities() {
        val original = entry()
        try {
            val input = EmailSettingsInput.fromEntry(original)
            val before = original.getEmailAccount()
            val edited = input.copy(accountName = "  Personal mailbox  ").build(original)
            try {
                val after = edited.getEmailAccount()
                assertEquals(JSONObject(before.account.toString()).put("name", "Personal mailbox").toString(), after.account.toString())
                assertEquals(before.identities.map { it.toString() }, after.identities.map { it.toString() })
                assertEquals(original.toJSON().put("secret", "redacted").toString(), edited.toJSON().put("secret", "redacted").toString())
                assertEquals(input.accountName, original.getEmailAccount().account.optString("name"))
            } finally { edited.destroy() }
            for (name in listOf("", "   ", "bad\nname", "bad\u0000name", "x".repeat(16385))) {
                var rejected = false
                try { input.copy(accountName = name).build(original).destroy() }
                catch (_: IllegalArgumentException) { rejected = true }
                assertTrue(rejected)
            }
            val legacy = input.copy(accountName = null).build(original)
            try { assertEquals(before.account.toString(), legacy.getEmailAccount().account.toString()) }
            finally { legacy.destroy() }
        } finally { original.destroy() }
    }
    @Test fun authenticationMetadataChangesPreserveCredentialsAndUnknownFields() {
        val original = entry()
        try {
            val input = EmailSettingsInput.fromEntry(original)
            val edited = input.copy(incoming = input.incoming.copy(authentication = "2"),
                outgoing = input.outgoing.mapIndexed { index, old -> if (index == 1) old.copy(authentication = "42") else old }).build(original)
            try {
                val before = original.getEmailAccount(); val after = edited.getEmailAccount()
                assertEquals(JSONObject(before.account.toString()).put("auth_type", 2).toString(), after.account.toString())
                assertEquals(before.identities[0].toString(), after.identities[0].toString())
                assertEquals(JSONObject(before.identities[1].toString()).put("auth_type", 42).toString(), after.identities[1].toString())
                assertEquals("1", EmailSettingsInput.fromEntry(original).incoming.authentication)
            } finally { edited.destroy() }
            val legacy = input.copy(incoming = input.incoming.copy(authentication = null)).build(original)
            try { assertEquals(original.getEmailAccount().account.toString(), legacy.getEmailAccount().account.toString()) }
            finally { legacy.destroy() }
            for (text in listOf("", "-1", "+1", " 1", "1.0", "2147483648", "99999999999", "password")) {
                var rejected = false
                try { input.copy(incoming = input.incoming.copy(authentication = text)).build(original).destroy() }
                catch (_: IllegalArgumentException) { rejected = true }
                assertTrue(rejected)
            }
        } finally { original.destroy() }
    }
    @Test fun removesOnlyAdditionalNonPrimaryIdentitiesAndPreservesRemainingRecords() {
        val seed = entry()
        val account = seed.getEmailAccount()
        account.identities[1].put("primary", false)
        val original = Entry.email(account.account, account.identity, account.identities)
        seed.destroy()
        try {
            val input = EmailSettingsInput.fromEntry(original)
            assertEquals(setOf(1), input.removableIdentities)
            val draft = input.copy(
                outgoing = input.outgoing.mapIndexed { index, old -> if (index == 1) old.copy(port = "bad", authentication = "bad") else old },
                identities = input.identities!!.mapIndexed { index, old -> if (index == 1) old.copy(address = "bad") else old })
            val edited = draft.copy(removedIdentities = setOf(1)).build(original)
            try {
                val after = edited.getEmailAccount()
                assertEquals(1, after.identities.size)
                assertEquals(account.identity.toString(), after.identity.toString())
                assertEquals(account.account.toString(), after.account.toString())
                assertEquals(2, original.getEmailAccount().identities.size)
            } finally { edited.destroy() }
            var undoRejected = false
            try { draft.copy(removedIdentities = emptySet()).build(original).destroy() }
            catch (_: IllegalArgumentException) { undoRejected = true }
            assertTrue(undoRejected) // Undo restores both draft fields and their validation.
            for (removed in listOf(setOf(0), setOf(-1), setOf(2))) {
                var rejected = false
                try { input.copy(removedIdentities = removed, removableIdentities = removed).build(original).destroy() }
                catch (_: IllegalArgumentException) { rejected = true }
                assertTrue(rejected)
            }
            val primarySeed = entry()
            try {
                var rejected = false
                try { EmailSettingsInput.fromEntry(primarySeed).copy(removedIdentities = setOf(1), removableIdentities = setOf(1)).build(primarySeed).destroy() }
                catch (_: IllegalArgumentException) { rejected = true }
                assertTrue(rejected)
            } finally { primarySeed.destroy() }
        } finally { original.destroy() }
    }
    @Test fun invalidInputIsRejectedAndDiagnosticsDoNotExposeMetadata() {
        val original = entry()
        try {
            val input = EmailSettingsInput.fromEntry(original)
            val invalid = listOf(input.copy(protocol = 2), input.copy(outgoing = emptyList()),
                input.copy(incoming = input.incoming.copy(host = " ")),
                input.copy(incoming = input.incoming.copy(port = "65536")),
                input.copy(incoming = input.incoming.copy(port = "0")),
                input.copy(incoming = input.incoming.copy(port = "invalid")),
                input.copy(incoming = input.incoming.copy(encryption = 3)),
                input.copy(incoming = input.incoming.copy(username = "x".repeat(16385))))
            invalid.forEach { value ->
                var rejected = false
                try { value.build(original).destroy() } catch (_: IllegalArgumentException) { rejected = true }
                assertTrue(rejected)
            }
            assertEquals("EmailSettingsInput(redacted)", input.toString())
            assertEquals("EmailConnectionInput(redacted)", input.incoming.toString())
            assertEquals("incoming-token", original.getEmailAccount().account.getString("password"))
        } finally { original.destroy() }
    }
    @Test fun addsNewSmtpIdentitiesReassignsPrimaryAndScrubsAddedSecrets() {
        val original = entry()
        try {
            val base = EmailSettingsInput.fromEntry(original)
            val added = AddedEmailIdentityInput(
                identity = com.fairuniversal.offlineotp.Utilities.EmailIdentityInput("Support Desk", "support@example.com"),
                connection = EmailConnectionInput("smtp-support.example.com", "587", 1, "support-user", "1"),
                password = "support-secret"
            )
            assertEquals("AddedEmailIdentityInput(redacted)", added.toString())
            val staged = base.copy(
                primaryIdentityIndex = 2,
                removedIdentities = setOf(0),
                addedIdentities = listOf(added)
            )
            assertEquals("", staged.withoutSecrets().addedIdentities.single().password)
            val updated = staged.build(original)
            try {
                val account = updated.getEmailAccount()
                assertEquals(2, account.identities.size)
                assertEquals("support@example.com", account.identity.getString("email"))
                assertEquals("support-secret", account.identity.getString("password"))
                assertTrue(account.identities[0].getBoolean("primary"))
                assertEquals(false, account.identities[1].getBoolean("primary"))
                assertEquals("alias@example.com", account.identities[1].getString("email"))
                assertEquals("alias-token", account.identities[1].getString("password"))
            } finally { updated.destroy() }
            // Reject primary index pointing to a removed slot or out-of-range slot.
            for (bad in listOf(
                base.copy(primaryIdentityIndex = 1, removedIdentities = setOf(1)),
                base.copy(primaryIdentityIndex = 5),
                base.copy(primaryIdentityIndex = -1)
            )) {
                var rejected = false
                try { bad.build(original).destroy() } catch (_: IllegalArgumentException) { rejected = true }
                assertTrue(rejected)
            }
        } finally { original.destroy() }
    }
}
