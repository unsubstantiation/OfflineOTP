package com.fairuniversal.offlineotp.domain

import kotlin.test.*

/** One counter-text rule for every host; the phone and the desktop used to answer differently. */
class CounterAdvanceTextTest {
    @Test fun acceptsWhatAPersonTypes() {
        for (text in listOf("0", "1", "42", " 42", "42 ", "\t7\n")) {
            assertTrue(CounterAdvance.isValidText(text), "rejected \"$text\"")
        }
    }

    @Test fun rejectsWhatTheEntryModelWouldRefuseLater() {
        for (text in listOf("", " ", "-1", "+5", "abc", "4.2", "0x10", "١٢", "9223372036854775808")) {
            assertFalse(CounterAdvance.isValidText(text), "accepted \"$text\"")
        }
    }

    @Test fun theCeilingIsStorableButFrozen() {
        // A chip stops at MAX_COUNTER; that is what `next` refusing to advance from it means.
        assertTrue(CounterAdvance.isValidText(CounterAdvance.MAX_COUNTER.toString()))
        assertTrue(CounterAdvance.isValidValue(CounterAdvance.MAX_COUNTER))
        assertNull(CounterAdvance.next(CounterAdvance.MAX_COUNTER))
        assertFalse(CounterAdvance.isValidText(Long.MAX_VALUE.toString()))
        assertFalse(CounterAdvance.isValidValue(Long.MAX_VALUE))
        assertEquals(CounterAdvance.MAX_COUNTER + 1L, Long.MAX_VALUE)
    }

    @Test fun whitespaceIsNotPartOfTheNumber() {
        assertEquals(CounterAdvance.isValidText("42"), CounterAdvance.isValidText(" 42 "))
        assertFalse(CounterAdvance.isValidText("4 2"))
    }
}
