package com.fairuniversal.offlineotp.domain

/** Serialized owner-local mutation admission. Reopening means constructing a fresh owner and
 * authenticating persisted state, not clearing this flag. Reads remain available for recovery. */
class VaultMutationAdmission {
    var blocked: Boolean = false
        private set
    fun quarantine() { blocked = true }
    override fun toString() = "VaultMutationAdmission(redacted)"
}
