package com.fairuniversal.offlineotp.ui.vault

import com.fairuniversal.offlineotp.ui.portable.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VaultEmailSettingsSubmissionTest {
    private val connection = PortableEmailConnectionDraft("mail.example.test", "993", 0, "user", "1")
    private val initial = PortableEmailSettingsDraft(incoming = connection, outgoing = listOf(connection, connection),
        identities = listOf(PortableEmailIdentityDraft("First", "first@example.test"), PortableEmailIdentityDraft("Second", "second@example.test")),
        accountName = "Account", removableIdentities = setOf(1))
    private fun controller(values: Map<String, String> = emptyMap()) = PortableVaultController().also {
        it.open("emailSettingsEdit", 31, false)
        it.replaceDraft(values)
    }
    private val added = mapOf("addedCount" to "1", "addName:0" to "New", "addAddr:0" to "new@example.test",
        "addHost:0" to "smtp.example.test", "addUser:0" to "new-user", "addPass:0" to "new-secret")

    @Test fun typedRequestMergesSettingsAndNewCredentialsExactlyOnce() {
        val controller = controller(added + mapOf("protocol" to "1", "outPort:1" to "2525", "primaryIndex" to "2", "removedIndices" to "0"))
        val request = checkNotNull(controller.beginEmailSettings(4294967296L, true, true, initial, 31, true))
        assertEquals(4294967296L, request.entryIndex)
        assertFalse(request.toString().contains("secret"))
        assertFalse(controller.draftSnapshot().containsKey("addPass:0"))
        val input = checkNotNull(request.takeInput())
        assertEquals(1, input.protocol)
        assertEquals("2525", input.outgoing[1].port)
        assertEquals(setOf(0), input.removedIdentities)
        assertEquals(2, input.primaryIdentityIndex)
        assertEquals("new-secret", input.addedIdentities.single().password)
        assertEquals("587", input.addedIdentities.single().connection.port)
        assertEquals(1, input.addedIdentities.single().connection.encryption)
        assertEquals(null, request.takeInput())
        assertTrue(controller.emailSettingsSurface().busy)
        assertFalse(controller.change("inHost", "duplicate", true, false).accepted)
        assertEquals(null, controller.beginEmailSettings(0, true, true, initial, 31, true))
    }

    @Test fun invalidNumbersConnectionsAndIdentitySelectionsFailClosedAndReleaseSecrets() {
        for (bad in listOf(mapOf("protocol" to "oops"), mapOf("inEnc" to "3"), mapOf("inPort" to "65536"),
            mapOf("inAuth" to "-1"), mapOf("inHost" to " "), mapOf("outAddr:1" to "invalid"),
            mapOf("addedCount" to "-1"), mapOf("addedCount" to "17"), mapOf("primaryIndex" to "bad"),
            mapOf("primaryIndex" to "3"), mapOf("removedIndices" to "1,bad"), mapOf("removedIndices" to "0"),
            mapOf("removedIndices" to "1", "primaryIndex" to "1"), mapOf("outPort:02" to "123"),
            mapOf("addPass:1" to "unexpected"))) {
            val controller = controller(added + bad)
            assertEquals(null, controller.beginEmailSettings(0, true, true, initial, 31, true))
            assertFalse(controller.draftSnapshot().keys.any { it.startsWith("addPass:") })
            assertFalse(controller.submitting)
            assertTrue(controller.submitError.isNotEmpty())
        }
    }

    @Test fun admissionRejectsWrongEntrySessionAndUnrevealedRecords() {
        for (scenario in 0..5) {
            val controller = controller(added)
            assertEquals(null, controller.beginEmailSettings(if (scenario == 0) -1 else 0,
                scenario != 1, scenario != 2, if (scenario == 3) null else initial,
                if (scenario == 4) 32 else 31, scenario != 5))
            assertEquals("The email entry or session changed. Close and reopen the editor.", controller.submitError)
            assertFalse(controller.draftSnapshot().containsKey("addPass:0"))
        }
        val wrong = controller(added)
        wrong.open("editor", 31, true)
        assertEquals(null, wrong.beginEmailSettings(0, true, true, initial, 31, true))
    }

    @Test fun existingLargeAccountsRemainEditableButCannotGrowPastTheAdditionLimit() {
        val large = initial.copy(outgoing = List(128) { connection }, identities = null)
        assertTrue(controller().beginEmailSettings(0, true, true, large, 31, true) != null)
        assertEquals(null, controller(added).beginEmailSettings(0, true, true, large, 31, true))
        val removable = controller(mapOf("removedIndices" to "1"))
        val input = checkNotNull(removable.beginEmailSettings(0, true, true, initial, 31, true)).takeInput()
        assertEquals(setOf(1), input?.removedIdentities)
    }

    @Test fun discardingAnAddedIdentityAfterFailureDropsItsFieldsAndAllowsRetry() {
        val controller = controller(added)
        val request = checkNotNull(controller.beginEmailSettings(0, true, true, initial, 31, true))
        controller.completeEmailSettings(request, "failed", null, 31, true)
        controller.change("addPass:0", "discarded-secret", true, false)
        assertTrue(controller.change("addedCount", "0", true, false).accepted)
        assertFalse(controller.draftSnapshot().keys.any { it.startsWith("addPass:") || it.startsWith("addHost:") })
        val retry = checkNotNull(controller.beginEmailSettings(0, true, true, initial, 31, true))
        assertTrue(checkNotNull(retry.takeInput()).addedIdentities.isEmpty())
    }

    @Test fun failureRetrySuccessAndCancellationAreCommonLifecycleDecisions() {
        val controller = controller(added)
        val request = checkNotNull(controller.beginEmailSettings(0, true, true, initial, 31, true))
        val failed = controller.completeEmailSettings(request, "failed", "Disk unavailable.", 31, true)
        assertTrue(failed.accepted)
        assertFalse(failed.closeSurface)
        assertEquals("Disk unavailable.", controller.emailSettingsSurface().message)
        assertEquals(null, request.takeInput())
        controller.change("addPass:0", "retry-secret", true, false)
        val retry = checkNotNull(controller.beginEmailSettings(0, true, true, initial, 31, true))
        assertFalse(controller.completeEmailSettings(request, "saved", null, 31, true).accepted)
        assertTrue(controller.submitting)
        val saved = controller.completeEmailSettings(retry, "saved", null, 31, true)
        assertTrue(saved.closeSurface)
        assertEquals("Email settings updated.", saved.message)
        assertTrue(controller.draftSnapshot().isEmpty())
        for (transition in listOf("close", "open", "replace", "session", "locked")) {
            val active = controller(added)
            val pending = checkNotNull(active.beginEmailSettings(0, true, true, initial, 31, true))
            when (transition) {
                "close" -> active.close()
                "open" -> active.open("editor", 31, false)
                "replace" -> active.replaceDraft(mapOf("label" to "new"))
            }
            val before = active.draftSnapshot()
            assertFalse(active.completeEmailSettings(pending, "saved", null,
                if (transition == "session") 32 else 31, transition != "locked").accepted)
            assertEquals(before, active.draftSnapshot())
            assertEquals(null, pending.takeInput())
        }
    }
}
