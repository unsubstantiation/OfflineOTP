package com.fairuniversal.offlineotp.ui.portable

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class VaultRolloverProjectionTest {
    @Test fun globalProgressIsBoundedAndHandlesEmptyAndBackwardsClock() {
        assertEquals(VaultRolloverState(0f, false), VaultRolloverProjection.project(29000, false, 8000))
        assertEquals(1f, VaultRolloverProjection.project(0, true, 8000).progress)
        assertEquals(0.5f, VaultRolloverProjection.project(15000, true, 8000).progress)
        assertEquals(1f / 30f, VaultRolloverProjection.project(-1000, true, 8000).progress)
    }

    @Test fun warningRequiresAnEnabledWindowAndIncludesItsBoundary() {
        assertFalse(VaultRolloverProjection.project(21999, true, 8000).expiring)
        assertTrue(VaultRolloverProjection.project(22000, true, 8000).expiring)
        assertFalse(VaultRolloverProjection.project(29000, true, 0).expiring)
        assertFalse(VaultRolloverProjection.project(29000, true, -1).expiring)
    }
}
