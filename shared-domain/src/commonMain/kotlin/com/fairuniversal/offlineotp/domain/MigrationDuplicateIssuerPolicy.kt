package com.fairuniversal.offlineotp.domain

/** Seed-free selection of migration records after the batch-wide issuer choice is known. */
class MigrationDuplicateIssuerPlan(acceptedIndices: List<Int>, val skipped: Int) {
    private val accepted = acceptedIndices.toList()
    val acceptedIndices: List<Int> get() = accepted.toList()
    override fun toString() = "MigrationDuplicateIssuerPlan(accepted=${accepted.size}, skipped=$skipped)"
}

/**
 * Applies one fixed choice to the complete migration batch. When additional accounts are excluded,
 * a non-blank issuer is admitted at most once and only if it was not already present in the vault.
 * Issuer matching follows the host vault rule (trimmed, case-insensitive); blank issuers do not
 * participate. Exact-entry identity remains the install planner's job.
 */
class MigrationDuplicateIssuerPolicy {
    fun plan(existingIssuers: List<String>, importedIssuers: List<String>,
             allowAdditional: Boolean): MigrationDuplicateIssuerPlan {
        val seen = existingIssuers.asSequence().map { it.trim() }.filter { it.isNotEmpty() }.toMutableList()
        val accepted = ArrayList<Int>(importedIssuers.size)
        var skipped = 0
        for ((index, rawIssuer) in importedIssuers.withIndex()) {
            val issuer = rawIssuer.trim()
            if (issuer.isNotEmpty() && !allowAdditional && seen.any { it.equals(issuer, ignoreCase = true) }) {
                skipped++
                continue
            }
            if (issuer.isNotEmpty()) seen.add(issuer)
            accepted.add(index)
        }
        return MigrationDuplicateIssuerPlan(accepted, skipped)
    }
}
