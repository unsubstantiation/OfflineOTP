package com.fairuniversal.offlineotp.ui.portable

import kotlin.test.*

/**
 * The vault page's words, asserted for every target — including the two iOS ones, where nothing else
 * in this repository can run.
 */
class PortableVaultWordingTest {

    @Test
    fun theTagRuleReadsTheStoredSpelling() {
        assertEquals("Rule: Any tag", PortableVaultWording.tagRule("OR"))
        assertEquals("Rule: All tags", PortableVaultWording.tagRule("AND"))
        assertEquals("Rule: One tag", PortableVaultWording.tagRule("SINGLE"))
        // An unknown spelling reads as the default rule rather than as nothing.
        assertEquals("Rule: Any tag", PortableVaultWording.tagRule(""))
    }

    @Test
    fun aCountIsOnlyShownWhenThereIsOne() {
        assertEquals("work (4)", PortableVaultWording.counted("work", 4))
        assertEquals("work", PortableVaultWording.counted("work", 0))
        assertEquals("work", PortableVaultWording.counted("work", -1))
    }

    @Test
    fun aCardIsNeverNameless() {
        assertEquals("GitHub", PortableVaultWording.cardTitle(issuer = "GitHub", label = "alice"))
        assertEquals("alice", PortableVaultWording.cardTitle(issuer = "", label = "alice"))
        assertEquals("Untitled entry", PortableVaultWording.cardTitle(issuer = "", label = ""))
    }

    @Test
    fun aConcealedCardShowsTheLabelItHides() {
        assertEquals("alice", PortableVaultWording.concealedTitle(label = "alice"))
        assertEquals("Concealed", PortableVaultWording.concealedTitle(label = ""))
    }

    @Test
    fun theUntaggedKeyIsNotTheWordItDraws() {
        assertEquals("", PortableVaultWording.UNTAGGED_KEY)
        assertEquals("Untagged", PortableVaultWording.UNTAGGED)
    }
}
