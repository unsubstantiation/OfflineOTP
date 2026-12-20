package com.fairuniversal.offlineotp.Utilities

import com.fairuniversal.offlineotp.Database.Entry
import com.fairuniversal.offlineotp.domain.PersistenceCommitState
import com.fairuniversal.offlineotp.domain.PersistenceReadFailure
import com.fairuniversal.offlineotp.domain.PersistenceWriteFailure


/** A successful empty vault is Loaded(empty), never an error-shaped empty list. */
sealed class VaultReadResult {
    class Loaded(entries: List<Entry>) : VaultReadResult(), AutoCloseable {
        private var owned: ArrayList<Entry>? = ArrayList(entries)
        /** Transfers entry ownership exactly once; the caller must destroy entries when done. */
        @Synchronized fun takeEntries(): ArrayList<Entry> {
            val entries = checkNotNull(owned) { "Vault entries already transferred or closed" }
            owned = null
            return entries
        }
        @Synchronized override fun close() {
            owned?.forEach { it.destroy() }
            owned = null
        }
        override fun toString(): String = "VaultReadResult.Loaded(redacted)"
    }
    data class Unavailable(val error: PersistenceReadFailure) : VaultReadResult()
}

enum class VaultCommitDecision { COMMITTED, CANCELED, UNKNOWN;
    fun portable(): com.fairuniversal.offlineotp.domain.PersistenceCommit =
        com.fairuniversal.offlineotp.domain.PersistenceCommit.valueOf(name)
    companion object {
        @JvmStatic fun fromCommit(success: Boolean): VaultCommitDecision = if (success) COMMITTED else UNKNOWN
    }
}

/** A staged migration is not a boolean: metadata may be committed even if promotion failed. */
sealed class VaultWriteResult {
    object Saved : VaultWriteResult()
    data class Rejected(val error: PersistenceWriteFailure) : VaultWriteResult()
    data class RecoveryRequired(val commitState: PersistenceCommitState) : VaultWriteResult()
}
