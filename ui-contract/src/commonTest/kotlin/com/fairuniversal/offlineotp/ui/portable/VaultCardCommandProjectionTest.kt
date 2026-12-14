package com.fairuniversal.offlineotp.ui.portable

import kotlin.test.*

class VaultCardCommandProjectionTest {
    @Test fun commandOrderIsSharedAndUnsupportedCapabilitiesAreNeverInvented() {
        val facts = VaultCardCommandFacts(revealed = true, hasCode = true, copyable = true, account = true,
            password = true, pin = true, counter = true, email = true)
        val commands = VaultCardCommandProjection.commands(facts, PortableCardCommands.ALL, "title")
        assertEquals(listOf("moveUp", "moveDown", "privacy", "copy", "copyAccount", "copyPassword", "pin", "step", "reveal", "emailDetails", "edit"), commands.map { it.key })
        assertTrue(VaultCardCommandProjection.commands(facts, emptySet(), "title").isEmpty())
    }
    @Test fun concealedPrivacySuppressesSensitiveCommands() {
        val facts = VaultCardCommandFacts(detailsVisible = false, revealed = true, hasCode = true, copyable = true,
            account = true, password = true, pin = true, counter = true, email = true)
        val capabilities = PortableCardCommands.ALL - setOf(PortableCardCommands.MOVE_UP, PortableCardCommands.MOVE_DOWN)
        assertEquals(listOf("privacy"), VaultCardCommandProjection.commands(facts, capabilities, "title").map { it.key })
        assertEquals(listOf("reveal"), VaultCardCommandProjection.commands(facts, capabilities - PortableCardCommands.PRIVACY, "title").map { it.key })
    }
    @Test fun editorAndEmailDetailsRequireRevealAndEditorSupport() {
        val capabilities = setOf(PortableCardCommands.EDIT, PortableCardCommands.EMAIL_DETAILS)
        assertTrue(VaultCardCommandProjection.commands(VaultCardCommandFacts(email = true), capabilities, "title").isEmpty())
        assertEquals(listOf("emailDetails"), VaultCardCommandProjection.commands(
            VaultCardCommandFacts(email = true, revealed = true, editable = false), capabilities, "title").map { it.key })
    }
    @Test fun copyCanBeDisabledAndCounterLongPressRequiresItsCapability() {
        val facts = VaultCardCommandFacts(hasCode = true, counter = true)
        val commands = VaultCardCommandProjection.commands(facts, setOf(PortableCardCommands.COPY, PortableCardCommands.STEP), "title")
        assertFalse(commands.first().enabled)
        assertNull(commands.last().longPress)
    }
}
