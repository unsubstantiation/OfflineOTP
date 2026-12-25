package com.fairuniversal.offlineotp.ui.portable

/**
 * The one tap rule every card follows. A configured mode decides whether a card tap exists at all,
 * and what it means:
 *
 *  * `REVEAL` toggles reveal.
 *  * `COPY`, `COPY_BACKGROUND` and `SEND_KEYSTROKES` use the code, so they exist only on a revealed
 *    card that has one; a concealed card does not become clickable just to do nothing.
 *  * `NOTHING` emits no key, and the card is not clickable. In particular it never prompts for an
 *    mOTP PIN, which stays available as its own command.
 */
object VaultCardTapProjection {
    /** The semantic command [mode] emits on a card, or null when the tap does not exist. */
    fun command(mode: PortableTapMode, canCopy: Boolean, revealed: Boolean): String? = when (mode) {
        PortableTapMode.REVEAL -> PortableCardCommands.REVEAL
        PortableTapMode.COPY -> if (canCopy && revealed) PortableCardCommands.COPY else null
        PortableTapMode.COPY_BACKGROUND -> if (canCopy && revealed) PortableCardCommands.COPY_BACKGROUND else null
        PortableTapMode.SEND_KEYSTROKES -> if (canCopy && revealed) PortableCardCommands.SEND_KEYSTROKES else null
        PortableTapMode.NOTHING -> null
    }

    /** Whether [mode] makes a tap exist on this card (the JVM transport-key presence rule). */
    fun isActive(mode: PortableTapMode, canCopy: Boolean, revealed: Boolean): Boolean =
        command(mode, canCopy, revealed) != null
}
