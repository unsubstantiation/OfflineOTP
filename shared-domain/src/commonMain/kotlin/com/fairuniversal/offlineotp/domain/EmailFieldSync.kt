package com.fairuniversal.offlineotp.domain

/**
 * Legacy POP/STARTTLS compatibility flags the FairEmail wire format carries next to the modern
 * protocol/encryption fields. Editing either spelling keeps the other one coherent: older clients
 * read `pop`/`starttls` (1/0) while current ones read `protocol`/`encryption` (true/false).
 * Shared by the engine's `EmailEditInput` (`:jvm-adapters`) and the portable presentation layer
 * (`:ui-contract`) so both hosts agree on the same mapping.
 */
object EmailFieldSync {
    /** Synced value of [counterpartName] given [value] for [updatedName], or null when unrelated. */
    fun linked(updatedName: String, counterpartName: String, value: String): String? = when {
        updatedName == "protocol" && counterpartName == "pop" -> (value == "1").toString()
        updatedName == "pop" && counterpartName == "protocol" -> if (value == "true") "1" else "0"
        updatedName == "encryption" && counterpartName == "starttls" -> (value == "1").toString()
        updatedName == "starttls" && counterpartName == "encryption" -> if (value == "true") "1" else "0"
        else -> null
    }
}
