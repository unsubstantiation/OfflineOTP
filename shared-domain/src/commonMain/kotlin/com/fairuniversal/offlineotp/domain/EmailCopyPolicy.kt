package com.fairuniversal.offlineotp.domain

/** Stable selectors, never translated labels or secret values. -1 denotes incoming credentials. */
object EmailCopyPolicy {
    fun selectors(incoming: Boolean, outgoing: List<Boolean>): List<Int> = buildList {
        if (incoming) add(-1)
        outgoing.forEachIndexed { index, present -> if (present) add(index) }
    }
    fun label(selector: Int, identityCount: Int): String = if (selector == -1) "Incoming password"
        else if (identityCount == 1) "Outgoing password" else "Outgoing #${selector + 1} password"
}
