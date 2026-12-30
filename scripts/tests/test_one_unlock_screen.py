"""One unlock screen, three hosts.

Android rendered a bare column (`SharedAuthenticationScreen`: title, message, a field moved in as a
View, then three text actions) while iOS and the desktop drew the centred card in
`SharedUnlockScreen` — same feature, two layouts, two orders, two sets of words. The column is
deleted; Android now renders the common credential field inside a platform-policy container.
The remaining platform code supplies accessibility/autofill policy, not native input widgets.

These guards keep the seam that way: one unlock layout, hosts supply values and capabilities only.
"""

import pathlib
import unittest

ROOT = pathlib.Path(__file__).resolve().parents[2]
FOUNDATION = ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/unlock"
IOS = ROOT / "ui-foundation/src/iosMain/kotlin/com/fairuniversal/offlineotp/ui/unlock"
JVM = ROOT / "ui-foundation/src/jvmHostMain/kotlin/com/fairuniversal/offlineotp/ui/unlock"
ANDROID = ROOT / "ui-foundation/src/androidMain/kotlin/com/fairuniversal/offlineotp/ui/host/ComposeDialogViews.kt"


class OneUnlockScreenTest(unittest.TestCase):
    def test_the_second_unlock_screen_is_deleted(self):
        self.assertFalse((FOUNDATION / "SharedAuthenticationScreen.kt").exists())
        # Nothing calls it any more. (The surviving mention is the KDoc line in SharedUnlockScreen
        # that says which screen it replaced.)
        for path in ROOT.rglob("*.kt"):
            if "build/" in str(path) or "/reports/" in str(path):
                continue
            self.assertNotIn("SharedAuthenticationScreen(", path.read_text(encoding="utf-8"), str(path))

    def test_every_host_renders_the_shared_unlock_screen(self):
        self.assertIn("StartupSurface.Unlock(", (JVM / "UnlockScreen.kt").read_text(encoding="utf-8"))
        self.assertIn("StartupSurface.Unlock(", (IOS / "UnlockViewController.kt").read_text(encoding="utf-8"))
        host = ANDROID.read_text(encoding="utf-8").split("class AuthenticationComposeView(", 1)[1]
        self.assertIn("StartupSurfaceContent(", host)
        self.assertIn("StartupSurface.Unlock(", host)
        self.assertIn("SharedUnlockScreen(", (FOUNDATION / "StartupSurface.kt").read_text())
        self.assertIn("credentialInput = {", host)

    def test_the_shared_screen_owns_the_frame_and_the_actions(self):
        screen = (FOUNDATION / "SharedUnlockScreen.kt").read_text(encoding="utf-8")
        # Restoring a backup is the shared first-run wizard's job now, so the unlock screen carries
        # only the unlock actions: unlock, security key and quick unlock.
        # The frame itself — the deep background, the 380 dp card, the scroll — is `SharedPreVaultFrame`,
        # which the first-run wizard draws too; the screen asks for it rather than spelling it.
        for marker in ("SharedPreVaultFrame(", "strings.unlockAction",
                       "strings.securityKeyUnlockAction", "biometricLabel"):
            self.assertIn(marker, screen, marker)
        self.assertNotIn("widthIn(max = 380.dp)", screen, "the card width lives in the frame")
        frame = (FOUNDATION / "SharedPreVaultFrame.kt").read_text(encoding="utf-8")
        for marker in ("widthIn(max = PreVaultMetrics.CARD_MAX_WIDTH_DP.dp)",
                       "ForestPalette.backgroundDeep", "const val CARD_MAX_WIDTH_DP = 380"):
            self.assertIn(marker, frame, marker)
        # A host value is a value: the slot draws, it does not decide.
        self.assertIn("if (hostField != null) hostField() else SharedCredentialField(", screen)
        self.assertIn("val canSubmit = if (hostField != null) {", screen)

    def test_android_supplies_only_the_field_and_the_context_line(self):
        host = ANDROID.read_text(encoding="utf-8").split("class AuthenticationComposeView(", 1)[1]
        body = host.split("@Composable override fun Content()", 1)[1].split("\n}/**", 1)[0]
        for own in ("Text(", "Button(", "Column(", "LinearProgressIndicator("):
            self.assertNotIn(own, body, own)
        for supplied in ("title = title", "message = message", "error = feedback", "hint = hint",
                         "unlockAction = unlockLabel", "unlocking = busyLabel",
                         "onSecurityKeyUnlock = if (hardware)", "securityKeyUnlockAction = hardwareLabel",
                         "onBiometric = if (biometric)"):
            self.assertIn(supplied, body, supplied)

    def test_the_biometric_action_exists_once_and_is_offered_only_when_available(self):
        screen = (FOUNDATION / "SharedUnlockScreen.kt").read_text(encoding="utf-8")
        self.assertEqual(1, screen.count("onBiometric()"))
        self.assertIn("if (onBiometric != null && biometricLabel != null) ForestButton(", screen)
        # The JVM adapter forwards the action and its label (desktop offers it when a platform
        # quick-unlock record is enrolled; the host's null is what keeps the button away).
        # Chunk C15 converged the slots: the iPhone's biometric quick unlock now travels the
        # same onBiometric slot (its template label as biometricLabel) instead of the deleted
        # hardware slot, and the security-key dialog is onSecurityKeyUnlock on every host.
        jvm = (JVM / "UnlockScreen.kt").read_text(encoding="utf-8")
        self.assertIn("onBiometric = onBiometric", jvm)
        self.assertIn("biometricLabel = biometricLabel", jvm)
        ios = (IOS / "UnlockViewController.kt").read_text(encoding="utf-8")
        self.assertIn("onBiometric = if (quickUnlockLabel == null)", ios)
        self.assertIn("biometricLabel = quickUnlockLabel", ios)
        self.assertEqual(1, screen.count("onSecurityKeyUnlock()"))
        self.assertNotIn("onHardwareUnlock", screen)


if __name__ == "__main__":
    unittest.main()
