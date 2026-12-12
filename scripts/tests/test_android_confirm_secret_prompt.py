"""Android settings credentials render in common Compose; policy/session effects stay native.

These are source contracts, not proof that Android accessibility/autofill works on a device.
Runtime state behavior is also specified in CredentialPairStateTest in commonTest.
"""
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
ACTIVITY = ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/SettingsActivity.kt"
HOST = ROOT / "ui/src/androidMain/kotlin/com/fairuniversal/offlineotp/ui/host/ComposeDialogViews.kt"
PAIR = ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/unlock/SharedCredentialPair.kt"


class ConfirmedSecretPromptTest(unittest.TestCase):
    def setUp(self):
        self.text = ACTIVITY.read_text(encoding="utf-8")
        self.helper = self.text.split("private fun showConfirmedSecretPrompt(", 1)[1].split("private fun showSharedAuthenticationPassword()", 1)[0]
        self.host = HOST.read_text().split("class ConfirmedSecretPreferenceComposeView(", 1)[1].split("/** Full-screen shared About", 1)[0]
        self.pair = PAIR.read_text()

    def test_the_screen_no_longer_inflates_native_fields(self):
        self.assertNotIn("inflate(R.layout.component_password", self.text)
        self.assertFalse((ROOT / "app/src/main/res/layout/component_password.xml").exists())
        for token in ("TextInputEditText", "TextWatcher", "EditText", "findViewById"):
            self.assertNotIn(token, self.helper)
            self.assertNotIn(token + "(", self.host)

    def test_the_screen_builds_the_host_once(self):
        self.assertEqual(1, self.text.count("ConfirmedSecretPreferenceComposeView(this,"))

    def test_both_preferences_delegate_to_the_one_prompt(self):
        for name in ("showSharedAuthenticationPassword", "showSharedSeparateBackupPassword"):
            body = self.text.split("private fun " + name + "() {", 1)[1].split("\n    }\n", 1)[0]
            self.assertIn("showConfirmedSecretPrompt(", body)
            self.assertNotIn("TextWatcher", body)

    def test_transient_fields_and_visibility_live_in_common_code(self):
        self.assertIn("SharedCredentialPair(state,", self.host)
        self.assertEqual(2, self.pair.count("    SharedCredentialField("))
        self.assertNotIn("rememberSaveable", self.pair)
        self.assertIn("isSaveEnabled = false", self.host)
        self.assertIn("state.revealed) hideLabel else showLabel", self.pair)
        self.assertIn("state::toggleVisibility", self.pair)
        self.assertEqual(2, self.pair.count("revealed = state.revealed"))

    def test_protection_applies_to_the_actual_dialog_child(self):
        for policy in ("blockAccessibility", "blockAutofill"):
            self.assertIn(policy + " = settings!!.getBlock", self.helper)
        self.assertIn("if (blockAccessibility) setImportantForAccessibility(android.view.View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS)", self.host)
        self.assertIn("if (blockAutofill) setImportantForAutofill(android.view.View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS)", self.host)
        self.assertIn("object : AbstractComposeView(activity)", self.host)
        self.assertIn("AndroidView(factory = { protectedContent })", self.host)
        self.assertNotIn("AndroidView(factory = { field })", self.host)

    def test_clear_before_save_and_all_tracked_close_paths(self):
        self.assertIn("showTrackedSettingsPrompt(onDismiss = { host?.releaseInput(); Unit })", self.helper)
        self.assertIn("fun releaseInput() { state.close() }", self.host)
        self.assertLess(self.host.index("state.take()"), self.host.index("onSave(value)"))
        self.assertIn('closed = true; password = ""; confirmation = ""; revealed = false', self.pair)
        self.assertIn("DisposableEffect(state) { onDispose { state.close() } }", self.pair)
        self.assertIn("state.close(); onDismiss()", self.host)

    def test_the_save_is_tied_to_the_opening_session_and_revalidates(self):
        self.assertIn("val generation = overviewGeneration", self.helper)
        self.assertIn("owned && canGoBack && overviewSessionReady() && VaultSession.isCurrent(generation)", self.helper)
        self.assertIn("password == confirmation && canConfirm(password, confirmation)", self.pair)
        self.assertIn("if (!valid) return null", self.pair)
        self.assertIn("if (dismissals > 0) return", self.host)

    def test_each_preference_keeps_its_validity_rule(self):
        auth = self.text.split("private fun showSharedAuthenticationPassword() {", 1)[1].split("\n    }\n", 1)[0]
        backup = self.text.split("private fun showSharedSeparateBackupPassword() {", 1)[1].split("\n    }\n", 1)[0]
        self.assertIn("CredentialPolicy.canSaveCredentials(", auth)
        self.assertIn("Constants.AUTH_MIN_PASSWORD_LENGTH", auth)
        self.assertIn("InputPolicy.MAX_TEXT_CHARS", backup)
        self.assertIn("value == repeated", backup)
        self.assertIn("hasUnpairedSurrogates(value)", backup)
        self.assertNotIn("isNotEmpty()", backup, "blank pair must still clear backup credentials")

    def test_shared_shell_and_both_label_resources_remain(self):
        self.assertIn("ConfirmedSecretPreferenceDialog(", self.host)
        for label in ("settings_hint_password", "settings_hint_password_confirm",
                      "compose_email_show_password", "compose_email_hide_password"):
            self.assertIn("getString(R.string." + label + ")", self.helper)


if __name__ == "__main__":
    unittest.main()
