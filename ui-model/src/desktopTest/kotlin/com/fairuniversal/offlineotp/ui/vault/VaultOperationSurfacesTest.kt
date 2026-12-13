package com.fairuniversal.offlineotp.ui.vault

import com.fairuniversal.offlineotp.ui.portable.PortableRow

import com.fairuniversal.offlineotp.ui.portable.VaultDeletePrompt
import com.fairuniversal.offlineotp.ui.portable.VaultOperationSurfaces
import com.fairuniversal.offlineotp.ui.portable.VaultSshBossSurfaces
import com.fairuniversal.offlineotp.ui.portable.PortableInterchangeCandidate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VaultOperationSurfacesTest {
    private val screens = VaultOperationSurfaces()
    private val sshBoss = VaultSshBossSurfaces()

    @Test fun sshBossImportKeepsReadAvailableBeforeCandidatesAndReportsSelectedKey() {
        val empty = sshBoss.importScreen(emptyList(), emptyList(), false, "", "Failure")
        assertFalse(empty.showConfirm)
        assertEquals("Failure", empty.message)
        assertTrue(empty.interactiveRows.any { it.key == "sshBossRead" })
        val ready = sshBoss.importScreen(listOf(PortableInterchangeCandidate(7, "SSH_KEY", "key"),
            PortableInterchangeCandidate(12, "PASSWORD", "session")), listOf("12"), true, "supplied", "")
        assertTrue(ready.showConfirm)
        val rows = ready.sections.single().rows.associateBy { it.key }
        assertEquals("secure", rows.getValue("sshBossPassword").kind)
        assertEquals("supplied", rows.getValue("sshBossPassword").value)
        assertEquals("Key selected", rows.getValue("sshBossKey").detail)
        assertFalse(rows.getValue("sshBossSelect:7").checked)
        assertTrue(rows.getValue("sshBossSelect:12").checked)
        assertEquals("[Key] key", rows.getValue("sshBossSelect:7").title)
    }

    @Test fun sshBossExportFiltersKindsWithoutRenumberingOriginalIdentities() {
        val state = sshBoss.exportScreen(listOf(PortableInterchangeCandidate(1, "TOTP", "otp"),
            PortableInterchangeCandidate(4, "SSH_KEY", "key"), PortableInterchangeCandidate(9, "PASSWORD", "session"),
            PortableInterchangeCandidate(11, "PASSWORD_ARCHIVE", "archive")), listOf("4"), emptyMap())
        val candidates = state.interactiveRows.filter { it.key.startsWith("sshBossExportSelect:") }
        assertEquals(listOf("sshBossExportSelect:4", "sshBossExportSelect:9"), candidates.map { it.key })
        assertEquals(listOf(true, false), candidates.map { it.checked })
        assertEquals(listOf("[Key] key", "[Session] session"), candidates.map { it.title })
    }

    @Test fun sshBossPlaintextRequiresExplicitToggleAndAlwaysShowsWarning() {
        for (plain in listOf("true", "false", "TRUE", "")) {
            val state = sshBoss.exportScreen(emptyList(), emptyList(), mapOf("sshBossPlain" to plain,
                "sshBossExportPassword" to "password", "sshBossExportConfirm" to "confirmation"))
            val rows = state.sections.single().rows
            assertEquals(plain == "true", rows.single { it.key == "sshBossPlain" }.checked)
            assertTrue(rows.any { it.key == "info" && it.title.startsWith("Warning:") })
            assertEquals(if (plain == "true") 0 else 2, rows.count { it.kind == "secure" })
        }
        assertTrue(sshBoss.exportScreen(emptyList(), emptyList(), emptyMap()).interactiveRows
            .filter { it.kind == "secure" }.all { it.value.isEmpty() })
    }

    @Test fun linkImportProjectsAllCapabilitiesWithoutInventingMigrationProgress() {
        for (collecting in listOf(false, true)) for (ready in listOf(false, true)) {
            val state = screens.linkImport("otpauth://test", collecting, ready, true, false, null)
            val rows = state.sections.single().rows.associateBy { it.key }
            assertEquals("otpauth://test", rows.getValue("uri").value)
            assertEquals(collecting.toString(), rows.getValue("collecting").value)
            assertEquals(ready.toString(), rows.getValue("imageReady").value)
            assertEquals("true", rows.getValue("imageFailed").value)
            assertEquals("false", rows.getValue("cameraSupported").value)
            assertFalse(rows.containsKey("migrationNotice"))
            assertEquals(1, state.interactiveRows.size)
        }
        assertEquals("Scan another code", screens.linkImport("", true, false, false, true, "Scan another code")
            .sections.single().rows.last().value)
    }

    @Test fun artworkUsesProvidedCatalogAndKeepsResetSeparateFromSelectedValue() {
        val state = screens.artwork("custom", "default", listOf("default", "custom"))
        assertFalse(state.showConfirm)
        assertEquals(listOf("custom", "Reset to default", "default,custom"), state.sections.single().rows.map { it.value })
        assertTrue(state.interactiveRows.isEmpty())
    }

    @Test fun thunderbirdPreviewOwnsSingularPluralAndMalformedCountFallback() {
        for ((raw, expected) in listOf("1" to "1 email credential", "2" to "2 email credentials",
            null to "0 email credentials", "bad" to "0 email credentials")) {
            val state = screens.thunderbirdImport(raw)
            val rows = state.sections.single().rows
            assertEquals(listOf("info", "previewCount"), rows.map { it.key })
            assertTrue(rows.single { it.key == "info" }.title.contains(expected))
            val metadata = rows.single { it.key == "previewCount" }
            assertEquals((raw?.toIntOrNull() ?: 0).toString(), metadata.value)
            assertEquals(PortableRow.KIND_INFO, metadata.kind)
            assertEquals("Import", state.confirmLabel)
            assertTrue(state.interactiveRows.isEmpty())
        }
    }

    @Test fun storageScreenDoesNotOfferFilesystemMutations() {
        val state = screens.storage("/folder", "vault.dat", "rollback.dat", "settings.plist")
        assertEquals(listOf("directory", "file:vault", "file:backup", "file:preferences"), state.sections.single().rows.map { it.key })
        assertEquals("/folder", state.sections.single().rows.first().value)
        assertFalse(state.showConfirm)
        assertTrue(state.interactiveRows.isEmpty())
    }

    @Test fun deleteConfirmationDoesNotInventAMissingEntryAndNamesItByTheLabel() {
        assertTrue(screens.deleteEntry(null, "ignored").sections.isEmpty())
        assertEquals("Delete", screens.deleteEntry(null, "ignored").title)
        // The label names the entry and a blank label falls back to the issuer, as `Entry.privacyTitle`
        // does; naming the issuer first made the same entry read differently here than in the phone's
        // own prompt.
        val prompt = { issuer: String?, label: String ->
            screens.deleteEntry(issuer, label).sections.single().rows.single().title
        }
        assertEquals("Are you sure you want to remove the account \"Account\"? This cannot be undone.",
            prompt("Issuer", "Account"))
        assertEquals("Are you sure you want to remove the account \"Issuer\"? This cannot be undone.",
            prompt("Issuer", ""))
        assertEquals("Are you sure you want to remove the account \"Account\"? This cannot be undone.",
            prompt("", "Account"))
        assertEquals("Are you sure you want to remove the account \"\"? This cannot be undone.",
            prompt("", ""))
    }

    @Test fun theRemovalQuestionIsWrittenOnceAndNamesWhatItAsks() {
        // The desktop's own dialog builds this question plus what confirming costs there, and the
        // shared surface renders it as is; the words live in one place so the three hosts cannot drift.
        assertEquals("Are you sure you want to remove the account \"Account\"? This cannot be undone.",
            VaultDeletePrompt.question("Account"))
        assertEquals(VaultDeletePrompt.question("Issuer"),
            screens.deleteEntry("Issuer", "").sections.single().rows.single().title)
        assertEquals(1, VaultDeletePrompt.question("alice").split("alice").size - 1)
        assertEquals(VaultDeletePrompt.question(""),
            screens.deleteEntry("", "").sections.single().rows.single().title)
        assertEquals("Delete", screens.deleteEntry("Issuer", "Account").confirmLabel)
    }

    @Test fun credentialFormsDoNotPreloadOrRetainPriorDrafts() {
        val draft = mapOf("current" to "old", "next" to "new", "confirmation" to "confirm")
        val rows = screens.passwordChange(draft).interactiveRows
        assertEquals(listOf("current", "next", "confirmation"), rows.map { it.key })
        assertEquals(listOf("old", "new", "confirm"), rows.map { it.value })
        assertTrue(rows.all { it.kind == "secure" })
        assertTrue(screens.passwordChange(emptyMap()).interactiveRows.all { it.value.isEmpty() })
        val biometric = screens.biometricEnable(mapOf("password" to "explicit"))
        assertEquals("explicit", biometric.interactiveRows.single().value)
        assertEquals("secure", biometric.interactiveRows.single().kind)
        assertEquals("Enable", biometric.confirmLabel)
    }

    @Test fun restoreAndEmailPreviewIsOptionalReadOnlyAndNotASecondAction() {
        for (email in listOf(false, true)) {
            val initial = if (email) screens.fairEmailImport(emptyMap()) else screens.restore(emptyMap())
            assertEquals(1, initial.interactiveRows.size)
            val draft = mapOf("password" to "supplied", "previewCount" to "12")
            val screen = if (email) screens.fairEmailImport(draft) else screens.restore(draft)
            assertEquals("supplied", screen.interactiveRows.single().value)
            val preview = screen.sections.single().rows.last()
            assertEquals("info", preview.kind)
            assertEquals("12", preview.value)
            assertEquals(if (email) "Accounts" else "Entries", preview.title)
        }
    }

    @Test fun pinAndCounterPreserveRawInputForAuthoritativeSaveValidation() {
        val pin = screens.pin(4, mapOf("pin" to "0123"))
        assertEquals("4", pin.sections.single().rows.first().value)
        assertEquals("0123", pin.interactiveRows.single().value)
        assertEquals("secure", pin.interactiveRows.single().kind)
        assertEquals("0", screens.counter(emptyMap()).interactiveRows.single().value)
        for (raw in listOf("", "-1", "18446744073709551615", "invalid"))
            assertEquals(raw, screens.counter(mapOf("counter" to raw)).interactiveRows.single().value)
    }

    @Test fun backupExportKeepsFullCopyAndPasswordExportExplicitlySeparate() {
        val state = screens.backupExport(mapOf("migrationPassword" to "recovery", "backupPassword" to "export", "backupConfirm" to "confirm"))
        val rows = state.sections.single().rows.associateBy { it.key }
        assertEquals("button", rows.getValue("vaultSnapshot").kind)
        assertEquals("button", rows.getValue("migrateVaultSnapshot").kind)
        assertEquals("recovery", rows.getValue("migrationPassword").value)
        assertEquals("export", rows.getValue("backupPassword").value)
        assertEquals("confirm", rows.getValue("backupConfirm").value)
        assertEquals("secure", rows.getValue("backupPassword").kind)
        assertFalse(state.interactiveRows.any { it.key == "migrationInfo" })
        assertEquals("Export", state.confirmLabel)
    }

    @Test fun tagProjectionCountsEntryMembershipAndPreservesUnknownSelectionText() {
        val state = screens.tags(listOf(listOf("b", "a", "a"), listOf("b", "c")), mapOf("tags" to " a, future, ,c "))
        val rows = state.sections.single().rows
        assertEquals(listOf("tags", "tag:a", "tag:b", "tag:c"), rows.map { it.key })
        assertEquals(listOf("1", "2", "1"), rows.drop(1).map { it.value })
        assertEquals(listOf(true, false, true), rows.drop(1).map { it.checked })
        assertEquals(" a, future, ,c ", rows.first().value)
        assertEquals(1, screens.tags(emptyList(), emptyMap()).interactiveRows.size)
    }
}
