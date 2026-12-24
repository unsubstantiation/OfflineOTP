package com.fairuniversal.offlineotp.domain

enum class PersistenceReadFailure { MISSING, MISSING_KEY, AUTHENTICATION_FAILED, CORRUPT, IO_FAILURE, RECOVERY_REQUIRED }
enum class PersistenceWriteFailure { MISSING, MISSING_KEY, AUTHENTICATION_FAILED, CORRUPT, IO_FAILURE, INVALID_INPUT, ALREADY_EXISTS, BACKUP_FAILED, CANCELED }
enum class PersistenceCommitState { UNKNOWN, COMMITTED }

enum class PersistenceCommit { COMMITTED, CANCELED, UNKNOWN }
enum class JournalAction { NONE, DISCARD, PROMOTE, BLOCK }

object PersistenceRecoveryPolicy {
    /** IDs are opaque equality tokens; the recovery executor validates journal framing. */
    fun journal(present: Boolean, valid: Boolean, markerMatches: Boolean,
                livePromotion: Boolean, expectedMatches: Boolean, blocked: Boolean): JournalAction = when {
        blocked -> JournalAction.BLOCK
        !present -> if (livePromotion) JournalAction.BLOCK else JournalAction.NONE
        !valid || (livePromotion && (!expectedMatches || !markerMatches)) -> JournalAction.BLOCK
        markerMatches -> JournalAction.PROMOTE
        else -> JournalAction.DISCARD
    }
    fun canInitialize(vaultExists: Boolean, backupExists: Boolean, pendingExists: Boolean): Boolean =
        !vaultExists && !backupExists && !pendingExists
}
