package com.fairuniversal.offlineotp.ui.vault

import kotlin.test.*

/**
 * The rules `ui-foundation` holds outside a composition: the viewport auto-scroll, the mail choices and
 * the About copy.
 *
 * None of these draws anything, which is why they can be asserted here without a Compose runtime or a
 * device. Everything composable in this module stays a `desktopTest`/device/preview question.
 */
class SharedFrameRulesTest {
    @Test fun theDragScrollsOnlyNearTheEdgesOfTheViewport() {
        assertEquals(-12f, sharedVaultViewportScroll(10f, 0, 400))
        assertEquals(0f, sharedVaultViewportScroll(200f, 0, 400))
        assertEquals(12f, sharedVaultViewportScroll(390f, 0, 400))
    }

    @Test fun theScrollKeepsItsStepAndEdgeWhenAHostAsksForAnotherOne() {
        assertEquals(-4f, sharedVaultViewportScroll(10f, 0, 400, edgePx = 56f, stepPx = 4f))
        assertEquals(0f, sharedVaultViewportScroll(60f, 0, 400, edgePx = 40f))
        assertEquals(4f, sharedVaultViewportScroll(370f, 0, 400, edgePx = 40f, stepPx = 4f))
    }

    @Test fun theMailProtocolChoicesAreTheStoredValuesUnderTheirOwnWords() {
        assertEquals(listOf("0" to "IMAP", "1" to "POP3"), EMAIL_PROTOCOL_OPTIONS)
    }

    @Test fun theThirdEncryptionChoiceIsTheWordsTheHostSupplied() {
        assertEquals(
            listOf("0" to "SSL", "1" to "STARTTLS", "2" to "None (unencrypted)"),
            emailEncryptionOptions("None (unencrypted)")
        )
        // A host that translated the sentence hands over its own words; the values never change.
        assertEquals(
            listOf("0", "1", "2"),
            emailEncryptionOptions("Ohne Verschlüsselung").map { it.first }
        )
    }

    @Test fun everyAboutLinkIsAWholeAddressWithAnIdOfItsOwn() {
        assertTrue(AboutInfo.links.isNotEmpty())
        assertEquals(AboutInfo.links.size, AboutInfo.links.map { it.id }.distinct().size, "an About link id repeats")
        AboutInfo.links.forEach { link ->
            assertTrue(link.label.isNotEmpty())
            assertTrue(
                link.url.startsWith("https://") || link.url.startsWith("http://"),
                "${link.id} is not a whole address"
            )
            assertEquals(link.url, AboutInfo.url(link.id))
        }
        assertEquals("", AboutInfo.url("noSuchLink"))
    }

    @Test fun theAboutCopyNamesTheProjectAndItsLicence() {
        assertTrue(AboutInfo.description.contains("vault"))
        assertTrue(AboutInfo.copyright.contains("OfflineOTP"))
        assertTrue(AboutInfo.attribution.contains("MIT"))
        assertTrue(AboutInfo.thumbnailDisclaimer.isNotEmpty())
    }
}
