package com.fairuniversal.offlineotp.ui.portable

import kotlin.test.*

class HardwareLaunchNavigationTest {
    private class Port : HardwareLaunchPort {
        var epoch = 1L
        var allowed = true
        var active = emptySet<HardwareLaunchRoute>()
        var transfer = false
        var retired = 0
        var onRetire: () -> Unit = {}
        override fun generation() = epoch
        override fun authorized() = allowed
        override fun activeRoutes() = active
        override fun transferActive() = transfer
        override fun retireForms(): Boolean { retired++; onRetire(); return true }
    }
    @Test fun hardwareAndTransferOccupancyBlockEveryHardwareLaunch() {
        for (target in HardwareLaunchRoute.entries) {
            for (existing in HardwareLaunchRoute.entries) {
                val port = Port().apply { active = setOf(existing) }
                assertFalse(HardwareLaunchNavigation(port).launch(target) { fail("parallel hardware") })
                assertEquals(0, port.retired)
            }
            val port = Port().apply { transfer = true }
            assertFalse(HardwareLaunchNavigation(port).launch(target) { fail("parallel transfer") })
            assertEquals(0, port.retired)
        }
    }
    @Test fun idleLaunchRetiresFormsAndExposesLaunchOccupancyDuringNativeCallbacks() {
        val port = Port()
        val navigation = HardwareLaunchNavigation(port)
        port.onRetire = {
            assertTrue(navigation.occupied)
            assertFalse(navigation.launch(HardwareLaunchRoute.COPY) { fail("reentered") })
        }
        assertTrue(navigation.launch(HardwareLaunchRoute.OATH) {
            assertTrue(navigation.occupied)
            assertEquals(1, port.retired)
        })
        assertFalse(navigation.occupied)
    }
    @Test fun cleanupCannotRevokeAuthorityOrStartATransferAndStillOpenHardware() {
        for (transfer in listOf(false, true)) {
            val port = Port()
            val navigation = HardwareLaunchNavigation(port)
            port.onRetire = { if (transfer) port.transfer = true else port.epoch++ }
            assertFalse(navigation.launch(HardwareLaunchRoute.ENROLL) { fail("revoked") })
        }
    }
    @Test fun disposedOrUnauthorizedOwnersCannotRetireForms() {
        val port = Port().apply { allowed = false }
        val navigation = HardwareLaunchNavigation(port)
        assertFalse(navigation.launch(HardwareLaunchRoute.REMOVE) { fail("unauthorized") })
        port.allowed = true
        navigation.close()
        assertFalse(navigation.launch(HardwareLaunchRoute.REMOVE) { fail("closed") })
        assertEquals(0, port.retired)
    }
}
