package com.fairuniversal.offlineotp.ui.vault

import com.fairuniversal.offlineotp.ui.portable.VaultSettingsStrings
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class VaultPageNavigationTest {
    private val navigation = VaultPageNavigation()
    private val actions = mutableListOf<String>()

    private fun current() = navigation.request { page, back ->
        VaultSecondaryPresentation(page.body, emptyList(), { actions.add(it) }, back, VaultSettingsStrings())
    }

    @Test fun aboutReturnsToItsParentAndRevokesPreviouslyMountedActions() {
        navigation.open(VaultSecondaryPage.SETTINGS)
        val first = current()!!
        navigation.openAbout()
        val back = navigation.aboutBack()
        assertNull(current())
        first.onSelectTool("stale")
        first.onBack()
        assertTrue(navigation.aboutOpen)
        back()
        assertEquals(VaultSecondaryPage.SETTINGS, navigation.page)
        current()!!.onSelectTool("current")
        navigation.openAbout()
        back()
        assertTrue(navigation.aboutOpen)
        assertEquals(listOf("current"), actions)
    }

    @Test fun replacingTheSameRouteIsANewVisitAndClosingIsTerminal() {
        navigation.open(VaultSecondaryPage.BACKUPS)
        val first = current()!!
        navigation.open(VaultSecondaryPage.BACKUPS)
        first.onBack()
        first.onSelectTool("stale")
        val live = current()!!
        navigation.close()
        live.onSelectTool("closed")
        navigation.openAbout()
        navigation.open(VaultSecondaryPage.SETTINGS)
        assertFalse(navigation.active)
        assertFalse(navigation.aboutOpen)
        assertNull(current())
        assertTrue(actions.isEmpty())
    }
}
