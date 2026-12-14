package com.fairuniversal.offlineotp.ui.portable

import kotlin.test.Test
import kotlin.test.assertEquals

class HardwareStatusPresentationTest {
    @Test fun capabilityFactsAreFormattedByCommonCatalogue() {
        val words = VaultHardwareStrings().also {
            it.available = "yes"; it.unavailable = "no"
        }
        val summary = PortableHardwareSummary().also {
            it.supportedNfc = true; it.supportedUsb = false
            it.showTransportAvailability = true
        }
        assertEquals("NFC: yes. USB-C smart-card: no. Connected-key protocol support is checked separately.", summary.status(words))
        words.transportAvailability = { nfc, usb -> "$nfc/$usb" }
        summary.transportStatus = "progress"
        summary.message = "failure"
        assertEquals("true/false progress failure", summary.status(words))
        summary.showTransportAvailability = false
        assertEquals("progress failure", summary.status(words))
    }
    @Test fun emptyStatusHasNoSeparatorsAndBusySurfaceUsesOperationStatus() {
        val summary = PortableHardwareSummary()
        assertEquals("", summary.status(VaultHardwareStrings()))
        summary.message = "failure"
        assertEquals("failure", summary.status(VaultHardwareStrings()))
        summary.busy = true
        summary.showTransportAvailability = true
        val surfaces = VaultHardwareSurfaces()
        assertEquals(surfaces.strings.enrollBusy, surfaces.enroll(summary).message)
        assertEquals(surfaces.strings.seedBusy, surfaces.seedCopy(summary).message)
        assertEquals(surfaces.strings.oathBusy, surfaces.oath(summary).message)
    }
}
