package com.fairuniversal.offlineotp.ui.vault

import com.fairuniversal.offlineotp.ui.vault.HardwarePageAction.Account
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * The hardware page's key format, tested where a device would otherwise be needed. A row whose key
 * the page cannot parse back is a button that renders and does nothing, which no device test in this
 * repository can catch.
 */
class HardwarePageActionTest {
    @Test
    fun everyAccountCommandRoundTripsAtTheCurrentRevision() {
        val revision = 7
        for (action in Account.entries) {
            val key = HardwarePageAction.accountKey(revision, index = 3, action = action)
            val target = requireNotNull(HardwarePageAction.parseAccountKey(key, revision)) { "unparsed $key" }
            assertEquals(action, target.action)
            assertEquals(revision, target.revision)
            assertEquals(3, target.index)
        }
        // The default action is "show or calculate this account".
        assertEquals(Account.ACCOUNT,
            HardwarePageAction.parseAccountKey(HardwarePageAction.accountKey(revision, 0), revision)?.action)
    }

    @Test
    fun aKeyMintedForAnEarlierListIsRefusedRatherThanResolvedAgainstTheNewOne() {
        val key = HardwarePageAction.accountKey(revision = 4, index = 2)
        assertNull(HardwarePageAction.parseAccountKey(key, 5))
        assertEquals(2, HardwarePageAction.parseAccountKey(key, 4)?.index)
    }

    @Test
    fun malformedOrForeignKeysAreRefused() {
        for (key in listOf("", "account", "account:1", "account:1:2:3", "account:1:x",
                           "unknown:1:2", "account:x:2", "account:1:-1", HardwarePageAction.LIST,
                           HardwarePageAction.COPY, HardwarePageAction.ENROLL, HardwarePageAction.REMOVE)) {
            assertNull("accepted $key", HardwarePageAction.parseAccountKey(key, 1))
        }
    }

    @Test
    fun thePrimaryCommandsStayDistinctFromTheAccountPrefixes() {
        val primary = setOf(HardwarePageAction.LIST, HardwarePageAction.COPY,
            HardwarePageAction.ENROLL, HardwarePageAction.REMOVE)
        assertEquals(4, primary.size)
        for (action in Account.entries) {
            assertEquals(false, action.prefix in primary)
        }
    }
}
