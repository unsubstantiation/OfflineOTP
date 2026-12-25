package com.fairuniversal.offlineotp.ui.portable

/** One immutable render snapshot. Contains only already-authorized display values, never entries,
 * keys or session authority. Do not save/serialize frames; immutable strings cannot be zeroized.
 */
class VaultCardContent(
    val title: String,
    val subtitle: String = "",
    val revealed: Boolean = false,
    val showThumbnail: Boolean = true,
    val thumbnailName: String = "",
    val tileSeed: String = title,
    val thumbnailSizeDp: Float = 42f,
    val scrollLabels: Boolean = false,
    val labelSizeSp: Int? = null,
    val labelMaxLines: Int = 1,
    val verticalPaddingDp: Int = 12,
    val outerVerticalPaddingDp: Int = 0,
    val codeBelowIdentity: Boolean = false,
    val showCodeArea: Boolean = false,
    val customPeriodLabel: String? = null,
    val detailLabel: String? = null,
    val revealedContent: String? = null,
    val isNote: Boolean = false,
    token: String? = null,
    val tokenVisible: Boolean = false,
    val expiring: Boolean = false,
    previousToken: String? = null,
    val showCountdown: Boolean = false,
    val progress: Float = 0f,
    val remainingSeconds: Int = 0,
    val showSecondsText: Boolean = true,
    val pinRequired: Boolean = false,
    val pinRequiredLabel: String = PortableCardText.PIN_REQUIRED,
    val counterText: String? = null,
    val noCodeLabel: String = PortableCardText.NO_CODE,
    val onTap: String? = null,
    val onDoubleTap: String? = null,
    val actions: List<VaultCardCommand> = emptyList()
) {
    /**
     * The one concealment rule. A card that is not visible shows [MASK_CHARACTER] where each
     * character of its code was, keeping the grouping spaces, so the shape of the code is the same
     * on every host and the digits are never in the frame's rendered text.
     *
     * This used to be two rules plus a literal: the JVM frame adapter pre-masked with its own
     * character, and the Apple adapter substituted the fixed string `"••• •••"`, so a concealed
     * 8-digit code read `•• ••• •••` on the desktop and six dots on the iPhone.
     */
    val token: String? = token?.let { value ->
        if (tokenVisible) value else mask(value)
    }
    val previousToken: String? = previousToken?.takeIf { tokenVisible }
    override fun toString() = "VaultCardContent(redacted)"

    companion object {
        /** U+2022, which the bundled Inter typeface (every build) provides. */
        const val MASK_CHARACTER = '\u2022'

        /** The shape of a code without its characters. */
        fun mask(code: String): String =
            code.map { if (it == ' ') ' ' else MASK_CHARACTER }.joinToString("")

        /**
         * Whether a card reserves its code row — the one gate both adapters use.
         *
         * A card with a code keeps the row while it is collapsed, showing the mask, so the card does
         * not change height when it is revealed. A card with nothing to mask gets the row only once it
         * is revealed, and then for a reason: an OTP entry whose code is not available yet ("No code
         * yet"), an mOTP entry waiting for its PIN, or an HOTP counter line.
         *
         * The two adapters had a version each. The JVM one asked "is this an OTP row" and so printed
         * the no-code line on a collapsed card and the PIN hint before the card was revealed; the Apple
         * one asked "did a code get computed" and so showed nothing at all on a revealed TOTP entry
         * whose code was momentarily unavailable.
         */
        fun showsCodeArea(hasCode: Boolean, isOtp: Boolean, revealed: Boolean,
                          pinRequired: Boolean, hasCounter: Boolean): Boolean =
            hasCode || (revealed && (isOtp || pinRequired || hasCounter))
    }
}
class VaultCardCommand(val key: String, val label: String, val description: String,
    val enabled: Boolean = true, val longPress: String? = null) {
    override fun toString() = "VaultCardCommand(redacted)"
}

/** Gesture metadata only, confined to the UI executor. No optimistic repeated writes: wait for the
 * exact requested order or cancel when a host publishes a different order/filter/session.
 */
class VaultDragSession {
    var held: Long? = null; private set
    private var order: List<Long> = emptyList()
    private var awaiting: List<Long>? = null
    private var expected: List<Long>? = null
    val waiting: Boolean get() = awaiting != null
    fun start(id: Long, order: List<Long>): Boolean {
        cancel()
        if (id !in order || order.distinct().size != order.size) return false
        held = id; this.order = order.toList(); return true
    }
    fun adopt(current: List<Long>): Boolean {
        if (held == null) return false
        if (awaiting != null) {
            if (current == awaiting) return false
            if (current != expected) { cancel(); return false }
            order = current.toList(); awaiting = null; expected = null
        }
        if (current != order) { cancel(); return false }
        return true
    }
    fun request(direction: Int, current: List<Long>): Boolean {
        if (direction !in listOf(-1, 1) || !adopt(current)) return false
        val index = current.indexOf(held)
        if (index < 0 || index + direction !in current.indices) return false
        val next = current.toMutableList()
        next[index] = current[index + direction]; next[index + direction] = current[index]
        awaiting = current.toList(); expected = next
        return true
    }
    fun cancel() { held = null; order = emptyList(); awaiting = null; expected = null }
    override fun toString() = "VaultDragSession(redacted)"
}

/** UI delivery token, not vault authority. Replacing an index-addressed Apple frame invalidates
 * callbacks from old frames; closing is terminal. Hosts still check live session/entry identity.
 */
class VaultFrameDelivery {
    private var epoch = 0L
    private var closed = false
    private var published = false
    fun publish(): Long { if (!closed) { epoch++; published = true }; return epoch }
    fun current(ticket: Long): Boolean = !closed && published && ticket > 0 && ticket == epoch
    fun invalidate() { epoch++; published = false }
    fun close() { closed = true; invalidate() }
}
