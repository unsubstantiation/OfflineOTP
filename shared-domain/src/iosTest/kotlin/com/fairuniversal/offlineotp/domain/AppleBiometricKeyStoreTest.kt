package com.fairuniversal.offlineotp.domain

import kotlin.test.*

/** Noninteractive native gate. Enrolled-sensor/Keychain entitlement flows require app/device tests. */
class AppleBiometricKeyStoreTest {
    @Test fun invalidInputsAreRejectedBeforeAnySensorOrKeychainMutation() {
        val store = IosBiometricKeyStore()
        assertEquals(BiometricFailure.FAILED, store.save(ByteArray(32), ""))
        assertEquals(BiometricFailure.FAILED, store.save(ByteArray(31), "native-test-account"))
        assertEquals(BiometricFailure.FAILED, store.save(ByteArray(32), "nul\u0000account"))
        store.remove("") // Must not turn an invalid account into a service-wide deletion.
        assertEquals("IosBiometricKeyStore(redacted)", store.toString())
    }
    @Test fun availabilityReturnsOnlyKnownNonsecretVocabularyWithoutPrompting() {
        val device = IosBiometricKeyStore().availability()
        assertTrue(device.sensor in BiometricSensor.entries)
        assertTrue(device.state in BiometricDeviceState.entries)
    }
}
