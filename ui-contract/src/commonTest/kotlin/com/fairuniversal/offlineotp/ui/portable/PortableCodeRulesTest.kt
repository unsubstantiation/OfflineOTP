package com.fairuniversal.offlineotp.ui.portable

import kotlin.test.*

/**
 * The pure rules `ui-contract` states and three hosts execute: grouping, the countdown arithmetic and
 * the clipboard expiry.
 *
 * `jvm-adapters`'s `desktopTest` covered these before, but only through the JVM adapter, so a rule the
 * contract owns was tested in the module that consumes it and the Apple path had no test at all. This
 * is the contract's own `commonTest`, so it runs for the JVM, Android and both iOS targets.
 */
class PortableCodeRulesTest {
    @Test fun aCodeIsGroupedFromTheRightAtTheConfiguredSize() {
        assertEquals("12 345 678", PortableCodeFormat.grouped("12345678", 3))
        assertEquals("123 456", PortableCodeFormat.grouped("123456", 3))
        assertEquals("12 34 56 78", PortableCodeFormat.grouped("12345678", 2))
        assertEquals("7B CDF", PortableCodeFormat.grouped("7BCDF", 3))
    }

    @Test fun anUngroupedOrTooShortCodeComesBackAsItWas() {
        assertEquals("123456", PortableCodeFormat.grouped("123456", 0))
        assertEquals("123456", PortableCodeFormat.grouped("123456", -1))
        assertEquals("1234", PortableCodeFormat.grouped("1234", 4))
        assertEquals("", PortableCodeFormat.grouped("", 3))
    }

    @Test fun anUnchosenGroupSizeMeansThreeNotAFourthRule() {
        assertEquals(PortableCodeFormat.DEFAULT_GROUP_SIZE, PortableCodeFormat.normalizeGroupSize(null))
        assertEquals(3, PortableCodeFormat.DEFAULT_GROUP_SIZE)
        assertEquals(3, PortableCodeFormat.normalizeGroupSize(1))
        assertEquals(3, PortableCodeFormat.normalizeGroupSize(4))
        assertEquals(0, PortableCodeFormat.normalizeGroupSize(0))
        assertEquals(2, PortableCodeFormat.normalizeGroupSize(2))
        assertEquals(3, PortableCodeFormat.normalizeGroupSize(3))
    }

    @Test fun everyCodeIsSpokenOneCharacterAtATime() {
        assertEquals("1 2 3 4 5 6", PortableCodeFormat.spoken("123456"))
        assertEquals("", PortableCodeFormat.spoken(""))
    }

    @Test fun theCountdownStepsAreTheKindsOwnAndNotEveryKindHasOne() {
        assertEquals(30, PortableCodeFormat.stepSeconds("TOTP", 30))
        assertEquals(30, PortableCodeFormat.stepSeconds("STEAM", 30))
        assertEquals(10, PortableCodeFormat.stepSeconds("MOTP", 30))
        assertNull(PortableCodeFormat.stepSeconds("HOTP", 30))
        assertNull(PortableCodeFormat.stepSeconds("TOTP", 0))
    }

    @Test fun theCountdownCountsDownAndSurvivesASampleBeforeTheEpoch() {
        assertEquals(30, PortableCodeFormat.secondsRemaining("TOTP", 30, 0L))
        assertEquals(1, PortableCodeFormat.secondsRemaining("TOTP", 30, 29L))
        assertEquals(30, PortableCodeFormat.secondsRemaining("TOTP", 30, 30L))
        // A backwards clock must not produce a negative remainder.
        assertEquals(1, PortableCodeFormat.secondsRemaining("TOTP", 30, -1L))
        assertEquals(10, PortableCodeFormat.secondsRemaining("MOTP", 30, 0L))
        assertNull(PortableCodeFormat.secondsRemaining("HOTP", 30, 5L))
        assertNull(PortableCodeFormat.secondsRemaining("TOTP", 0, 5L))
    }

    @Test fun theRingFractionStaysBetweenEmptyAndFull() {
        assertEquals(1.0, PortableCodeFormat.fractionRemaining("TOTP", 30, 0L), 0.0001)
        assertEquals(0.5, PortableCodeFormat.fractionRemaining("TOTP", 30, 15L), 0.0001)
        assertEquals(0.0, PortableCodeFormat.fractionRemaining("HOTP", 30, 15L), 0.0001)
    }

    @Test fun aCopiedCodeExpiresEarlierThanTheOwnersWindowButNeverInstantly() {
        // expiry() answers "when, or never" — never is null, so the two cases that do expire are unwrapped.
        assertEquals(130.0, PortableClipboardPolicy.expiry(100.0, 200.0)!!, 0.0001)
        assertEquals(110.0, PortableClipboardPolicy.expiry(100.0, 110.0)!!, 0.0001)
        assertNull(PortableClipboardPolicy.expiry(100.0, 100.0))
        assertNull(PortableClipboardPolicy.expiry(100.0, 99.0))
    }

    @Test fun anUnboundedOrNonNumericTimestampIsRefusedRatherThanTrusted() {
        assertNull(PortableClipboardPolicy.expiry(Double.NaN, 200.0))
        assertNull(PortableClipboardPolicy.expiry(100.0, Double.NaN))
        assertNull(PortableClipboardPolicy.expiry(Double.POSITIVE_INFINITY, 200.0))
        assertNull(PortableClipboardPolicy.expiry(100.0, Double.POSITIVE_INFINITY))
    }
}
