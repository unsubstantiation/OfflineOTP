package com.fairuniversal.offlineotp.ui.portable

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class VaultCardTapProjectionTest {
    @Test fun revealAndCopyGateOnCopyableAndNothingEmitsNoTap() {
        assertEquals(PortableCardCommands.REVEAL, VaultCardTapProjection.command(PortableTapMode.REVEAL, canCopy = true))
        assertEquals(PortableCardCommands.REVEAL, VaultCardTapProjection.command(PortableTapMode.REVEAL, canCopy = false))
        assertEquals(PortableCardCommands.COPY, VaultCardTapProjection.command(PortableTapMode.COPY, canCopy = true))
        assertNull(VaultCardTapProjection.command(PortableTapMode.COPY, canCopy = false))
        assertNull(VaultCardTapProjection.command(PortableTapMode.NOTHING, canCopy = true))
        assertNull(VaultCardTapProjection.command(PortableTapMode.NOTHING, canCopy = false))
    }

    @Test fun activityIsExactlyCommandPresence() {
        for (mode in PortableTapMode.values()) {
            for (canCopy in listOf(true, false)) {
                assertEquals(
                    VaultCardTapProjection.command(mode, canCopy) != null,
                    VaultCardTapProjection.isActive(mode, canCopy),
                    "$mode canCopy=$canCopy",
                )
            }
        }
        assertTrue(VaultCardTapProjection.isActive(PortableTapMode.REVEAL, canCopy = false))
        assertFalse(VaultCardTapProjection.isActive(PortableTapMode.COPY, canCopy = false))
    }

    @Test fun portableCardsCarryTheProjectedTapKeys() {
        val card = PortableCard(0, "issuer", "account", "account", "123456", "", "TOTP", 15,
            revealed = true, canStep = false, hasCode = true, mark = "issuer", canCopy = true)
        fun content(mode: PortableTapMode, canCopy: Boolean = true) = portableCardContent(
            if (canCopy) card else card.copy(canCopy = false),
            PortableVaultState.EMPTY.copy(tapSingleName = mode.name, tapDoubleName = mode.name),
            PortableCardLayout.DEFAULT,
        )
        assertEquals(PortableCardCommands.REVEAL, content(PortableTapMode.REVEAL).onTap)
        assertEquals(PortableCardCommands.REVEAL, content(PortableTapMode.REVEAL).onDoubleTap)
        assertEquals(PortableCardCommands.COPY, content(PortableTapMode.COPY).onTap)
        assertNull(content(PortableTapMode.COPY, canCopy = false).onTap)
        assertNull(content(PortableTapMode.NOTHING).onTap)
        assertNull(content(PortableTapMode.NOTHING).onDoubleTap)
    }
}
