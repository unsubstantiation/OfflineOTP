package com.fairuniversal.offlineotp.ui.portable

import kotlin.test.Test
import kotlin.test.assertEquals

class PortableCardWordingTest {
    private fun customPeriodCard() = PortableCard(
        index = 0,
        title = "Example",
        subtitle = "alice",
        concealedTitle = "alice",
        code = "123 456",
        previousCode = "",
        metadata = "TOTP",
        secondsLeft = 15,
        revealed = true,
        canStep = false,
        hasCode = true,
        mark = "Example",
        periodSeconds = 60,
        isOtp = true
    )

    @Test
    fun customPeriodUsesTheSameLocalizedFormatCatalogueAsOtherHosts() {
        val german = VaultWordingResolver.of("de").surface.card
        val arabic = VaultWordingResolver.of("ar").surface.card
        val fallback = VaultWordingResolver.of("zz").surface.card

        assertEquals("60 s", german.customPeriod(60))
        assertEquals("60 ثا", arabic.customPeriod(60))
        assertEquals("60 s", fallback.customPeriod(60))

        val arabicContent = portableCardContent(
            customPeriodCard(), PortableVaultState.EMPTY, PortableCardLayout.DEFAULT, arabic
        )
        assertEquals("60 ثا", arabicContent.customPeriodLabel)
    }

    @Test
    fun standardCardsHideThePeriodLabelButUnrevealedCustomPeriodsMatchJvmCards() {
        val words = VaultWordingResolver.of("ar").surface.card
        val standard = customPeriodCard().copy(periodSeconds = 30)
        val unrevealed = customPeriodCard().copy(revealed = false)

        assertEquals(null, portableCardContent(
            standard, PortableVaultState.EMPTY, PortableCardLayout.DEFAULT, words
        ).customPeriodLabel)
        assertEquals("60 ثا", portableCardContent(
            unrevealed, PortableVaultState.EMPTY, PortableCardLayout.DEFAULT, words
        ).customPeriodLabel)
    }
}
