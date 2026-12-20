package com.fairuniversal.offlineotp.domain

/**
 * How long a copied secret stays on a pasteboard before this app scrubs it: one rule, stated once
 * for every host that copies a secret.
 *
 * The JVM lease (`ExpiringClipboard` in `:jvm-adapters`) schedules its scrub at [EXPIRY_MILLIS]; the native
 * pasteboard bridges bound their OS expiry with [EXPIRY_SECONDS] (`PortableClipboardPolicy` in
 * `:ui-contract`). Both are aliases of these values, so the phone, the desktop and the iPhone
 * cannot disagree about how long a copied password lingers. What no host can promise is that the
 * platform honours the scrub: clearing is best effort against an OS clipboard this app does not
 * own.
 */
object ClipboardPolicy {
    /** Thirty seconds, in the scheduler units the JVM lease posts with. */
    const val EXPIRY_MILLIS: Long = 30_000L

    /** The same bound in the epoch-seconds units the native pasteboard APIs take. */
    const val EXPIRY_SECONDS: Double = 30.0
}
