package com.fairuniversal.offlineotp.ui.vault

import kotlin.test.*

class HardwarePageProjectionTest {
    private val words = HardwarePageStrings("list-translated", "copy-translated", "enroll-translated",
        "remove-translated", "calculate-translated", { "delete-translated:$it" },
        { "rename-translated:$it" }, "next-translated")

    @Test fun overviewOrderAndWordsAreCommonEvenWithNoAccounts() {
        val groups = HardwarePageProjection.groups(9, emptyList(), false, words)
        assertEquals(2, groups.size)
        assertEquals("", groups[0].title)
        assertEquals(listOf("list", "copy", "enroll", "remove"), groups[0].items.map { it.key })
        assertEquals(listOf("list-translated", "copy-translated", "enroll-translated", "remove-translated"),
            groups[0].items.map { it.label })
        assertEquals("list-translated", groups[1].title)
        assertTrue(groups[1].items.isEmpty())
    }

    @Test fun accountRowsKeepNativeIndicesAndExposeNextOnlyForALiveHotpCode() {
        val accounts = listOf(
            HardwarePageAccount("time", "123456", false), HardwarePageAccount("counter", "765432", true),
            HardwarePageAccount("expired-counter", null, true), HardwarePageAccount("expired-time", null, false))
        val items = HardwarePageProjection.groups(7, accounts, false, words)[1].items
        assertEquals(listOf("account:7:0", "delete:7:0", "rename:7:0",
            "account:7:1", "delete:7:1", "rename:7:1", "next:7:1",
            "account:7:2", "delete:7:2", "rename:7:2", "account:7:3", "delete:7:3", "rename:7:3"), items.map { it.key })
        assertEquals("time\n123456", items[0].label)
        assertEquals("expired-counter\ncalculate-translated", items[7].label)
        assertEquals("delete-translated:time", items[1].label)
        assertEquals("rename-translated:counter", items[5].label)
        assertEquals("next-translated", items[6].label)
        for (item in items) {
            val parsed = HardwarePageAction.parseAccountKey(item.key, 7)
            assertTrue(parsed != null)
            assertNull(HardwarePageAction.parseAccountKey(item.key, 8))
        }
    }

    @Test fun busyDisablesAllActionsWithoutChangingTheirIdentityOrOrder() {
        val accounts = listOf(HardwarePageAccount("counter", "123456", true))
        val idle = HardwarePageProjection.groups(4, accounts, false, words).flatMap { it.items }
        val busy = HardwarePageProjection.groups(4, accounts, true, words).flatMap { it.items }
        assertEquals(idle.map { it.key }, busy.map { it.key })
        assertEquals(idle.map { it.label }, busy.map { it.label })
        assertTrue(idle.all { it.enabled })
        assertTrue(busy.none { it.enabled })
    }

    @Test fun returnedProjectionDoesNotAliasTheMutableAccountInputAndDiagnosticsRedactCodes() {
        val account = HardwarePageAccount("sensitive-label", "private-code", false)
        val input = mutableListOf(account)
        val projected = HardwarePageProjection.groups(1, input, false, words)
        input.clear()
        assertEquals(3, projected[1].items.size)
        assertFalse(account.toString().contains("private-code"))
        assertFalse(account.toString().contains("sensitive-label"))
    }

    @Test fun vocabularyRoundTripsEveryActionAndRejectsMalformedAndForeignKeys() {
        for (action in HardwarePageAction.Account.entries) {
            val key = HardwarePageAction.accountKey(6, 2, action)
            val target = HardwarePageAction.parseAccountKey(key, 6)
            assertTrue(target != null)
            assertEquals(action, target?.action)
            assertEquals(2, target?.index)
            assertNull(HardwarePageAction.parseAccountKey(key, 5))
        }
        for (key in listOf("account", "account:6", "account:6:-1", "account:x:2", "foreign:6:2", "next:6:2:3"))
            assertNull(HardwarePageAction.parseAccountKey(key, 6))
    }
}
