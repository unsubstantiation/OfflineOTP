package com.fairuniversal.offlineotp.ui.portable

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class VaultCardRenderProjectionTest {
    private fun code(revealed: Boolean) = VaultCardCodeProjection.from(VaultCardCodeFacts(
        token = "123 456", previousToken = "654 321", revealed = revealed, isOtp = true,
        pinRequired = false, hasCounter = false, countdownEligible = true,
        progress = .5f, remainingSeconds = 15, expiring = false))
    private val layout = VaultCardLayoutFacts(42f, false, null, 1, 12, codeBelowIdentity = false)
    private val actions = VaultCardInteractionFacts("tap", null, emptyList())

    @Test fun hideIssuerConcealsBothNamedArtworkAndTileSeed() {
        val concealed = VaultCardRenderProjection.project(
            VaultCardIdentityFacts("account", "", false, true, true, true, "Secret Brand", "account"),
            layout, VaultCardDetailFacts(), code(false), actions)
        assertTrue(concealed.showThumbnail)
        assertEquals("", concealed.thumbnailName)
        assertEquals("account", concealed.tileSeed)
        assertEquals("••• •••", concealed.token)
        assertNull(concealed.previousToken)
        val shown = VaultCardRenderProjection.project(
            VaultCardIdentityFacts("brand", "account", true, true, true, true, "Secret Brand", "account"),
            layout, VaultCardDetailFacts(), code(true), actions)
        assertEquals("Secret Brand", shown.thumbnailName)
        assertEquals("Secret Brand", shown.tileSeed)
        assertEquals("123 456", shown.token)
        assertEquals("654 321", shown.previousToken)
    }

    @Test fun hiddenDetailsAndHostFallbacksAreExplicit() {
        val identity = VaultCardIdentityFacts("title", "", false, true, false, false, "", "account", "title", true)
        val details = VaultCardDetailFacts(detailLabel = "hidden", revealedContent = "private", counterText = "Counter 7")
        val projected = VaultCardRenderProjection.project(identity, layout, details, code(false), actions)
        assertFalse(projected.showThumbnail)
        assertEquals("title", projected.tileSeed)
        assertNull(projected.revealedContent)
        assertNull(projected.detailLabel)
        assertNull(projected.counterText)
        assertEquals("VaultCardIdentityFacts(redacted)", identity.toString())
        assertEquals("VaultCardDetailFacts(redacted)", details.toString())
    }
}
