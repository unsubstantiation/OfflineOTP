package com.fairuniversal.offlineotp.ui.portable

import kotlin.test.*

/**
 * The vault page's words, asserted for every target — including the two iOS ones, where nothing else
 * in this repository can run.
 */
class PortableVaultWordingTest {



    @Test
    fun aCountIsOnlyShownWhenThereIsOne() {
        assertEquals("OTP (4)", PortableVaultWording.counted("OTP", 4))
        assertEquals("OTP", PortableVaultWording.counted("OTP", 0))
        assertEquals("OTP", PortableVaultWording.counted("OTP", -1))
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


}
