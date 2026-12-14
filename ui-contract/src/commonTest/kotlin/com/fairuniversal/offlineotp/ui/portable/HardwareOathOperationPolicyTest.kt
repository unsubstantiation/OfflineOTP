package com.fairuniversal.offlineotp.ui.portable

import kotlin.test.*

class HardwareOathOperationPolicyTest {
    @Test fun counterCalculationRequiresOneOperationConsentButMutationHasItsOwnConfirmation() {
        assertFalse(HardwareOathOperationPolicy.admitted(HardwareOathOperation.READ, false, true, false))
        assertTrue(HardwareOathOperationPolicy.admitted(HardwareOathOperation.READ, false, true, true))
        for (operation in HardwareOathOperation.entries) {
            assertFalse(HardwareOathOperationPolicy.admitted(operation, true, false, true))
            if (operation != HardwareOathOperation.READ)
                assertTrue(HardwareOathOperationPolicy.admitted(operation, false, true, false))
        }
    }
    @Test fun completionClearsMutatedListsAndPreservesNativeFailureText() {
        for (operation in HardwareOathOperation.entries) {
            val completion = HardwareOathOperationPolicy.completion(operation, "uncertain", false, "renamed", "deleted", "empty", "ready")
            assertEquals(operation != HardwareOathOperation.READ, completion.clearAccounts)
            assertEquals("uncertain", completion.message)
        }
        assertEquals("empty", HardwareOathOperationPolicy.completion(HardwareOathOperation.READ, null, true, "renamed", "deleted", "empty", "ready").message)
        assertEquals("renamed", HardwareOathOperationPolicy.completion(HardwareOathOperation.RENAME, null, false, "renamed", "deleted", "empty", "ready").message)
    }
}
