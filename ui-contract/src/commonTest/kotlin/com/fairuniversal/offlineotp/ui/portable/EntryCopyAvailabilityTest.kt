package com.fairuniversal.offlineotp.ui.portable

import kotlin.test.*

class EntryCopyAvailabilityTest {
    private fun keys(summary: PortableEntrySummary) = VaultOperationSurfaces().copySelect(summary)
        .sections.flatMap { it.rows }.map { it.key }

    @Test fun concealedSshCopyCommandsNeedAvailabilityNotPrivateMaterial() {
        val summary = PortableEntrySummary().apply {
            kind = "SSH_KEY"; index = 3; hasSshPrivateKey = true; hasSshPassword = true
        }
        assertEquals("", summary.sshPrivateKey)
        assertEquals("", summary.sshPassword)
        assertEquals(listOf("copyPrivate:3", "copySshPassword:3"), keys(summary))
        summary.hasSshPrivateKey = false
        summary.hasSshPassword = false
        assertTrue(keys(summary).isEmpty())
    }
    @Test fun concealedPasswordCommandsNeedNoColumnValues() {
        val summary = PortableEntrySummary().apply {
            kind = "PASSWORD"; index = 4
            passwordColumns = listOf(PortableEntryColumn("username", ""), PortableEntryColumn("password", ""))
            hasPasswordValue = true; hasUsernameValue = true
        }
        assertTrue(summary.passwordColumns.all { it.value.isEmpty() })
        assertEquals(listOf("copyPassword:4", "copyUsername:4"), keys(summary))
        summary.hasPasswordValue = false
        assertEquals(listOf("copyUsername:4"), keys(summary))
    }
    @Test fun revealedAdaptersCanStillProvideValuesWithoutSeparateFlags() {
        val summary = PortableEntrySummary().apply {
            kind = "PASSWORD"; revealed = true
            passwordColumns = listOf(PortableEntryColumn(" Password ", "value"))
        }
        assertTrue(summary.canCopyPassword)
        assertFalse(summary.canCopyUsername)
        summary.kind = "SSH_KEY"
        summary.sshPrivateKey = "value"
        assertTrue(summary.canCopySshPrivateKey)
    }
}
