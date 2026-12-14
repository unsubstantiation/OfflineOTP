package com.fairuniversal.offlineotp.domain

import kotlin.test.Test
import kotlin.test.assertEquals

class MigrationDuplicateIssuerPolicyTest {
    private val policy = MigrationDuplicateIssuerPolicy()

    @Test fun exclusionSkipsExistingAndRepeatedBatchIssuersButKeepsBlankIssuers() {
        val plan = policy.plan(
            existingIssuers = listOf("  Work  "),
            importedIssuers = listOf(" work ", "New", " NEW ", "", "  "),
            allowAdditional = false
        )
        assertEquals(listOf(1, 3, 4), plan.acceptedIndices)
        assertEquals(2, plan.skipped)
    }

    @Test fun allowanceAppliesToTheWholeBatchWithoutChangingTheInputOrder() {
        val plan = policy.plan(
            existingIssuers = listOf("Work"),
            importedIssuers = listOf("Work", "New", "New", ""),
            allowAdditional = true
        )
        assertEquals(listOf(0, 1, 2, 3), plan.acceptedIndices)
        assertEquals(0, plan.skipped)
    }
}
