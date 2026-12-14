package com.fairuniversal.offlineotp.ui.portable

import kotlin.test.*

class VaultTransferNavigationTest {
    private class Port : VaultTransferNavigationPort {
        var epoch = 1L
        var allowed = true
        var active = emptySet<VaultTransferRoute>()
        var hardware = false
        var retired = 0
        var onAuthority: () -> Unit = {}
        var onRetire: () -> Unit = {}
        override fun generation() = epoch
        override fun authorized(): Boolean { onAuthority(); return allowed }
        override fun activeRoutes() = active
        override fun hardwareActive() = hardware
        override fun retireForms(): Boolean { retired++; onRetire(); return true }
    }
    @Test fun everyFileTransferRequiresAnIdleTransferGroup() {
        for (target in VaultTransferRoute.entries) for (existing in VaultTransferRoute.entries) {
            val port = Port().apply { active = setOf(existing) }
            val navigation = VaultTransferNavigation(port)
            var opened = false
            val resume = target == VaultTransferRoute.URI_IMPORT && existing == target
            assertEquals(resume, navigation.launch(target) { opened = true })
            assertEquals(resume, opened)
            assertEquals(if (resume) 1 else 0, port.retired)
        }
    }
    @Test fun launchRetiresFormsButDoesNotCancelExistingTransferWorkers() {
        val port = Port()
        val navigation = VaultTransferNavigation(port)
        assertTrue(navigation.launch(VaultTransferRoute.RESTORE) { assertEquals(1, port.retired) })
        port.active = setOf(VaultTransferRoute.RESTORE)
        assertFalse(navigation.launch(VaultTransferRoute.BACKUP_EXPORT) { fail("parallel") })
        assertEquals(1, port.retired)
    }
    @Test fun pickerNestedEventLoopAndAuthorityCallbacksCannotReenterLaunch() {
        val port = Port()
        val navigation = VaultTransferNavigation(port)
        port.onAuthority = {
            assertFalse(navigation.launch(VaultTransferRoute.URI_IMPORT) { fail("callback reentry") })
        }
        assertTrue(navigation.launch(VaultTransferRoute.RESTORE) {
            assertTrue(navigation.occupied)
            assertFalse(navigation.launch(VaultTransferRoute.BACKUP_EXPORT) { fail("picker reentry") })
        })
    }
    @Test fun sessionRevocationOrNewTransferDuringCleanupRejectsOpening() {
        for (newTransfer in listOf(false, true)) {
            val port = Port()
            val navigation = VaultTransferNavigation(port)
            port.onRetire = {
                if (newTransfer) port.active = setOf(VaultTransferRoute.PASSWORD_IMPORT) else port.epoch++
            }
            assertFalse(navigation.launch(VaultTransferRoute.RESTORE) { fail("stale launch") })
        }
    }
    @Test fun disposalAndRejectedAuthorityHaveNoCleanupOrOpenEffects() {
        val port = Port().apply { allowed = false }
        val navigation = VaultTransferNavigation(port)
        assertFalse(navigation.launch(VaultTransferRoute.RESTORE) { fail("unauthorized") })
        port.allowed = true
        navigation.close()
        assertFalse(navigation.launch(VaultTransferRoute.RESTORE) { fail("disposed") })
        assertEquals(0, port.retired)
    }
    @Test fun activeHardwareBlocksEveryTransferWithoutRetiringForms() {
        for (route in VaultTransferRoute.entries) {
            val port = Port().apply { hardware = true }
            val navigation = VaultTransferNavigation(port)
            assertFalse(navigation.launch(route) { fail("hardware overlap") })
            assertEquals(0, port.retired)
        }
    }

}
