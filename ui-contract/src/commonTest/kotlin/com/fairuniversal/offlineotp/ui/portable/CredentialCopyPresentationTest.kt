package com.fairuniversal.offlineotp.ui.portable

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CredentialCopyPresentationTest {
    @Test fun browserFieldsChooseTheSameDirectActionOnEveryHost() {
        for (password in listOf(false, true)) for (username in listOf(false, true)) {
            val expected = when {
                password && username -> CredentialCopyRoute.PASSWORD_CHOOSER
                password -> CredentialCopyRoute.PASSWORD
                username -> CredentialCopyRoute.USERNAME
                else -> CredentialCopyRoute.UNAVAILABLE
            }
            assertEquals(expected, CredentialCopyPresentation.route("PASSWORD", password, username, false))
        }
    }
    @Test fun protocolsAndNotesNeverFallThroughToBrowserFields() {
        for (kind in listOf("TOTP", "HOTP", "MOTP", "STEAM"))
            assertEquals(CredentialCopyRoute.TOKEN, CredentialCopyPresentation.route(kind, false, false, false))
        assertEquals(CredentialCopyRoute.NOTE, CredentialCopyPresentation.route("NOTE", true, true, true))
        assertEquals(CredentialCopyRoute.UNAVAILABLE, CredentialCopyPresentation.route("NOTE", true, true, false))
        assertEquals(CredentialCopyRoute.SSH_CHOOSER, CredentialCopyPresentation.route("SSH_KEY", false, false, false))
        assertEquals(CredentialCopyRoute.EMAIL_CHOOSER, CredentialCopyPresentation.route("EMAIL", false, false, false))
        for (kind in listOf("PASSWORD_ARCHIVE", "unknown", ""))
            assertEquals(CredentialCopyRoute.UNAVAILABLE, CredentialCopyPresentation.route(kind, true, true, true))
    }
    @Test fun onlyAnExplicitSingleFieldRouteCanCopyImmediately() {
        for (route in listOf(CredentialCopyRoute.TOKEN, CredentialCopyRoute.NOTE, CredentialCopyRoute.PASSWORD, CredentialCopyRoute.USERNAME))
            assertTrue(route.immediate)
        for (route in listOf(CredentialCopyRoute.UNAVAILABLE, CredentialCopyRoute.PASSWORD_CHOOSER,
            CredentialCopyRoute.SSH_CHOOSER, CredentialCopyRoute.EMAIL_CHOOSER)) assertFalse(route.immediate)
    }
}
