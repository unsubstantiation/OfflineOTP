/*
 * Copyright (c) 2026 unsubstantiation (fairuniversal.com)
 *
 * JVM vectors for token formatting.
 */
package com.fairuniversal.offlineotp.Utilities

import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Locale

class ToolsTest {
    @Test
    fun formatTokenStringZeroPads() {
        assertEquals("059264", Tools.formatTokenString(59264, 6))
        assertEquals("000059264", Tools.formatTokenString(59264, 9))
        assertEquals("59264", Tools.formatTokenString(59264, 5))
        Locale.setDefault(Locale("tr"))
        try {
            assertEquals("059264", Tools.formatTokenString(59264, 6))  // always arabic numerals
        } finally {
            Locale.setDefault(Locale.ENGLISH)
        }
    }

}
