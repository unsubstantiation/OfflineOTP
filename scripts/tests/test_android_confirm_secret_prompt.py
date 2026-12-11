"""Guard for Android's confirmed-secret prompt.

Two preferences — the vault credentials and the separate export/backup password — asked for the same
thing: a password typed twice, in a native field pair handed to the shared
`ConfirmedSecretPreferenceDialog`, because the shared shell must never read a credential. The screen
carried two hand-written copies of that setup: the same inflate, the same `isSaveEnabled = false`, the
same accessibility and autofill blocking, the same hidden buttons, the same wipe on close and dismiss,
and the same session check around the save. Both copies had to be edited together, and one of them was
already the only place a `component_password` inflation could drift.

The prompt is one private helper now, and the two entry points are three lines of delegation each. What
this guard holds:

* one `component_password` inflation and one host construction on the screen, so a third copy cannot
  appear;
* both preferences still go through the helper, so neither can quietly go back to building its own;
* the field is still non-remembering, still blocked from accessibility and autofill when the settings say
  so, and still wiped on both close paths — the security behaviour, not the shape, is the point. The two
  close paths are one now: the prompt rides the tracked-prompt scaffold and its `onDismiss` hook, so the
  wipe and the field release happen on every dismissal — close, save, back, tap-outside — in one place;
* the save is still gated on the same session the prompt opened with.
"""

import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
ACTIVITY = ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/SettingsActivity.kt"
HOST = ROOT / "ui/src/androidMain/kotlin/com/fairuniversal/offlineotp/ui/host/ComposeDialogViews.kt"
SHARED = ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/ConfirmedSecretPreferenceDialog.kt"


class ConfirmedSecretPromptTest(unittest.TestCase):
    def setUp(self):
        self.text = ACTIVITY.read_text(encoding="utf-8")
        self.helper = self.text[self.text.index("private fun showConfirmedSecretPrompt("):
                                 self.text.index("private fun showSharedAuthenticationPassword()")]

    def test_the_screen_inflates_the_field_pair_once(self):
        self.assertEqual(
            1,
            self.text.count("inflate(R.layout.component_password"),
            "the password field pair is inflated more than once",
        )

    def test_the_screen_builds_the_host_once(self):
        self.assertEqual(
            1,
            self.text.count("ConfirmedSecretPreferenceComposeView(this,"),
            "the confirmed-secret host is constructed in more than one place",
        )

    def test_both_preferences_delegate_to_the_one_prompt(self):
        for name in ("showSharedAuthenticationPassword", "showSharedSeparateBackupPassword"):
            start = self.text.index("private fun %s() {" % name)
            body = self.text[start:self.text.index("\n    }\n", start)]
            self.assertIn("showConfirmedSecretPrompt(", body, "%s builds its own prompt again" % name)
            self.assertNotIn("component_password", body, "%s inflates its own field pair" % name)
            self.assertNotIn("TextWatcher", body, "%s watches its own fields" % name)

    def test_the_helper_keeps_the_credential_out_of_the_remembered_state(self):
        self.assertIn("password.isSaveEnabled = false; confirmation.isSaveEnabled = false", self.helper)
        # One statement, both fields: `password.isSaveEnabled = false; confirmation.isSaveEnabled = false`.
        self.assertEqual(
            1,
            len(re.findall(r"^\s*password\.isSaveEnabled = false; confirmation\.isSaveEnabled = false$", self.helper, re.M)),
            "the two fields are configured in more than one statement",
        )
        self.assertIn("ConfirmedPasswordTransformationHelper.setup(layout, password, confirmation)", self.helper)

    def test_the_helper_blocks_accessibility_and_autofill_like_the_settings_ask(self):
        self.assertIn("if (settings!!.getBlockAccessibility()) {", self.helper)
        self.assertIn("View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS", self.helper)
        self.assertIn("if (settings!!.getBlockAutofill()) {", self.helper)
        self.assertIn("View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS", self.helper)

    def test_the_helper_wipes_both_fields_on_both_ways_out(self):
        # The setup wipe and the tracked-prompt `onDismiss` wipe — the scaffold fires the hook on every
        # dismissal path (save, back, tap-outside, programmatic close), so one hook covers every way out.
        self.assertEqual(
            2,
            self.helper.count('password.setText(""); confirmation.setText("")'),
            "a close path stopped wiping the typed credential",
        )
        self.assertEqual(1, self.helper.count("releaseInput()"), "a close path stopped releasing the native field")
        self.assertIn("showTrackedSettingsPrompt(onDismiss = {", self.helper,
                      "the prompt no longer rides the tracked-prompt scaffold's dismiss hook")

    def test_the_save_is_still_tied_to_the_session_that_opened_it(self):
        self.assertIn("val generation = overviewGeneration", self.helper)
        self.assertIn(
            "if (owned && matches && canGoBack && overviewSessionReady() && VaultSession.isCurrent(generation)) {",
            self.helper,
        )

    def test_each_preference_keeps_its_own_validity_rule(self):
        auth = self.text[self.text.index("private fun showSharedAuthenticationPassword() {"):]
        auth = auth[:auth.index("\n    }\n")]
        self.assertIn("CredentialPolicy.canSaveCredentials(", auth)
        self.assertIn("Constants.AUTH_MIN_PASSWORD_LENGTH", auth)
        backup = self.text[self.text.index("private fun showSharedSeparateBackupPassword() {"):]
        backup = backup[:backup.index("\n    }\n")]
        self.assertIn("InputPolicy.MAX_TEXT_CHARS", backup)
        # Blank in both fields clears the separate credential, so this prompt starts valid.
        self.assertIn("initiallyValid = true", backup)
        self.assertIn("initiallyValid = false", auth)

    def test_both_sides_of_the_shared_dialog_still_exist(self):
        self.assertIn("fun ConfirmedSecretPreferenceDialog(", SHARED.read_text(encoding="utf-8"))
        self.assertIn("ConfirmedSecretPreferenceDialog(", HOST.read_text(encoding="utf-8"))
        self.assertIn("AndroidView(factory = { field })", HOST.read_text(encoding="utf-8"))


if __name__ == "__main__":
    unittest.main()
