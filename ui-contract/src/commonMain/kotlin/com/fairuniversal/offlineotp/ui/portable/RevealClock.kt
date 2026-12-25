package com.fairuniversal.offlineotp.ui.portable

/**
 * How long each revealed card has been open, for every build.
 *
 * Whether a card is revealed is vault data (`details_visible`), which the host owns and persists. This
 * decides only when the configured timeout withdraws it again: the host asks once per frame and hides
 * the ids it is given. The desktop, the iPhone and the phone each had their own copy of this decision,
 * and the phone's never ran, so its timeout setting did nothing.
 *
 * Keys are the host's own opaque card ids; no entry, secret or storage is held here. UI-thread confined.
 */
class RevealClock {
    private val openedAt = HashMap<Long, Long>()

    /** Restarts one card's allowance at the moment the user revealed it. */
    fun opened(id: Long, nowMillis: Long) { openedAt[id] = nowMillis }

    /**
     * One tick: the revealed cards whose time is up.
     *
     * A card seen for the first time starts its allowance now, which is what a card restored or
     * unlocked as revealed gets. [held] is the card an open editor or dialog belongs to: hiding it would
     * discard what the user is doing, so its allowance starts again once that closes. A clock set backwards restarts
     * the allowance instead of extending it.
     */
    fun expired(revealed: List<Long>, timeoutSeconds: Int, nowMillis: Long, held: Long? = null): List<Long> {
        val timeoutMillis = PortableTapMode.normalizeRevealTimeoutSeconds(timeoutSeconds) * 1000L
        if (timeoutMillis <= 0) { openedAt.clear(); return emptyList() }
        openedAt.keys.retainAll(revealed.toSet())
        return revealed.filter { id ->
            val opened = openedAt[id]
            if (opened == null || id == held || nowMillis < opened) { openedAt[id] = nowMillis; false }
            else nowMillis - opened >= timeoutMillis
        }
    }

    fun clear() { openedAt.clear() }

    override fun toString() = "RevealClock(${openedAt.size} open)"
}
