package com.fairuniversal.offlineotp.ui.portable

/**
 * The keys a rendered vault card sends back to its host.
 *
 * A card is built by the contract or by a host's own frame adapter, and the key it emits is matched
 * against a `when`/`switch` in three hosts. The key was a bare string literal on both sides — built at
 * one end, re-spelled at the other — so a typo did not fail: the row rendered, the tap did nothing. This
 * is that vocabulary, named once.
 *
 * The set is a union, not a rule that every host answers every key: the phone has no drag handle so it
 * answers [MOVE_UP]/[MOVE_DOWN] from a different surface, and a host without a password copy answers
 * nothing for [COPY_PASSWORD]. What a host may not do is invent a key: `test_card_command_vocabulary.py`
 * checks each host's cases against [ALL].
 */
object PortableCardCommands {
    /** Hand over the entry's current code. */
    const val COPY = "copy"
    /** Copy the code and step aside, so the app it is for is in front. */
    const val COPY_BACKGROUND = "copyBackground"
    /** Hand the code to another app as typed text. */
    const val SEND_KEYSTROKES = "sendKeystrokes"
    const val COPY_ACCOUNT = "copyAccount"
    const val COPY_PASSWORD = "copyPassword"
    /** Toggle the revealed state. */
    const val REVEAL = "reveal"
    /** Request a PIN for an mOTP account. */
    const val PIN = "pin"
    /** Advance an HOTP counter and refresh. */
    const val STEP = "step"
    /** Edit the stored counter rather than stepping it (long press on [STEP]). */
    const val COUNTER = "counter"
    const val DETAILS = "details"
    const val EMAIL_DETAILS = "emailDetails"
    const val EDIT = "edit"
    const val DELETE = "delete"
    const val MOVE_UP = "moveUp"
    const val MOVE_DOWN = "moveDown"
    /** The confirm row a surface draws when it has one decision to make. */
    const val CONFIRM = "confirm"
    /** A single tap, when the host maps it to a card action. */
    const val TAP = "tap"
    /** A double tap, when the host maps it separately. */
    const val DOUBLE_TAP = "doubleTap"

    /** Every key a card or its action row may send. */
    val ALL: Set<String> = setOf(
        COPY, COPY_BACKGROUND, SEND_KEYSTROKES, COPY_ACCOUNT, COPY_PASSWORD, REVEAL, PIN, STEP, COUNTER, DETAILS,
        EMAIL_DETAILS, EDIT, DELETE, MOVE_UP, MOVE_DOWN, CONFIRM, TAP, DOUBLE_TAP
    )
}
