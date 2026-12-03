package com.fairuniversal.offlineotp.ui.vault

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AccountLabelTest {
    private fun unnamed() = "Unnamed account"

    @Test fun joinsThePartsAHostCanShowAndDropsTheEmptyOnes() {
        assertEquals("GitHub — alice", AccountLabel.of("GitHub", "alice", unnamed()))
        assertEquals("alice", AccountLabel.of("", "alice", unnamed()))
        assertEquals("alice", AccountLabel.of(null, "alice", unnamed()))
        assertEquals("GitHub", AccountLabel.of("GitHub", "   ", unnamed()))
        assertEquals("GitHub", AccountLabel.of("  GitHub  ", "", unnamed()))
    }

    @Test fun keySuppliedControlAndDirectionalCharactersCannotReorderOrForgeTheRow() {
        val label = AccountLabel.of("issuer\u202e:account", "na\u0000me\u2028next", unnamed())
        assertTrue(label, label.contains("issuer"))
        assertTrue(label, label.contains("account"))
        assertTrue(label, label.contains("next"))
        assertFalse(label, label.any {
            it.isISOControl() || it == '\u2028' || it == '\u2029' ||
                Character.getType(it) == Character.FORMAT.toInt()
        })
    }

    @Test fun boundsTheLabelWithoutLeavingATrailingSpace() {
        val long = "a".repeat(AccountLabel.MAX_CHARS - 1) + " " + "b".repeat(16)
        val label = AccountLabel.of(long, "", unnamed())
        assertEquals(AccountLabel.MAX_CHARS - 1, label.length)
        assertEquals('a', label.last())
        assertEquals(AccountLabel.MAX_CHARS, AccountLabel.of("a".repeat(400), "", unnamed()).length)
    }

    @Test fun aCopyCandidateNamesTheTypeTheKeyWillHold() {
        assertEquals("GitHub — alice (TOTP)", AccountLabel.forCopy("GitHub", "alice", "TOTP", unnamed()))
        assertEquals("alice (HOTP)", AccountLabel.forCopy("", "alice", "HOTP", unnamed()))
        // The name keeps the same sanitising and bound; only the suffix is added.
        val spoofed = AccountLabel.forCopy("issuer\u202e", "acc\u0000ount", "TOTP", unnamed())
        assertTrue(spoofed, spoofed.startsWith(" issuer".trim()))
        assertFalse(spoofed, spoofed.any { it.isISOControl() || Character.getType(it) == Character.FORMAT.toInt() })
        assertTrue(spoofed, spoofed.endsWith(" (TOTP)"))
        assertEquals(AccountLabel.MAX_CHARS, AccountLabel.forCopy("a".repeat(400), "", "", unnamed()).length)
        // Nothing but the type left still names the account rather than a bare suffix.
        assertEquals("Unnamed account (HOTP)", AccountLabel.forCopy("", " ", "HOTP", unnamed()))
    }

    @Test fun aRepeatedPartIsShownOnce() {
        assertEquals("GitHub", AccountLabel.of("GitHub", "GitHub", unnamed()))
        assertEquals("GitHub", AccountLabel.of(" GitHub ", "GitHub", unnamed()))
        // Only an exact repeat of the trimmed part is dropped; different spellings stay distinct.
        assertEquals("GitHub — github", AccountLabel.of("GitHub", "github", unnamed()))
    }

    @Test fun aPreviewCanAskForAShorterBound() {
        val long = "a".repeat(140)
        val short = AccountLabel.of(long, "", unnamed(), maxChars = 100)
        assertEquals(100, short.length)
        // Without the override the default bound applies, and this label is shorter than it.
        assertEquals(140, AccountLabel.of(long, "", unnamed()).length)
        // A degenerate bound still yields something rather than an empty row.
        assertEquals("a", AccountLabel.of("a", "", unnamed(), maxChars = 0))
    }

    @Test fun nothingPrintableFallsBackToTheHostCopy() {
        assertEquals("Unnamed account", AccountLabel.of(null, null, unnamed()))
        assertEquals("Unnamed account", AccountLabel.of("\u0000\u202e", " ", unnamed()))
        // The fallback is the host's text, never a literal this rule invents.
        assertEquals("Unbenannt", AccountLabel.of("", "", "Unbenannt"))
    }
}
