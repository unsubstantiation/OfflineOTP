package com.fairuniversal.offlineotp.ui.portable

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PasswordCopyPresentationTest {
    @Test fun noValueNeverOffersAnAction() {
        for (equal in listOf(false, true)) {
            assertEquals(PasswordCopyRoute.UNAVAILABLE, PasswordCopyPresentation.route(0, equal))
            assertEquals(PasswordCopyRoute.UNAVAILABLE, PasswordCopyPresentation.route(-1, equal))
        }
    }
    @Test fun equalValuesDoNotRequireChoosingBetweenLabels() {
        assertEquals(PasswordCopyRoute.COPY_FIRST, PasswordCopyPresentation.route(1, false))
        assertEquals(PasswordCopyRoute.COPY_FIRST, PasswordCopyPresentation.route(3, true))
    }
    @Test fun distinctValuesAlwaysRequireChoice() {
        assertEquals(PasswordCopyRoute.CHOOSE, PasswordCopyPresentation.route(2, false))
        assertEquals(PasswordCopyRoute.CHOOSE, PasswordCopyPresentation.route(10, false))
    }

    /** The iOS host asks this instead of comparing the enum, whose `copyFirst` entry Swift cannot name. */
    @Test fun theHostCopiesWithoutAskingOnlyForOneOrForEqualValues() {
        assertTrue(PasswordCopyPresentation.copiesFirstValue(1, false))
        assertTrue(PasswordCopyPresentation.copiesFirstValue(3, true))
        assertFalse(PasswordCopyPresentation.copiesFirstValue(2, false))
        assertFalse(PasswordCopyPresentation.copiesFirstValue(10, false))
        assertFalse(PasswordCopyPresentation.copiesFirstValue(0, true))
        assertFalse(PasswordCopyPresentation.copiesFirstValue(-1, true))
    }
}
