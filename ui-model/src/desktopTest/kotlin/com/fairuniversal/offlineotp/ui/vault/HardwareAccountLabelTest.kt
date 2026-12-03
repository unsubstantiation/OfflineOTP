package com.fairuniversal.offlineotp.ui.vault

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HardwareAccountLabelTest {
    private fun unnamed() = "Unnamed account"

    @Test fun joinsThePartsAHostCanShowAndDropsTheEmptyOnes() {
        assertEquals("GitHub — alice", HardwareAccountLabel.of("GitHub", "alice", unnamed()))
        assertEquals("alice", HardwareAccountLabel.of("", "alice", unnamed()))
        assertEquals("alice", HardwareAccountLabel.of(null, "alice", unnamed()))
        assertEquals("GitHub", HardwareAccountLabel.of("GitHub", "   ", unnamed()))
        assertEquals("GitHub", HardwareAccountLabel.of("  GitHub  ", "", unnamed()))
    }

    @Test fun keySuppliedControlAndDirectionalCharactersCannotReorderOrForgeTheRow() {
        val label = HardwareAccountLabel.of("issuer\u202e:account", "na\u0000me\u2028next", unnamed())
        assertTrue(label, label.contains("issuer"))
        assertTrue(label, label.contains("account"))
        assertTrue(label, label.contains("next"))
        assertFalse(label, label.any {
            it.isISOControl() || it == '\u2028' || it == '\u2029' ||
                Character.getType(it) == Character.FORMAT.toInt()
        })
    }

    @Test fun boundsTheLabelWithoutLeavingATrailingSpace() {
        val long = "a".repeat(HardwareAccountLabel.MAX_CHARS - 1) + " " + "b".repeat(16)
        val label = HardwareAccountLabel.of(long, "", unnamed())
        assertEquals(HardwareAccountLabel.MAX_CHARS - 1, label.length)
        assertEquals('a', label.last())
        assertEquals(HardwareAccountLabel.MAX_CHARS, HardwareAccountLabel.of("a".repeat(400), "", unnamed()).length)
    }

    @Test fun nothingPrintableFallsBackToTheHostCopy() {
        assertEquals("Unnamed account", HardwareAccountLabel.of(null, null, unnamed()))
        assertEquals("Unnamed account", HardwareAccountLabel.of("\u0000\u202e", " ", unnamed()))
        // The fallback is the host's text, never a literal this rule invents.
        assertEquals("Unbenannt", HardwareAccountLabel.of("", "", "Unbenannt"))
    }
}
