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
    @Test fun theDragAsksToScrollOnlyNearTheEdgesOfTheViewport() {
        // The ask ramps from zero at the zone boundary to a whole step direction at the viewport
        // edge, so a finger resting just inside the zone asks for a crawl instead of a bolt.
        assertEquals(0f, sharedVaultViewportPull(56f, 0, 400))
        assertEquals(-0.5f, sharedVaultViewportPull(28f, 0, 400))
        assertEquals(-1f, sharedVaultViewportPull(-4f, 0, 400))
        assertEquals(0f, sharedVaultViewportPull(200f, 0, 400))
        assertEquals(0.5f, sharedVaultViewportPull(372f, 0, 400))
        assertEquals(1f, sharedVaultViewportPull(404f, 0, 400))
    }

    @Test fun theAskKeepsItsEdgeWhenAHostAsksForAnotherOne() {
        assertEquals(0f, sharedVaultViewportPull(60f, 0, 400, edgePx = 40f))
        assertEquals(0f, sharedVaultViewportPull(340f, 0, 400, edgePx = 40f))
        assertEquals(0.25f, sharedVaultViewportPull(370f, 0, 400, edgePx = 40f))
        assertEquals(1f, sharedVaultViewportPull(410f, 0, 400, edgePx = 40f))
    }

    @Test fun theStepIsASpeedNotAHop() {
        // Two and a half card heights a second at the very edge: a 125ms frame of a 100px card is
        // 31.25px however often the host draws, and twice the time is twice the distance.
        assertEquals(-31.25f, sharedVaultViewportScroll(-1f, 100f, 125L, 1000L, 0L, maxStepMs = 500L))
        assertEquals(-62.5f, sharedVaultViewportScroll(-1f, 100f, 250L, 1000L, 0L, maxStepMs = 500L))
        // A stalled frame cannot spend more time than maxStepMs, so a hitch is not a jump.
        assertEquals(
            sharedVaultViewportScroll(-1f, 100f, 64L, 1000L, 0L),
            sharedVaultViewportScroll(-1f, 100f, 5_000L, 1000L, 0L)
        )
        // A taller card travels further for the same reading speed; nothing moves outside the zone.
        assertEquals(-62.5f, sharedVaultViewportScroll(-1f, 200f, 125L, 1000L, 0L, maxStepMs = 500L))
        assertEquals(0f, sharedVaultViewportScroll(0f, 100f, 125L, 1000L, 0L))
        assertEquals(0f, sharedVaultViewportScroll(1f, 100f, 0L, 1000L, 0L))
    }

    @Test fun aPointerMustRestInTheZoneBeforeAnythingMoves() {
        // Nothing at all before the dwell is spent — which is what stops a drag that merely ends
        // near an edge from scrolling — and then the speed eases in rather than starting at full.
        assertEquals(0f, sharedVaultViewportScroll(-1f, 100f, 125L, 0L, 0L))
        assertEquals(0f, sharedVaultViewportScroll(-1f, 100f, 125L, 199L, 0L))
        assertEquals(0f, sharedVaultViewportScroll(-1f, 100f, 125L, 200L, 0L))
        assertEquals(-15.625f, sharedVaultViewportScroll(-1f, 100f, 125L, 350L, 0L, maxStepMs = 500L))
        assertEquals(-31.25f, sharedVaultViewportScroll(-1f, 100f, 125L, 500L, 0L, maxStepMs = 500L))
    }

    @Test fun aSwapPausesTheViewportBeforeTheNextRowIsCarried() {
        assertEquals(0f, sharedVaultViewportScroll(1f, 100f, 125L, 1000L, 1L))
        assertEquals(0f, sharedVaultViewportScroll(1f, 100f, 125L, 1000L, 139L))
        assertEquals(31.25f, sharedVaultViewportScroll(1f, 100f, 125L, 1000L, 140L, maxStepMs = 500L))
    }

    @Test fun theDragClockForgetsATiredPointerAndCountsASwap() {
        val clock = VaultDragScrollClock()
        clock.advance(16L, inZone = true)
        clock.advance(16L, inZone = true)
        assertEquals(32L, clock.zoneMs)
        // Leaving the zone starts the rest over, so re-entering it must dwell again.
        clock.advance(16L, inZone = false)
        assertEquals(0L, clock.zoneMs)
        // No swap yet, nothing to settle: 0 means "this drag has not moved a row".
        assertEquals(0L, clock.settleMs)
        clock.swapped()
        clock.advance(16L, inZone = true)
        assertEquals(17L, clock.settleMs)
        clock.reset()
        assertEquals(0L, clock.zoneMs)
        assertEquals(0L, clock.settleMs)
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
