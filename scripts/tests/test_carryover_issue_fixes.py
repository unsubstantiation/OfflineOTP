"""Regression guards for OfflineOTP's upstream-issue carry-over pass (issue #39).

Four confirmed defects from the upstream triage are pinned here:

1. **#591 — the first-run wizard forced portrait.** ``IntroScreenActivity`` carried
   ``android:screenOrientation="portrait"``. Removing the lock alone was not enough: the
   wizard commits the vault on its last slide, so a rotation had to keep the completed
   outcome (and the one-use derived-key handoff) instead of re-running setup or stranding the
   user on a slide that can no longer advance.

2. **#712 — re-lock on inactivity ignored background/screen-off time.** The inactivity
   deadline was a ``Handler`` delay cancelled in ``onPause``/restarted on ``onResume``, so the
   time spent with the screen off never counted. ``ScreenTimerController`` now keeps an
   ``elapsedRealtime`` deadline across the suspension and ``MainActivity`` checks it before
   re-arming. The accessor's fallback must also match the preference's 30-second default
   instead of a hardcoded zero that silently disables the timer.

3. **#880 — the "Hidden" placeholder wrapped onto two lines.** The three card layouts now keep
   the localized label on one auto-sized line.

4. **#805 — the keyboard hid the entry dialog's Save/Cancel buttons.** The entry and password
   dialogs ask the window to resize with the IME instead of being panned.
"""
import re
import unittest
from pathlib import Path
from xml.etree import ElementTree as ET

ROOT = Path(__file__).resolve().parents[2]
ANDROID = "{http://schemas.android.com/apk/res/android}"
MANIFEST = ROOT / "app/src/main/AndroidManifest.xml"
KOTLIN_APP = ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp"
KOTLIN_CORE = ROOT / "core/src/main/kotlin/com/fairuniversal/offlineotp"
LAYOUTS = ROOT / "app/src/main/res/layout"
VALUES = ROOT / "app/src/main/res/values"


def read(path):
    return Path(path).read_text(encoding="utf-8")


class IntroScreenOrientationTest(unittest.TestCase):
    """#591: no forced orientation, and a completed setup survives recreation."""

    def test_no_activity_forces_an_orientation(self):
        root = ET.parse(MANIFEST).getroot()
        locks = []
        for activity in root.iter("activity"):
            value = activity.get(ANDROID + "screenOrientation")
            if value is not None:
                locks.append((activity.get(ANDROID + "name"), value))
        self.assertEqual([], locks, "activities must follow the user's auto-rotate setting")

    def test_intro_activity_stays_unexported_and_themed(self):
        root = ET.parse(MANIFEST).getroot()
        intro = [a for a in root.iter("activity")
                 if a.get(ANDROID + "name") == ".Activities.IntroScreenActivity"]
        self.assertEqual(1, len(intro))
        self.assertEqual("false", intro[0].get(ANDROID + "exported"))

    def test_setup_outcome_is_saved_and_restored(self):
        text = read(KOTLIN_APP / "Activities/IntroScreenActivity.kt")
        self.assertIn('outState.putBoolean(STATE_SETUP_FINISHED, setupFinished)', text)
        self.assertIn("savedInstanceState?.getBoolean(STATE_SETUP_FINISHED, false) == true", text)
        # A recreation of a finished setup republishes completion to the wizard chrome.
        self.assertIn("if (setupFinished) wizard.render(navigationBusy(), true)", text)
        # Only the outcome is saved: no key material or credential may enter the saved-state bundle.
        saved_body = text.split("override fun onSaveInstanceState(outState: Bundle) {", 1)[1]
        saved_body = saved_body.split("\n    }", 1)[0]
        self.assertIn("outState.putBoolean", saved_body)
        self.assertNotIn("encryptionKey", saved_body)
        self.assertNotIn("password", saved_body)
        self.assertNotIn("putByteArray", saved_body)

    def test_completed_setup_does_not_run_again_after_recreation(self):
        text = read(KOTLIN_APP / "Activities/IntroScreenActivity.kt")
        # Provisioning runs only from the wizard's explicit create-or-restore action, so reaching a
        # step can never create a vault by itself.
        self.assertNotIn("getCount() - 1", text)
        self.assertIn("onCreateVault = { choice, password, syncEnabled ->", text)
        self.assertIn("onRestore = { chooseFirstRunBackup() }", text)
        self.assertIn("if (!setupFinished) return\n        setResult(RESULT_OK", text,
                      "an unfinished setup must not finish the activity")
        self.assertIn("if (setupFinished) wizard.render(navigationBusy(), true)", text,
                      "the restored outcome must reach the wizard after recreation")

    def test_derived_key_is_published_as_soon_as_the_vault_is_committed(self):
        text = read(KOTLIN_APP / "Activities/IntroScreenActivity.kt")
        self.assertIn("VaultSession.offerDerivedKey(it.copyOf(), result.generation)", text,
                      "a rotation before onSendActivityResult must not drop the derived key")


class InactivityRelockTest(unittest.TestCase):
    """#712: background time counts, and the default delay matches the preference."""

    def test_controller_keeps_the_deadline_across_a_suspension(self):
        text = read(KOTLIN_CORE / "Utilities/ScreenTimerController.kt")
        self.assertIn("fun suspendInactivity()", text)
        self.assertIn("fun hasInactivityExpired(): Boolean", text)
        self.assertIn("fun suspendForeground()", text)
        self.assertIn("domain.InactivityPolicy()", text)
        policy = read(ROOT / "shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/SessionAuthority.kt")
        self.assertRegex(policy, r"private var deadline: Long\? = null")
        suspend = text.split("fun suspendInactivity()", 1)[1].split("fun hasInactivityExpired", 1)[0]
        self.assertNotIn("inactivity.cancel()", suspend,
                         "suspending must keep the deadline: background time is not free time")

    def test_main_activity_checks_expiry_before_rearming(self):
        text = read(KOTLIN_APP / "Activities/MainActivity.kt")
        self.assertIn("screenTimers?.suspendForeground()", text)
        resume = text.split("public override fun onResume()", 1)[1].split("public override fun onPause", 1)[0]
        self.assertIn("if (inactivityRelockExpired())", resume)
        self.assertIn("authenticate(R.string.auth_msg_authenticate)", resume)
        # The re-arm has to happen before the unlock, or the unlock would immediately look
        # idle again; both must follow the expiry check that decides to relock.
        expired = resume.index("if (inactivityRelockExpired())")
        rearm = resume.index("restartInactivityTimer()", expired)
        unlock = resume.index("authenticate(R.string.auth_msg_authenticate)", expired)
        self.assertLess(expired, rearm)
        self.assertLess(rearm, unlock)

    def test_delay_default_matches_the_preference_resource(self):
        settings = read(KOTLIN_APP / "Utilities/Settings.kt")
        accessor = settings.split("fun getAuthInactivityDelay()", 1)[1].split("fun ", 1)[0]
        self.assertIn("R.integer.settings_default_auth_inactivity_delay", accessor,
                      "the accessor must fall back to the same default the preference uses")
        values = read(VALUES / "settings.xml")
        default = re.search(r'<integer name="settings_default_auth_inactivity_delay">(\d+)</integer>',
                            values)
        self.assertIsNotNone(default)
        self.assertGreater(int(default.group(1)), 0, "a zero default would disable the timer")

    def test_preference_dependency_and_bounds_stay_declared(self):
        prefs = read(ROOT / "app/src/main/res/xml/preferences.xml")
        self.assertIn('android:dependency="@string/settings_key_auth_inactivity"', prefs)
        values = read(VALUES / "settings.xml")
        self.assertIn('<integer name="settings_auth_min_inactivity_delay">', values)


class HiddenLabelTranslationTest(unittest.TestCase):
    """#880's line-fitting half retired with the cards it described; the translations did not.

    `label_hidden` used to be printed by the three `component_card_*` layouts, which P6 deleted. The name
    is now dormant — translated in thirty locales and read by no source — and this guard keeps it that
    way: the moment someone revives a card that prints a hidden-token placeholder, the sentence has to be
    the finished translation, not a fresh hardcoded symbol.
    """

    def test_the_label_stays_translatable(self):
        values = read(VALUES / "strings_main.xml")
        self.assertIn('<string name="label_hidden">', values,
                      "the localized label must not be replaced by a hardcoded symbol")
        locales = [p for p in (ROOT / "app/src/main/res").glob("values-*/strings_main.xml")
                   if 'name="label_hidden"' in read(p)]
        self.assertGreater(len(locales), 10, "the translated hidden label disappeared")


class DialogImeTest(unittest.TestCase):
    """#805: the entry and password dialogs resize with the keyboard."""

    def test_entry_dialog_resizes_with_the_ime(self):
        text = read(KOTLIN_APP / "Dialogs/ManualEntryDialog.kt")
        self.assertIn("ActivityContentInsets.installDialog(", text)
        self.assertNotIn("SOFT_INPUT_ADJUST_RESIZE", text)
        dialog = ET.parse(LAYOUTS / "dialog_manual_entry.xml").getroot()
        self.assertEqual("ScrollView", dialog.tag,
                         "the entry form must stay scrollable so Save/Cancel remain reachable")

    def test_password_prompt_is_the_shared_compose_dialog(self):
        # The AppCompat password dialog is gone. What replaced it is a Compose host, so the prompt
        # follows the keyboard through Compose's insets instead of a window soft-input flag.
        self.assertFalse((KOTLIN_APP / "Dialogs/PasswordEntryDialog.kt").exists())
        self.assertFalse((LAYOUTS / "dialog_password_entry.xml").exists())
        views = (ROOT / "ui/src/androidMain/kotlin/com/fairuniversal/offlineotp/ui/host/ComposeDialogViews.kt").read_text()
        self.assertIn("class EncryptedExportComposeView(", views)
        self.assertIn("class EncryptedRestorePasswordComposeView(", views)
        self.assertNotIn("SOFT_INPUT_ADJUST_RESIZE", views)


if __name__ == "__main__":
    unittest.main()
