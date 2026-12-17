package com.fairuniversal.offlineotp.ui.portable

/**
 * Why an unlock attempt did not open the vault.
 *
 * A host maps its own failure type onto one of these and asks [UnlockRetryPolicy] what happens next,
 * instead of deciding by itself. The kinds carry no platform type, no exception and no secret: only
 * the distinction the page's fate depends on.
 */
enum class UnlockFailureKind {
    /** The password typed does not open this vault. */
    WRONG_PASSWORD,

    /** The fingerprint or face prompt failed, was cancelled, or was locked out. */
    BIOMETRIC_FAILED,

    /** The enrolled hardware key did not answer or did not match. */
    HARDWARE_FAILED,

    /** The attempt could not even be evaluated (a worker threw, a handoff failed). */
    INTERNAL,

    /** There is nothing to authenticate against: no stored verifier, or a migration that cannot run. */
    CREDENTIALS_MISSING,

    /** The vault file or its configuration cannot be read, so no password could open it. */
    VAULT_UNREADABLE
}

/** What the unlock page does with a failed attempt. */
enum class UnlockPageFate {
    /** Keep the page: clear the field, show the sentence, let the person try again. */
    STAY,

    /** Nothing on this page can succeed; the host may leave it (and close, where it owns the app). */
    END
}

/**
 * One rule for a failed unlock attempt, on every build.
 *
 * A wrong password, a fingerprint or a face that did not match (or was cancelled, or is locked out),
 * a hardware key that did not answer, and an attempt that could not be evaluated at all all mean the
 * same thing: **the vault is untouched**. Nothing was revoked, no key was derived, no session
 * started — so the page stays up, the field is cleared and the sentence is shown again, and the
 * person gets as many attempts as they like.
 *
 * Before this value the three builds each decided for themselves, and they disagreed. Android's
 * authentication activity finished on a rejected password, and its frame read the resulting
 * cancellation as a terminal failure — "Authentication failed. Closing OfflineOTP." — so one typo
 * closed the app, while the desktop and the iPhone kept the page. The error was treating "this
 * attempt failed" as "this person may not try". Only two outcomes can honestly end the page:
 * [UnlockFailureKind.CREDENTIALS_MISSING], where there is no verifier left to type a password
 * against, and [UnlockFailureKind.VAULT_UNREADABLE], where the file itself cannot be opened.
 *
 * The sentences come from the shared catalogue ([VaultFailureStrings]), so the three hosts show the
 * same words. A host that translates them itself resolves its own resources against
 * [message]; the translation is a face over this decision, never a second decision.
 */
class UnlockRetryPolicy(
    private val strings: VaultFailureStrings = VaultFailureStrings()
) {
    /** Whether the page stays up after [failure]. */
    fun fate(failure: UnlockFailureKind): UnlockPageFate = when (failure) {
        UnlockFailureKind.WRONG_PASSWORD,
        UnlockFailureKind.BIOMETRIC_FAILED,
        UnlockFailureKind.HARDWARE_FAILED,
        UnlockFailureKind.INTERNAL -> UnlockPageFate.STAY

        UnlockFailureKind.CREDENTIALS_MISSING,
        UnlockFailureKind.VAULT_UNREADABLE -> UnlockPageFate.END
    }

    /** True when the person may simply try again on the same page. */
    fun retryable(failure: UnlockFailureKind): Boolean = fate(failure) == UnlockPageFate.STAY

    /** The sentence the page shows for [failure], in the shared English. */
    fun message(failure: UnlockFailureKind): String = when (failure) {
        UnlockFailureKind.HARDWARE_FAILED -> strings.unlock(VaultOpenFailureKind.HARDWARE)
        UnlockFailureKind.VAULT_UNREADABLE -> strings.unlock(VaultOpenFailureKind.CORRUPT)
        UnlockFailureKind.CREDENTIALS_MISSING -> strings.vaultMissing
        else -> strings.controller.authenticationFailed
    }

    /**
     * The one sentence a password that does not open the vault shows.
     *
     * Swift reads this without naming [UnlockFailureKind]: the Apple host resolves its own biometric
     * words for a prompt, but the wrong-password sentence is never platform-specific.
     */
    fun wrongPasswordMessage(): String = message(UnlockFailureKind.WRONG_PASSWORD)

    override fun toString() = "UnlockRetryPolicy(redacted)"

    companion object {
        /**
         * The default policy, for a host that reads a decision without building one. It carries the
         * shared English sentences; a host with translated words passes its own face over them.
         */
        val shared: UnlockRetryPolicy = UnlockRetryPolicy()
    }
}
