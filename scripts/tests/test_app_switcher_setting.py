"""The app switcher preview is always shown: the blackout setting is gone.

Android exposes one flag for two different things: it blocks screenshots while the app is visible
*and* it blanks the app switcher preview while the app is in the background. A setting that opted into
the second made the app invisible in the one place people switch back to it from, so it was removed.
What must not come back in its place is a shared flag: the preview is released for every pause, and
the only surviving rule is the screenshot one. These guards complement `ScreenshotPolicyTest` (core)
and the sandbox check that drives the window flags.
"""
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
APP = ROOT / "app/src/main"
RES = APP / "res"
KOTLIN = APP / "kotlin/com/fairuniversal/offlineotp"
PORTABLE = ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable"


def read(path):
    return path.read_text(encoding="utf-8")


class AppSwitcherPreviewTest(unittest.TestCase):
    def test_the_retired_setting_leaves_no_trace(self):
        for path in (RES / "values/settings.xml", RES / "values/strings_settings.xml",
                     KOTLIN / "ui/AndroidSettingsFlows.kt", KOTLIN / "Utilities/AppPreferences.kt",
                     KOTLIN / "Utilities/Settings.kt", PORTABLE / "StoredSettings.kt",
                     PORTABLE / "BooleanSettingsStrings.kt",
                     PORTABLE / "BooleanSettingsFlow.kt",
                     ROOT / "jvm-adapters/src/main/kotlin/com/fairuniversal/offlineotp/Utilities/PreferencesExport.kt",
                     ROOT / "desktop/src/main/kotlin/com/fairuniversal/offlineotp/desktop/control/VaultController.kt",
                     ROOT / "desktop-compose/src/main/kotlin/com/fairuniversal/offlineotp/desktop/compose/DesktopSettingsFlows.kt"):
            text = read(path)
            self.assertNotIn("hide_in_app_switcher", text, path)
            self.assertNotIn("HIDE_IN_APP_SWITCHER", text, path)
            self.assertNotIn("hideInAppSwitcher", text, path)
            self.assertNotIn("HideInAppSwitcher", text, path)

    def test_the_screenshot_setting_survives_on_its_own(self):
        settings = read(KOTLIN / "Utilities/Settings.kt")
        self.assertIn(
            "open fun getScreenshotsEnabled(): Boolean {\n"
            "        return getBoolean(R.string.settings_key_enable_screenshot, false)",
            settings,
        )
        self.assertIn('<string name="settings_key_enable_screenshot" translatable="false">',
                      read(RES / "values/settings.xml"))

    def test_the_policy_decides_only_the_visible_window(self):
        policy = read(ROOT / "jvm-adapters/src/main/kotlin/"
                           "com/fairuniversal/offlineotp/Utilities/ScreenshotPolicy.kt")
        self.assertIn("fun secureWhileVisible(screenshotsEnabled: Boolean)", policy)
        self.assertNotIn("secureWhileBackgrounded", policy)

    def test_every_secret_bearing_window_releases_the_preview(self):
        tools = read(KOTLIN / "Utilities/Tools.kt")
        self.assertIn("fun applyAppSwitcherPolicy(window: Window)", tools)
        self.assertIn("setSecure(window, false)", tools)
        self.assertIn("fun setSecure(window: Window, secure: Boolean)", tools)

        base = read(KOTLIN / "Activities/BaseActivity.kt")
        self.assertIn("public override fun onPause()", base)
        self.assertIn("Tools.applyAppSwitcherPolicy(getWindow())", base)
        self.assertIn("public override fun onResume()", base)
        self.assertIn("applyScreenshotPolicyForForeground()", base)
        # No per-screen opt-out: nothing can blank the preview again behind the user's back.
        self.assertNotIn("hidesAppSwitcherPreview", base)

        intro = read(KOTLIN / "Activities/IntroScreenActivity.kt")
        self.assertIn("Tools.applyAppSwitcherPolicy(getWindow())", intro)
        self.assertIn("Tools.applyScreenshotPolicy(", intro)

        # The scanner shows the camera, so it stays secure in both phases regardless.
        scanner = read(KOTLIN / "Activities/SecureCaptureActivity.kt")
        self.assertEqual(scanner.count("Tools.setSecure(getWindow(), true)"), 3)
        self.assertNotIn("FLAG_SECURE", scanner)

    def test_the_settings_screen_reapplies_only_the_screenshot_switch(self):
        activity = read(KOTLIN / "Activities/SettingsActivity.kt")
        self.assertIn("settings_key_enable_screenshot", activity)
        self.assertIn("applyScreenshotPolicyForForeground()", activity)


if __name__ == "__main__":
    unittest.main()
