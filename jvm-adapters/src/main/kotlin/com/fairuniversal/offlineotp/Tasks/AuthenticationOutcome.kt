package com.fairuniversal.offlineotp.Tasks

import com.fairuniversal.offlineotp.Utilities.OwnedSecret

/** DENIED keeps the password form open for another attempt; VAULT_UNREADABLE is about the file. */
enum class AuthenticationError { DENIED, VAULT_UNREADABLE }

/** Credentials are only present in Verified; generation is the originating task's, not completion time. */
sealed class AuthenticationOutcome {
    class Verified(val key: OwnedSecret, val generation: Long) : AuthenticationOutcome(), AutoCloseable {
        override fun close() = key.close()
        override fun toString(): String = "AuthenticationOutcome.Verified(redacted)"
    }
    data class Rejected(val error: AuthenticationError) : AuthenticationOutcome()
    companion object {
        @JvmStatic fun verified(bytes: ByteArray, generation: Long): Verified = Verified(OwnedSecret.copyOf(bytes), generation)
    }
}
