package com.fairuniversal.offlineotp.ui.portable

/**
 * Why the quick unlock — a fingerprint, a face, Windows Hello, a reader — did not open the vault.
 *
 * The six outcomes are the same on every build, and so is what each one means. A host maps its own
 * platform type (Android's `BiometricError`, the iPhone's `BiometricKeyError`, the desktop's
 * provider result) onto one of these and asks [QuickUnlockPolicy]; it never decides by itself.
 */
enum class QuickUnlockFailure {
    /** No sensor, or the platform forbids the shortcut on this device. */
    UNAVAILABLE,

    /** The sensor is there but nothing is enrolled on this device. */
    NOT_ENROLLED,

    /** The person dismissed the prompt, or chose the password instead. */
    CANCELLED,

    /** Too many failed attempts; the platform insists on its own passcode first. */
    LOCKED_OUT,

    /** The platform refused for another reason: a finger that did not match, a prompt that died. */
    FAILED,

    /** No key is filed for this vault any more — removed, or invalidated by a changed enrollment. */
    MISSING
}

/** Whether the lock page still offers the quick unlock after [QuickUnlockFailure]. */
enum class QuickUnlockOffer {
    /** Something can still answer: the person may simply tap the button again. */
    KEEP,

    /** Nothing on this device can answer any more; the button would only fail again. */
    WITHDRAW
}

/**
 * One rule for the quick unlock's outcome, on every build.
 *
 * Two things used to be decided per host, and both were wrong somewhere:
 *
 * 1. **What happens after a failed quick unlock.** Android's unlock page kept the page and then the
 *    frame read the page's eventual cancellation as a dead end — "Authentication failed. Closing
 *    OfflineOTP." — so a dismissible fingerprint prompt could cost the person the app, and a
 *    cancelled optional enrollment threw away a password that had already opened the vault. A failed
 *    quick unlock is a failed *attempt*: the vault is untouched, nothing was derived, no key left the
 *    platform. The page stays, the sentence is shown, and the password field is right there — which
 *    is exactly what [UnlockRetryPolicy] already says about [UnlockFailureKind.BIOMETRIC_FAILED].
 * 2. **Whether the button is offered again.** That is [QuickUnlockOffer], not a second `when` per
 *    host: a cancellation, a lockout or a refusal keeps it (the person retries), while a device that
 *    cannot answer and a record that is gone withdraw it (retrying cannot succeed, and on Android and
 *    iOS the stale key is deleted at the same moment).
 *
 * The sentences are the shared catalogue's ([VaultFailureStrings.quickUnlock]), so the three hosts
 * show the same words; a translated resource on Android is a face of that sentence, never a second
 * sentence.
 */
class QuickUnlockPolicy(
    private val strings: VaultFailureStrings = VaultFailureStrings(),
    private val retries: UnlockRetryPolicy = UnlockRetryPolicy(strings)
) {
    /**
     * What the unlock page does with [failure]. Always [UnlockPageFate.STAY]: the shared retry rule
     * is what answers, and every quick-unlock outcome is a retryable attempt.
     */
    fun fate(failure: QuickUnlockFailure): UnlockPageFate = retries.fate(kind(failure))

    /** True when the person may simply try again on the same page. */
    fun retryable(failure: QuickUnlockFailure): Boolean = fate(failure) == UnlockPageFate.STAY

    /** Whether the lock page keeps offering the shortcut after [failure]. */
    fun offer(failure: QuickUnlockFailure): QuickUnlockOffer = when (failure) {
        QuickUnlockFailure.CANCELLED,
        QuickUnlockFailure.LOCKED_OUT,
        QuickUnlockFailure.FAILED -> QuickUnlockOffer.KEEP

        QuickUnlockFailure.UNAVAILABLE,
        QuickUnlockFailure.NOT_ENROLLED,
        QuickUnlockFailure.MISSING -> QuickUnlockOffer.WITHDRAW
    }

    /** The page-level kind this outcome is, for [UnlockRetryPolicy]. */
    fun kind(failure: QuickUnlockFailure): UnlockFailureKind = when (failure) {
        QuickUnlockFailure.UNAVAILABLE,
        QuickUnlockFailure.NOT_ENROLLED,
        QuickUnlockFailure.CANCELLED,
        QuickUnlockFailure.LOCKED_OUT,
        QuickUnlockFailure.FAILED,
        QuickUnlockFailure.MISSING -> UnlockFailureKind.BIOMETRIC_FAILED
    }

    /** The sentence the page shows for [failure], in the shared English. */
    fun message(failure: QuickUnlockFailure): String = strings.quickUnlock(failure)

    /**
     * Whether this device should offer the shortcut at all: it is baked in only when the platform
     * can answer now *and* a key is filed for this vault. A device that can enroll (but has nothing
     * filed yet) is a separate question — [canEnroll] — because the lock page offers the choice
     * instead of the button.
     */
    fun offered(available: Boolean, keyFiled: Boolean): Boolean = available && keyFiled

    /** Whether the lock page offers the setup choice: the platform can answer, nothing is filed. */
    fun canEnroll(available: Boolean, keyFiled: Boolean): Boolean = available && !keyFiled

    override fun toString() = "QuickUnlockPolicy(redacted)"

    companion object {
        /** The default policy; a host with translated words passes its own catalogue face. */
        val shared: QuickUnlockPolicy = QuickUnlockPolicy()
    }
}
