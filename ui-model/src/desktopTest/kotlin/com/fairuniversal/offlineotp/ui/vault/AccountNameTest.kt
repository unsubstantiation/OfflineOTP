package com.fairuniversal.offlineotp.ui.vault

import com.fairuniversal.offlineotp.domain.AccountName
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The shared name rule (`domain.AccountName`) is exercised here because this is the test source set
 * the sandbox and the `compile-ui` gate actually run; `shared-domain/src/commonTest` is compiled only
 * by the Gradle build.
 */
class AccountNameTest {
    private fun unnamed() = "Unnamed account"
    private fun invisibleFree(text: String) = text.none {
        it.isISOControl() || it == '\u2028' || it == '\u2029' || it.category == CharCategory.FORMAT ||
            it.isHighSurrogate() || it.isLowSurrogate()
    }

    @Test fun joinsThePartsAHostCanShowAndDropsTheEmptyOnes() {
        assertEquals("GitHub — alice", AccountName.of("GitHub", "alice", unnamed()))
        assertEquals("alice", AccountName.of("", "alice", unnamed()))
        assertEquals("alice", AccountName.of(null, "alice", unnamed()))
        assertEquals("GitHub", AccountName.of("GitHub", "   ", unnamed()))
        assertEquals("GitHub", AccountName.of("  GitHub  ", "", unnamed()))
    }

    @Test fun keySuppliedDirectionalAndControlCharactersCannotReorderOrForgeTheRow() {
        // A bidi override is dropped, a NUL is dropped, a line separator becomes a word break.
        assertEquals("issuer:account — name next",
            AccountName.of("issuer\u202e:account", "na\u0000me\u2028next", unnamed()))
        // A paragraph separator becomes a word break too, and a trailing tab is trimmed away.
        assertEquals("a b — c", AccountName.of("a\u2029b", "c\t", unnamed()))
        assertTrue(invisibleFree(AccountName.of("x\u202e", "y\u0000", unnamed())))
    }

    @Test fun supplementaryPlaneInvisiblesAreRemovedNotPassedThrough() {
        // U+E0001 (language tag), U+E0041 (tag character) and U+13430 (hieroglyph format control) are
        // format controls outside the basic plane, where a per-Char category reads a surrogate.
        val label = AccountName.of("Git\uDB40\uDC01Hub", "ali\uDB40\uDC41ce\uD80D\uDC30", unnamed())
        assertEquals("GitHub — alice", label)
        assertTrue(invisibleFree(label))
    }

    @Test fun boundsTheLabelWithoutSplittingASurrogatePair() {
        val long = "a".repeat(AccountName.MAX_CHARS - 1) + " " + "b".repeat(16)
        assertEquals(AccountName.MAX_CHARS - 1, AccountName.of(long, "", unnamed()).length)
        assertEquals(AccountName.MAX_CHARS, AccountName.of("a".repeat(400), "", unnamed()).length)
        // 99 characters then a two-char emoji at the cut: the pair is dropped, never halved.
        val emoji = "\uD83D\uDE00"
        val cut = AccountName.of("a".repeat(99) + emoji, "", unnamed(), maxChars = 100)
        assertEquals(99, cut.length)
        assertTrue(invisibleFree(cut))
    }

    @Test fun aRepeatedPartIsShownOnce() {
        assertEquals("GitHub", AccountName.of("GitHub", "GitHub", unnamed()))
        assertEquals("GitHub", AccountName.of(" GitHub ", "GitHub", unnamed()))
        assertEquals("GitHub — github", AccountName.of("GitHub", "github", unnamed()))
    }

    @Test fun aPreviewCanAskForAShorterBound() {
        val long = "a".repeat(140)
        assertEquals(100, AccountName.of(long, "", unnamed(), maxChars = 100).length)
        assertEquals(140, AccountName.of(long, "", unnamed()).length)
        assertEquals("a", AccountName.of("a", "", unnamed(), maxChars = 0))
    }

    @Test fun nothingPrintableFallsBackToTheHostCopy() {
        assertEquals("Unnamed account", AccountName.of(null, null, unnamed()))
        assertEquals("Unnamed account", AccountName.of("\u0000\u202e", " ", unnamed()))
        assertEquals("Unbenannt", AccountName.of("", "", "Unbenannt"))
    }

    @Test fun aHostThatCannotPassTheDefaultBoundGetsTheSameRule() {
        // `named` exists so the Apple app can call the rule without a bound of its own; it must not
        // become a second answer.
        assertEquals("GitHub — alice", AccountName.named("GitHub", "alice", unnamed()))
        assertEquals("alice", AccountName.named(" ", "alice", unnamed()))
        assertEquals("Unnamed account", AccountName.named(null, null, unnamed()))
        assertEquals(AccountName.MAX_CHARS, AccountName.named("a".repeat(400), "", unnamed()).length)
        assertTrue(invisibleFree(AccountName.named("issuer\u202e", "acc\u0000ount", unnamed())))
    }

    @Test fun aCopyCandidateNamesTheTypeTheKeyWillHold() {
        assertEquals("GitHub — alice (TOTP)", AccountName.forCopy("GitHub", "alice", "TOTP", unnamed()))
        assertEquals("alice (HOTP)", AccountName.forCopy("", "alice", "HOTP", unnamed()))
        val spoofed = AccountName.forCopy("issuer\u202e", "acc\u0000ount", "TOTP", unnamed())
        assertTrue(spoofed, spoofed.startsWith("issuer"))
        assertTrue(spoofed, spoofed.endsWith(" (TOTP)"))
        assertFalse(spoofed, spoofed.any { it.isISOControl() || it.category == CharCategory.FORMAT })
        assertEquals(AccountName.MAX_CHARS, AccountName.forCopy("a".repeat(400), "", "", unnamed()).length)
        assertEquals("Unnamed account (HOTP)", AccountName.forCopy("", " ", "HOTP", unnamed()))
    }
}
