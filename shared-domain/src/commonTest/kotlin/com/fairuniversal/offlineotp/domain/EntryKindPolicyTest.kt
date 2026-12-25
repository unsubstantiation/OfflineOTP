package com.fairuniversal.offlineotp.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class EntryKindPolicyTest {
    @Test fun manualCreationCatalogueExcludesDedicatedEditorsAndKeepsStableOrder() {
        assertEquals(listOf("TOTP", "HOTP", "MOTP", "STEAM", "NOTE", "SSH_KEY"),
            EntryKindPolicy.manualCreationKindNames)
        assertEquals(EntryKindPolicy.manualCreationKindNames, EntryDraftCodec().offerableKinds())
        for (kind in listOf("PASSWORD", "PASSWORD_ARCHIVE", "EMAIL", "unknown")) {
            assertFalse(EntryKindPolicy.isManualCreation(kind), kind)
        }
    }

    @Test fun otpAndManualDetailViewsAreDerivedWithoutChangingTheirMembership() {
        assertEquals(listOf("TOTP", "HOTP", "MOTP", "STEAM"), EntryKindPolicy.otpKindNames)
        for (kind in EntryKindPolicy.otpKindNames) assertTrue(EntryKindPolicy.isOtp(kind), kind)
        for (kind in listOf("NOTE", "SSH_KEY", "PASSWORD", "EMAIL")) {
            assertFalse(EntryKindPolicy.isOtp(kind), kind)
        }
        assertTrue(EntryKindPolicy.isManualDetail("SSH_KEY"))
        assertFalse(EntryKindPolicy.isManualDetail("NOTE"))
        assertFalse(EntryKindPolicy.isManualDetail("PASSWORD"))
    }

    @Test fun onlyOtpKindChangesAreTransitions() {
        assertTrue(EntryKindPolicy.allowsTransition(null, "NOTE"))
        assertTrue(EntryKindPolicy.allowsTransition("NOTE", "NOTE"))
        assertTrue(EntryKindPolicy.allowsTransition("TOTP", "HOTP"))
        assertTrue(EntryKindPolicy.allowsTransition("MOTP", "STEAM"))
        assertFalse(EntryKindPolicy.allowsTransition("NOTE", "TOTP"))
        assertFalse(EntryKindPolicy.allowsTransition("TOTP", "NOTE"))
        assertFalse(EntryKindPolicy.allowsTransition("SSH_KEY", "HOTP"))
    }
}
