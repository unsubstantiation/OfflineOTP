package com.fairuniversal.offlineotp.ui.portable

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class VaultCardTapProjectionTest {
    @Test fun revealIsAlwaysATapAndCopyNeedsARevealedCardWithSomethingToCopy() {
        for (revealed in listOf(true, false)) for (canCopy in listOf(true, false)) {
            assertEquals(PortableCardCommands.REVEAL,
                VaultCardTapProjection.command(PortableTapMode.REVEAL, canCopy, revealed))
            assertEquals(PortableCardCommands.COPY.takeIf { canCopy && revealed },
                VaultCardTapProjection.command(PortableTapMode.COPY, canCopy, revealed))
            assertNull(VaultCardTapProjection.command(PortableTapMode.NOTHING, canCopy, revealed))
            for (mode in PortableTapMode.values()) assertEquals(
                VaultCardTapProjection.command(mode, canCopy, revealed) != null,
                VaultCardTapProjection.isActive(mode, canCopy, revealed), "$mode $canCopy $revealed")
        }
    }

    @Test fun portableCardsCarryTheProjectedTapKeys() {
        val card = PortableCard(0, "issuer", "account", "account", "123456", "", 15,
            revealed = true, canStep = false, hasCode = true, mark = "issuer", canCopy = true)
        fun content(mode: PortableTapMode, canCopy: Boolean = true, revealed: Boolean = true) = portableCardContent(
            card.copy(canCopy = canCopy, revealed = revealed),
            PortableVaultState.EMPTY.copy(tapSingleName = mode.name, tapDoubleName = mode.name),
            PortableCardLayout.DEFAULT,
        )
        assertEquals(PortableCardCommands.REVEAL, content(PortableTapMode.REVEAL).onTap)
        assertEquals(PortableCardCommands.REVEAL, content(PortableTapMode.REVEAL).onDoubleTap)
        assertEquals(PortableCardCommands.COPY, content(PortableTapMode.COPY).onTap)
        assertNull(content(PortableTapMode.COPY, canCopy = false).onTap)
        assertNull(content(PortableTapMode.COPY, revealed = false).onTap)
        assertEquals(PortableCardCommands.REVEAL, content(PortableTapMode.REVEAL, revealed = false).onTap)
        assertNull(content(PortableTapMode.NOTHING).onTap)
        assertNull(content(PortableTapMode.NOTHING).onDoubleTap)
    }
}
