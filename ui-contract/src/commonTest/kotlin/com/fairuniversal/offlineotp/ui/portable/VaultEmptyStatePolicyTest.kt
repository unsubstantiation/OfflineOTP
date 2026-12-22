package com.fairuniversal.offlineotp.ui.portable

import kotlin.test.Test
import kotlin.test.assertEquals

class VaultEmptyStatePolicyTest {
    @Test
    fun emptyVaultTakesPrecedenceOverQueryAndSelectedCategory() {
        assertEquals(
            VaultEmptyStateKind.VAULT,
            vaultEmptyStateKind(hasEntries = false, hasQuery = true, hasCategory = true)
        )
    }

    @Test
    fun queryMissIsDistinctFromAnEmptyCategoryAndAnEmptyVault() {
        assertEquals(
            VaultEmptyStateKind.FILTERED,
            vaultEmptyStateKind(hasEntries = true, hasQuery = true, hasCategory = true)
        )
    }

    @Test
    fun emptySelectedCategoryIsDistinctFromTheUnfilteredVault() {
        assertEquals(
            VaultEmptyStateKind.CATEGORY,
            vaultEmptyStateKind(hasEntries = true, hasQuery = false, hasCategory = true)
        )
        assertEquals(
            VaultEmptyStateKind.VAULT,
            vaultEmptyStateKind(hasEntries = true, hasQuery = false, hasCategory = false)
        )
    }
}
