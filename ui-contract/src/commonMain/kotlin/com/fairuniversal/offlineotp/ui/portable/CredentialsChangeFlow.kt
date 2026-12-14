package com.fairuniversal.offlineotp.ui.portable

interface CredentialsChangePort {
    fun generation(): Long
    fun authorized(): Boolean
}

/** Identity-only ticket: never contains passwords, keys or platform task handles. */
class CredentialsChangeTicket internal constructor(internal val generation: Long)

/** Common request admission and completion lifetime around an asynchronous native credential task. */
class CredentialsChangeFlow(private val port: CredentialsChangePort) {
    private var closed = false
    private var transitioning = false
    private var active: CredentialsChangeTicket? = null
    val busy: Boolean get() = active != null || transitioning

    fun begin(method: AuthenticationMethod, encryption: VaultEncryptionMethod, password: String): CredentialsChangeTicket? {
        if (closed || busy) return null
        if (encryption == VaultEncryptionMethod.PASSWORD && method != AuthenticationMethod.PASSWORD) return null
        if (method == AuthenticationMethod.PASSWORD && !AuthenticationPasswordPolicy.valid(password, password)) return null
        transitioning = true
        try {
            val generation = try { port.generation() } catch (_: Exception) { return null }
            val accepted = try {
                val authorized = port.authorized()
                val currentGeneration = port.generation()
                authorized && !closed && currentGeneration == generation
            } catch (_: Exception) { false }
            if (!accepted) return null
            return CredentialsChangeTicket(generation).also { active = it }
        } finally { transitioning = false }
    }

    fun owns(ticket: CredentialsChangeTicket): Boolean = !closed && active === ticket

    fun complete(ticket: CredentialsChangeTicket, outcome: SecurityOperationOutcome,
                 replacementKeyAvailable: Boolean): SecurityOperationCompletion? {
        if (transitioning || !owns(ticket)) return null
        transitioning = true
        try {
            // Keep ownership until all capability callbacks return; they cannot start another request.
            val accepted = try {
                val authorized = port.authorized()
                val currentGeneration = port.generation()
                authorized && !closed && active === ticket && currentGeneration == ticket.generation
            } catch (_: Exception) { false }
            if (active === ticket) active = null
            if (!accepted) return null
            return SecurityOperationPresentation.completion(SecurityOperation.CREDENTIALS, outcome, replacementKeyAvailable)
        } finally { transitioning = false }
    }
    fun close() { closed = true; active = null }
}
