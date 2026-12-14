package com.fairuniversal.offlineotp.ui.portable

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class PreferenceSubmissionOwnershipTest {
    @Test fun reentrantAuthorizationCannotWriteForAReplacedForm() {
        for (surface in listOf("appearance", "cardLayout")) {
            val controller = PortableVaultController()
            controller.open(surface, 1, false)
            var checks = 0
            var writes = 0
            fun authorization(): Boolean {
                checks++
                if (checks == 2) {
                    controller.close()
                    controller.open(surface, 1, false)
                    controller.change(if (surface == "appearance") "theme" else "layout",
                        if (surface == "appearance") "light" else "COMPACT", true, false)
                }
                return true
            }
            val result = if (surface == "appearance") {
                AppearanceSubmission.submit(controller, object : AppearancePort {
                    override fun generation() = 1L
                    override fun authorized() = authorization()
                    override fun persist(values: Map<String, String>): Boolean { writes++; return true }
                })
            } else {
                CardDisplaySubmission.submit(controller, object : CardDisplayWritePort {
                    override fun generation() = 1L
                    override fun authorized() = authorization()
                    override fun persist(values: Map<String, String>): Boolean { writes++; return true }
                })
            }
            assertEquals(0, writes)
            assertFalse(result.accepted)
            assertFalse(result.closeSurface)
            assertEquals(if (surface == "appearance") "light" else "COMPACT",
                controller.beginPreferences(1L, true, false)?.values?.get(if (surface == "appearance") "theme" else "layout"))
        }
    }
}
