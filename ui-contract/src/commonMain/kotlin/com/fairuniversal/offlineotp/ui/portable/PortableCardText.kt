package com.fairuniversal.offlineotp.ui.portable

/**
 * The words a card draws for itself, and the one format of its counter line.
 *
 * These three labels were spelled three ways: the JVM hosts passed `VaultStrings` (which Android fills
 * from translated resources), the case where nothing printable is available fell back to an em dash in
 * this module, and the Apple host built its own counter line in Swift — `"Counter: \(entry.counter)"`,
 * with a colon and no way to translate it. So the same HOTP card read "Counter 42" on the phone and
 * "Counter: 42" on the iPhone, and an entry with no code said "No code yet" on the phone and "—" on the
 * iPhone.
 *
 * The labels live here so both adapters read them, [counter] is the only format of the counter line,
 * and `VaultStrings`' defaults are these constants — a host that translates them still overrides them,
 * but no host can invent a different shape.
 */
object PortableCardText {
    /** The value behind the three labels; a host assigns [PortableCardStrings.current] to translate them. */
    val strings: PortableCardStrings get() = PortableCardStrings.current

    /** Shown while an mOTP entry has no PIN, the only thing a PIN-less card can say. */
    val PIN_REQUIRED: String get() = strings.pinRequired

    /** Shown for an OTP entry whose code is not available yet. */
    val NO_CODE: String get() = strings.noCode

    /** The word the counter line starts with. */
    val COUNTER: String get() = strings.counter

    /** One format for the counter line: the label, a space, the counter. */
    fun counter(label: String, value: String): String = "$label $value"
}
