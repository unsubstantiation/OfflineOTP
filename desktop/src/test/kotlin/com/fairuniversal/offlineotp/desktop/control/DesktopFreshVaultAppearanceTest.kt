package com.fairuniversal.offlineotp.desktop.control

import com.fairuniversal.offlineotp.desktop.storage.DesktopStorage
import com.fairuniversal.offlineotp.ui.portable.PortableCardDisplayDefaults
import com.fairuniversal.offlineotp.ui.vault.VaultAppearance
import java.nio.file.Files
import javax.crypto.spec.SecretKeySpec
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The desktop side of the convergence guard in [com.fairuniversal.offlineotp.ui.vault.VaultAppearanceDefaultsTest].
 *
 * `ComposeMain` seeds its presenter with `VaultAppearance.from(layoutSettings.storedSelection())`, so
 * the assertions here are literally the first frame a desktop vault draws. That frame must equal the
 * default [VaultAppearance] — the value the phone's `AndroidVaultController.composeAppearance()`
 * produces from `Settings.currentCardDisplaySelection` — with no settings saved at all. The desktop
 * used to fail here on four fields: a `null` label size (theme's 20/13 sp instead of the phone's
 * 18 sp), a 40 dp thumbnail (`PortableCardLayout.DEFAULT`, not the phone's 46 dp), a per-card
 * countdown, and a single tap that revealed the code.
 *
 * The phone and the desktop both leave a size nobody chose *unset* and let the mapper resolve it, so
 * the stored selection carries `0` (thumbnail) and `null` (group size) here; the appearance they
 * resolve to is identical, which is what actually renders.
 */
class DesktopFreshVaultAppearanceTest {
    private fun <T> withFreshVault(body: (VaultController, DesktopVaultState) -> T): T {
        val dir = Files.createTempDirectory("fresh-appearance-").toFile()
        try {
            return body(
                VaultController(DesktopStorage.open(dir)),
                DesktopVaultState(SecretKeySpec(ByteArray(32) { 1 }, "AES"))
            )
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun aFreshVaultsFirstFrameIsTheSharedDefaultAppearance() = withFreshVault { controller, state ->
        val stored = DesktopLayoutSettings.from(state, controller).storedSelection()
        assertEquals(
            "the desktop's store says the same thing as the phone's",
            PortableCardDisplayDefaults.selection().copy(tokenGroupSize = null, thumbnailSizeDp = 0),
            stored
        )
        assertEquals(
            "so the first frame it draws is the shared default",
            VaultAppearance(),
            VaultAppearance.from(stored)
        )
    }

    @Test
    fun everyCardDisplayFallbackIsTheSharedTables() = withFreshVault { controller, _ ->
        assertEquals(PortableCardDisplayDefaults.labelSizeSp, controller.savedLabelSizeSp())
        assertEquals(PortableCardDisplayDefaults.showIndividualCountdowns, controller.savedShowIndividualTimeouts())
        assertEquals(PortableCardDisplayDefaults.tapSingle, controller.savedTapSingle())
        assertEquals(PortableCardDisplayDefaults.tapDouble, controller.savedTapDouble())
        assertEquals(PortableCardDisplayDefaults.showThumbnails, controller.savedShowThumbnails())
        assertEquals(PortableCardDisplayDefaults.showPreviousToken, controller.savedShowPreviousToken())
        assertEquals(PortableCardDisplayDefaults.highlightExpiringTokens, controller.savedHighlightToken())
        assertEquals(PortableCardDisplayDefaults.hideGlobalTimeout, controller.savedHideGlobalTimeout())
        assertEquals(PortableCardDisplayDefaults.hideIssuer, controller.savedHideIssuer())
        assertEquals(PortableCardDisplayDefaults.tapToRevealTimeoutSeconds, controller.savedTapToRevealTimeoutSeconds())
        assertEquals(PortableCardDisplayDefaults.focusSearchOnStart, controller.savedFocusSearchOnStart())
        assertEquals(PortableCardDisplayDefaults.minimizeOnCopy, controller.savedMinimizeOnCopy())
        // A size nobody chose stays unset and is resolved by `VaultAppearance.from`, exactly as the
        // phone leaves its own default unset; `savedThumbnailSizeDp()`'s `0` is that "unset".
        assertEquals(0, controller.savedThumbnailSizeDp())
        assertEquals(
            PortableCardDisplayDefaults.thumbnailSizeDp.toFloat(),
            VaultAppearance.from(DesktopLayoutSettings.from(DesktopVaultState(SecretKeySpec(ByteArray(32) { 1 }, "AES")), controller).storedSelection()).thumbnailSizeDp,
            0f
        )
    }
}
