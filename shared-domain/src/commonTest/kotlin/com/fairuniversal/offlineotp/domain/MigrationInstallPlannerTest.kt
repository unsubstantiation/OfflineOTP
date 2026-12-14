package com.fairuniversal.offlineotp.domain

import kotlin.test.*

class MigrationInstallPlannerTest {
    private fun entry(label: String, now: Long = 1, issuer: String = "issuer"): String = assertNotNull(ProvisioningEntryCodec().assemble(
        "TOTP", byteArrayOf(1, 2, 3), 30, 6, 0, issuer, label, "SHA1", "custom", true, now).json)
    private fun combine(vararg docs: String) = docs.joinToString(",", "[", "]") { it.removePrefix("[").removeSuffix("]") }
    @Test fun deduplicatesCurrentAndWithinImportAndStampsOnlyNewRecords() {
        val current = entry("old", 8)
        val plan = MigrationInstallPlanner().plan(current, combine(entry("old", 9), entry("new"), entry("new", 3)), 42,
            allowAdditional = true)
        assertNull(plan.error)
        assertEquals(1, plan.added)
        assertEquals(2, plan.skipped)
        assertEquals(1, plan.firstAddedIndex)
        val rows = assertNotNull(EntryModelCodec().decode(assertNotNull(plan.json)).models)
        assertEquals(listOf("old", "new"), rows.map { it.label })
        assertEquals(listOf(8L, 42L), rows.map { it.lastUsed })
        assertTrue(rows.all { it.thumbnail == "custom" })
    }
    @Test fun allDuplicatesAreSuccessfulNoOpAndIssuerAloneDoesNotDeduplicate() {
        val planner = MigrationInstallPlanner()
        val existing = entry("old")
        val noOp = planner.plan(existing, existing, 42)
        assertEquals(0, noOp.added)
        assertEquals(1, noOp.skipped)
        assertEquals(-1, noOp.firstAddedIndex)
        assertEquals(1, planner.plan(existing, entry("other"), 42, allowAdditional = true).added)
    }
    @Test fun capacityFailureNeverReturnsPartialCandidateAndDuplicatesFitFullVault() {
        val records = (0 until EntryDocumentCodec.MAX_ENTRIES).map { entry("$it") }
        val full = combine(*records.toTypedArray())
        val planner = MigrationInstallPlanner()
        assertNull(planner.plan(full, combine(records.first(), entry("overflow")), 42, allowAdditional = true).json)
        val noOp = planner.plan(full, records.first(), 42, allowAdditional = true)
        assertNull(noOp.error)
        assertEquals(0, noOp.added)
        assertEquals(1, noOp.skipped)
    }
    @Test fun batchIssuerChoiceControlsAccountsAlreadyPresentAndRepeatedInTheExport() {
        val current = entry("existing")
        val imported = combine(entry("another-account"), entry("first-new", issuer = "New issuer"),
            entry("second-new", issuer = "New issuer"))
        val planner = MigrationInstallPlanner()

        val excluded = planner.plan(current, imported, 42, allowAdditional = false)
        assertEquals(1, excluded.added)
        assertEquals(2, excluded.skipped)
        assertEquals(listOf("existing", "first-new"),
            EntryModelCodec().decode(assertNotNull(excluded.json)).models!!.map { it.label })

        val allowed = planner.plan(current, imported, 42, allowAdditional = true)
        assertEquals(3, allowed.added)
        assertEquals(0, allowed.skipped)
        assertEquals(listOf("existing", "another-account", "first-new", "second-new"),
            EntryModelCodec().decode(assertNotNull(allowed.json)).models!!.map { it.label })
    }

    @Test fun rejectsMalformedAndEmptyImportsAndDoesNotLogSecrets() {
        val planner = MigrationInstallPlanner()
        for ((current, imported) in listOf("invalid" to entry("new"), "[]" to "invalid", "[]" to "[]")) {
            val result = planner.plan(current, imported, 42)
            assertNull(result.json)
            assertNotNull(result.error)
        }
        assertEquals("MigrationInstallPlan(redacted)", planner.plan("[]", entry("secret"), 42).toString())
    }
}
