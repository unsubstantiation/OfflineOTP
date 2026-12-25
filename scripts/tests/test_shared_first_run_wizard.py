"""The first-run wizard belongs to the shared layer, not to one build.

The wizard started life in `ui-foundation/src/androidMain` — step constants, gate and wording in the Android
host — while the desktop and the iPhone each drew their own one-screen "create a vault" form. That
is exactly the split the shared layer exists to prevent: first run is not an Android feature, and a
step list in one host is a second wizard nobody meant to write.

These guards hold the flow in one place:

* the steps, the state machine and the screen are `ui-foundation/src/commonMain`'s, and every field
  of the wording lives in `SharedSetupWizardStrings`;
* no build declares a step of its own — `SharedSetupSteps` is the only step table, and the old
  per-host constants must not come back;
* each of the three hosts mounts `SharedSetupWizardScreen` and keeps only what is genuinely its
  own: the document picker and the storage contract on Android, the store on the iPhone, the file
  chooser on the desktop.

What this does not prove: no compile for the iPhone (Swift is Xcode's), no desktop window and no
device. It reads Kotlin as text; the sandbox's compile gates cover the Android host, the desktop
host and the iOS Compose seam.
"""
import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
FOUNDATION = ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/unlock"
WIZARD = FOUNDATION / "SharedSetupWizard.kt"
WIZARD_STRINGS = FOUNDATION / "SharedSetupWizardStrings.kt"
ANDROID_HOST = ROOT / "ui-foundation/src/androidMain/kotlin/com/fairuniversal/offlineotp/ui/host/ComposeDialogViews.kt"
ANDROID_ACTIVITY = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Activities"
                    / "IntroScreenActivity.kt")
DESKTOP_HOST = (ROOT / "desktop-compose/src/main/kotlin/com/fairuniversal/offlineotp/desktop/compose"
                / "ComposeMain.kt")
IOS_BRIDGE = ROOT / "ui-foundation/src/iosMain/kotlin/com/fairuniversal/offlineotp/ui/unlock/UnlockViewController.kt"
ANDROID_MAPPER = ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/ui/AndroidSetupWizardStrings.kt"


def text(path):
    return path.read_text(encoding="utf-8")


class TheFlowIsSharedTest(unittest.TestCase):
    def test_the_steps_state_and_screen_live_in_the_shared_module(self):
        wizard = text(WIZARD)
        self.assertIn("object SharedSetupSteps {", wizard)
        for name, value in (("CREDENTIALS", 0), ("COMPLETION", 1), ("COUNT", 2)):
            self.assertIn("const val %s = %d" % (name, value), wizard)
        self.assertIn("class SetupWizardState(", wizard)
        self.assertIn("fun SharedSetupWizardScreen(", wizard)
        # The welcome text shares the password page: there is no step that only reads a paragraph.
        self.assertNotIn("WELCOME", wizard)
        # The screen owns no platform: no Android, no UIKit, no AWT.
        for platform in ("android.", "UIKit", "java.awt", "javax.swing"):
            self.assertNotIn(platform, wizard)

    def test_the_words_are_one_value_with_english_defaults(self):
        wording = text(WIZARD_STRINGS)
        self.assertIn("data class SharedSetupWizardStrings(", wording)
        fields = re.findall(r"val (\w+): String = ", wording)
        self.assertGreaterEqual(len(fields), 17, fields)
        for required in ("welcomeTitle", "passwordTitle", "passwordDescription", "createLabel",
                         "restoreLabel", "failedTitle", "backLabel", "nextLabel"):
            self.assertIn(required, fields)
        # Every field has a default, so a host with no catalogue renders the whole flow.
        self.assertEqual(len(fields), wording.count(": String = \""), wording)

    def test_no_build_declares_a_step_of_its_own(self):
        for path in (ANDROID_HOST, ANDROID_ACTIVITY, DESKTOP_HOST, IOS_BRIDGE):
            body = text(path)
            for retired in ("STEP_WELCOME", "STEP_CREDENTIALS", "STEP_COMPLETION", "STEP_COUNT",
                            "STEP_ENCRYPTION", "STEP_SYNC"):
                self.assertNotIn(retired, body, "%s declares its own wizard step" % path.name)
        # One step table, and it is the foundation's.
        self.assertEqual(1, text(WIZARD).count("object SharedSetupSteps {"))
        self.assertNotIn("SharedSetupSteps {", text(ANDROID_HOST))

    def test_every_host_mounts_the_shared_screen(self):
        android = text(ANDROID_HOST).split("class SetupWizardComposeView(", 1)[1]
        self.assertIn("StartupSurface.Setup(state, strings, chrome,", android)
        desktop = text(DESKTOP_HOST)
        self.assertIn("creating = !controller.isInitialized()", desktop)
        self.assertIn("StartupSurface.Setup(", desktop)
        ios = text(IOS_BRIDGE)
        self.assertIn("StartupSurface.Setup(setup,", ios)
        self.assertIn("StartupPresentationContent(StartupPresentation(", ios)

    def test_the_hosts_keep_only_their_own_half(self):
        # Android: the picker and the storage contract stay in the activity; the view is a lifetime.
        activity = text(ANDROID_ACTIVITY)
        self.assertIn("internal fun chooseFirstRunBackup()", activity)
        self.assertIn("FinishIntroTask(", activity)
        self.assertNotIn("SharedSetupCredentialsScreen(", activity)
        # The desktop keeps its file chooser and its vault controller.
        desktop = text(DESKTOP_HOST)
        self.assertIn("DesktopSavePicker.openEncryptedBackup(window)", desktop)
        self.assertIn("controller.createVault(", desktop)
        # iOS keeps the store behind its action interface.
        ios = text(IOS_BRIDGE)
        self.assertIn("interface UnlockActions", ios)
        self.assertIn("actions.create(password, confirmation, enrollBiometrics)", ios)

    def test_the_android_translation_maps_every_field(self):
        mapper = text(ANDROID_MAPPER)
        wording = text(WIZARD_STRINGS)
        fields = re.findall(r"val (\w+): String = ", wording)
        for field in fields:
            self.assertIn("%s = res.getString(" % field, mapper,
                          "AndroidSetupWizardStrings never resolves %s" % field)
        self.assertIn("SharedSetupWizardStrings(", mapper)
        self.assertNotIn("object SetupWizardStrings", mapper)


if __name__ == "__main__":
    unittest.main()
