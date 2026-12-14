package com.fairuniversal.offlineotp.ui.portable

import kotlin.test.Test
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class PortableRekeyInputTest {
    @Test fun commonGuiRuleKeepsExistingShortPasswordsUnlockableButRequiresBoundedNewPassword() {
        assertNull(PortableRekeyInput.validationError("old", "new-pass", "new-pass"))
        val maximum = "x".repeat(PortableRekeyInput.MAX_PASSWORD_CHARS)
        assertNull(PortableRekeyInput.validationError("old", maximum, maximum))
        for ((current, next, confirmation) in listOf(
            Triple("", "new-pass", "new-pass"),
            Triple("old", "short", "short"),
            Triple("old", maximum + "x", maximum + "x"),
            Triple(maximum + "x", "new-pass", "new-pass"),
            Triple("new-pass", "new-pass", "new-pass"),
            Triple("old", "new-pass", "different"),
            Triple("old\uD800", "new-pass", "new-pass"),
            Triple("old", "new-pass\uD800", "new-pass\uD800")
        )) assertNotNull(PortableRekeyInput.validationError(current, next, confirmation))
    }
}
