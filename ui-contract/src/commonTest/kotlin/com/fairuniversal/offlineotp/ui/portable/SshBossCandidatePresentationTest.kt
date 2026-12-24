package com.fairuniversal.offlineotp.ui.portable

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SshBossCandidatePresentationTest {
    @Test fun allCandidateRowsUseSanitizedBoundedNamesAndCatalogueKindFormatting() {
        val words = VaultSshBossStrings(candidateLabel = { kind, name -> "$kind:$name" })
        assertEquals("SSH_KEY:host — alice", SshBossCandidatePresentation.label("SSH_KEY", "host", "alice", words))
        assertEquals("host", SshBossCandidatePresentation.name("host", "host"))
        val name = SshBossCandidatePresentation.name("host\u202E", "alice\nother")
        assertFalse(name.contains('\u202E')); assertFalse(name.contains('\n'))
        assertTrue(SshBossCandidatePresentation.name("", "x".repeat(1000)).length <= 256)
        assertEquals(VaultSentences.operations.credentialFallback, SshBossCandidatePresentation.name("", ""))
        val surfaces = VaultSshBossSurfaces().also { it.strings = words }
        val candidate = PortableInterchangeCandidate(7, "SSH_KEY", "alice\u202E")
        assertEquals("SSH_KEY:alice", surfaces.exportScreen(listOf(candidate), listOf("7"), emptyMap())
            .sections.flatMap { it.rows }.first().title)
        assertEquals("SSH_KEY:alice", surfaces.importScreen(listOf(candidate), listOf("7"), "", "")
            .sections.flatMap { it.rows }.last().title)
    }
}
