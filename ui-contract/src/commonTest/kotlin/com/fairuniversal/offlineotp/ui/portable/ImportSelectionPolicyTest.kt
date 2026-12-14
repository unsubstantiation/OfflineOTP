package com.fairuniversal.offlineotp.ui.portable

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ImportSelectionPolicyTest {
    @Test fun explicitSelectionMustBeNonemptyUniqueAndWithinOneSnapshot() {
        for (selected in listOf(emptyList(), listOf(null), listOf(-1), listOf(3), listOf(1, 1), listOf(0, null)))
            assertNull(ImportSelectionPolicy.indices(selected, 3))
        assertEquals(listOf(0, 2), ImportSelectionPolicy.indices(listOf(2, 0), 3))
        assertNull(ImportSelectionPolicy.indices(listOf(0), 0))
        assertNull(ImportSelectionPolicy.indices(null, -1))
    }
    @Test fun onlyNullSelectionMeansAllAndReturnedSelectionIsDetached() {
        assertEquals(listOf(0, 1, 2), ImportSelectionPolicy.indices(null, 3))
        assertEquals(emptyList(), ImportSelectionPolicy.indices(null, 0))
        val selected = mutableListOf<Int?>(2, 0)
        val result = ImportSelectionPolicy.indices(selected, 3)
        selected.clear()
        assertEquals(listOf(0, 2), result)
    }
}
