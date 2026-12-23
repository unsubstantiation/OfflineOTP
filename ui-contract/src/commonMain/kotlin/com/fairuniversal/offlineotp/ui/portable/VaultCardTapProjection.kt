package com.fairuniversal.offlineotp.ui.portable

/**
 * The one tap rule every card adapter applies (docs/ui-convergence-plan.md, DV-05).
 *
 * A configured tap mode decides whether a card tap exists at all, and what it means:
 *
 *  * `REVEAL` — the tap toggles reveal, on every build.
 *  * `COPY` — the tap copies, but only on a card that has something copyable; a card with
 *    nothing to copy does not become clickable just to do nothing.
 *  * `NOTHING` — no tap key is emitted and the card is not clickable. In particular a tap in
 *    this mode never prompts for an mOTP PIN: the PIN remains available as its own command
 *    wherever the card offers one. (Android's Compose path used to do exactly that through
 *    the legacy tap dispatch; the shared renderer now never delivers the tap.)
 *
 * JVM hosts keep the `tap`/`doubleTap` transport keys instead of the semantic ones: their
 * dispatch re-reads the mode inside the host's own guard (Android's generation-checked
 * frame dispatch, the presenter's), which is also where Android's two specialised stored
 * modes (`COPY_BACKGROUND`, `SEND_KEYSTROKES` — DV-16) are performed. Those spellings fold
 * to `COPY` in this model (`PortableTapMode.fromName`), so the *presence* rule above is
 * shared while the specialised gesture itself stays an Android capability. Exactly which
 * key is emitted is therefore host transport; whether a tap exists, and the semantic
 * command it stands for on portable hosts, is this projection's alone.
 */
object VaultCardTapProjection {
    /** The semantic command [mode] emits on a card, or null when the tap does not exist. */
    fun command(mode: PortableTapMode, canCopy: Boolean): String? = when (mode) {
        PortableTapMode.REVEAL -> PortableCardCommands.REVEAL
        PortableTapMode.COPY -> if (canCopy) PortableCardCommands.COPY else null
        PortableTapMode.NOTHING -> null
    }

    /** Whether [mode] makes a tap exist on this card (the JVM transport-key presence rule). */
    fun isActive(mode: PortableTapMode, canCopy: Boolean): Boolean = command(mode, canCopy) != null
}
