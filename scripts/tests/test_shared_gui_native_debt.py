"""Narrow no-growth ratchet for confirmed native GUI debt, not UI certification."""
import re
import unittest
from pathlib import Path

from test_ios_swift_kotlin_call_sites import blank_comments

ROOT = Path(__file__).resolve().parents[2]
ROOTS = ("app/src/main", "ui/src", "ui-foundation/src", "ui-contract/src",
         "ui-model/src", "desktop-compose/src/main", "desktop/src/main")
ANDROID_HOST = "ui/src/androidMain/kotlin/com/fairuniversal/offlineotp/ui/host/ComposeDialogViews.kt"
DESKTOP_HOST = "desktop-compose/src/main/kotlin/com/fairuniversal/offlineotp/desktop/compose/ComposeMain.kt"
# Counts cover the auth and settings policy-only Compose containers.
# This embed count is not a count of native input widgets. Counts may shrink.
BUDGET = {
    # Raw camera preview only, not decorated scanner/application chrome.
    ("ui/src/androidMain/kotlin/com/fairuniversal/offlineotp/ui/host/ScannerComposeView.kt", "AndroidView"): 1,
    # Two startup/credential wrappers predate 0935655; the third is BackupPasswordComposeView, which
    # wraps its protected TextField so the dialog can pass blockAccessibility/blockAutofill flags.
    (ANDROID_HOST, "AndroidView"): 3,
}


class SharedGuiNativeDebtTest(unittest.TestCase):
    def test_known_native_application_widgets_cannot_spread(self):
        offenders = []
        for root in ROOTS:
            for path in (ROOT / root).rglob("*.kt"):
                if "test" in {part.lower() for part in path.parts} or any(
                        part.endswith("Test") for part in path.parts):
                    continue
                text = blank_comments(path.read_text(encoding="utf-8"))
                relative = path.relative_to(ROOT).as_posix()
                for token in ("AndroidView", "java.awt.Dialog", "java.awt.Label", "java.awt.Button"):
                    count = len(re.findall(r"\b" + re.escape(token) + r"\s*\(", text))
                    limit = BUDGET.get((relative, token), 0)
                    if count > limit:
                        offenders.append(f"{relative}: {token}: {count} > {limit}")
        self.assertEqual([], offenders,
                         "Native application GUI debt grew; use the common renderer. "
                         "See docs/shared-gui-convergence.md. This scan is intentionally narrow.")

    def test_desktop_startup_failure_uses_common_screen_and_nonzero_exit(self):
        text = (ROOT / DESKTOP_HOST).read_text(encoding="utf-8")
        failure = text.split("private fun showStartupFailure(message: String)", 1)[1].split(
            "/** Wording for the controller", 1)[0]
        self.assertIn("GraphicsEnvironment.isHeadless()", failure)
        self.assertIn("SharedStartupFailureScreen(", failure)
        self.assertIn("onClose = ::exitApplication", failure)
        self.assertIn("application(exitProcessOnExit = false)", failure)
        startup = text.split("fun main()", 1)[1].split("private val passwordExportStrings", 1)[0]
        self.assertLess(startup.index("showStartupFailure("), startup.index("System.exit(1)"))
        common = (ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/unlock/SharedStartupFailureScreen.kt").read_text(encoding="utf-8")
        self.assertIn("ForestTheme {", common)
        self.assertIn("SharedPreVaultFrame {", common)
        self.assertIn("Button(onClick = onClose", common)
        for native in ("java.awt", "android.", "platform.UIKit"):
            self.assertNotIn(native, common)

    def test_authentication_actions_do_not_use_hidden_android_widgets(self):
        activity = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/AuthenticateActivity.kt").read_text()
        self.assertFalse((ROOT / "app/src/main/res/layout/content_authenticate.xml").exists())
        for removed in ("unlockButton", "hardwareButton", "biometricButton", "unlockProgress", "performClick()", "initUnlockViews"):
            self.assertNotIn(removed, activity)
        self.assertIn("onUnlock = ::startAuthTask", activity)
        self.assertIn('"hardware" -> triggerHardwareUnlock()', activity)
        self.assertIn('"biometric" -> if (biometricAllowed)', activity)
        self.assertIn("hardwareAllowed, biometricAllowed, authForeground, settings?.getAutoUnlockAfterAutofill() == true)", activity)

    def test_direct_hardware_action_retains_attempt_and_foreground_gates(self):
        activity = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/AuthenticateActivity.kt").read_text()
        hardware = activity.split("private fun triggerHardwareUnlock()", 1)[1].split("private fun shouldOfferBiometric", 1)[0]
        self.assertIn("!hardwarePending && !biometricPending && !authTaskRunning && authForeground && hardwareAllowed && !isFinishing()", hardware)
        self.assertIn("hardwareAttempt.start(hardwareGeneration, authForeground && !isFinishing())", hardware)
        self.assertIn("if (hardwareTicket == 0L)", hardware)
        self.assertLess(hardware.index("clearPasswordInput()"), hardware.index("startActivityForResult("))
        # Keep autofill provenance: typing must not become an implicit submit during this refactor.
        self.assertIn("settings?.getAutoUnlockAfterAutofill() == true", activity)
        self.assertNotIn("AutoFillableTextInputEditText", activity)
        self.assertIn("sharedAuthentication?.clearCredential()", activity)

    def test_scanner_recognizes_empty_argument_and_qualified_calls(self):
        text = blank_comments("// AndroidView()\nandroidx.compose.ui.viewinterop.AndroidView(factory = { field })")
        self.assertEqual(1, len(re.findall(r"\bAndroidView\s*\(", text)))


if __name__ == "__main__":
    unittest.main()
