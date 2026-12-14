package com.fairuniversal.offlineotp.ui.vault

/**
 * The keys the hardware OATH page renders and dispatches.
 *
 * The shared overview projection builds a `PortableToolItem` key per command and parses that same key back when
 * the user taps it, so the format is a contract between two places in one file. It used to be
 * written twice — `"account:$listRevision:$index"` on the way out, `split(':')` and a `parts.size != 3`
 * test on the way in — and a mismatch between them is invisible: the row renders, the tap does
 * nothing, and nothing logs.
 *
 * The vocabulary lives in the common UI contract, next to the overview projection, so the round-trip is testable
 * without a device. [parseAccountKey] also enforces the staleness rule the page relies on: a key
 * minted for an earlier list revision addresses a row that may no longer exist, so it is refused
 * rather than resolved against the new list.
 */
object HardwarePageAction {
    /** The page's own commands, rendered once and never per account. */
    const val LIST = "list"
    const val COPY = "copy"
    const val ENROLL = "enroll"
    const val REMOVE = "remove"

    /** A command bound to one listed account. */
    enum class Account(val prefix: String) {
        /** Show the code, or advance an HOTP counter after explicit consent. */
        ACCOUNT("account"),
        DELETE("delete"),
        RENAME("rename"),
        /** Advance an HOTP counter. */
        NEXT("next")
    }

    enum class Command { IGNORE, COPY_CODE, CALCULATE, CONSENT_COUNTER, DELETE, RENAME }

    /** Routing of an account tap. Native code supplies validity facts from its own clock/device. */
    fun command(action: Account, counterBased: Boolean, codeUsable: Boolean): Command = when (action) {
        Account.DELETE -> Command.DELETE
        Account.RENAME -> Command.RENAME
        Account.NEXT -> if (counterBased) Command.CONSENT_COUNTER else Command.IGNORE
        Account.ACCOUNT -> when {
            codeUsable -> Command.COPY_CODE
            counterBased -> Command.CONSENT_COUNTER
            else -> Command.CALCULATE
        }
    }

    /** One parsed account command; [revision] is the list revision it was minted for. */
    class Target(val action: Account, val revision: Int, val index: Int) {
        override fun toString(): String = "HardwarePageTarget($action, revision=$revision, index=$index)"
    }

    private const val SEPARATOR = ':'

    /** The key for one account command. [revision] is the current list revision. */
    fun accountKey(revision: Int, index: Int, action: Account = Account.ACCOUNT): String =
        action.prefix + SEPARATOR + revision + SEPARATOR + index

    /**
     * The command [key] addresses in list [revision], or null when the key is not an account key,
     * is malformed, or was minted for a different (stale) list.
     */
    fun parseAccountKey(key: String, revision: Int): Target? {
        val parts = key.split(SEPARATOR)
        if (parts.size != 3) return null
        val action = Account.entries.firstOrNull { it.prefix == parts[0] } ?: return null
        val minted = parts[1].toIntOrNull() ?: return null
        if (minted != revision) return null
        val index = parts[2].toIntOrNull() ?: return null
        if (index < 0) return null
        return Target(action, minted, index)
    }
}
