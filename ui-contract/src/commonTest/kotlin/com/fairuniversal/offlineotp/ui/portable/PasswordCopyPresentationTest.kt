package com.fairuniversal.offlineotp.ui.portable

import kotlin.test.Test
import kotlin.test.assertEquals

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
}
