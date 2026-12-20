"""Source contracts for the common credential renderer; not IME/device execution."""
from pathlib import Path
import unittest
from test_ios_swift_kotlin_call_sites import blank_comments

ROOT = Path(__file__).resolve().parents[2]
UNLOCK = ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/unlock"


class SharedCredentialFieldTest(unittest.TestCase):
    def test_renderer_is_common_masked_bounded_and_not_a_state_owner(self):
        source = (UNLOCK / "SharedCredentialField.kt").read_text(encoding="utf-8")
        for marker in ("PasswordVisualTransformation()", "KeyboardType.Password",
                       "PortableInputBounds.MAX_TEXT_CHARS", "enabled && it.length <= maxChars",
                       "if (enabled) onSubmit()", "Key.NumPadEnter", "KeyEventType.KeyUp"):
            self.assertIn(marker, source)
        for forbidden in ("rememberSaveable", "mutableStateOf", "AndroidView(",
                          "android.widget", "platform.UIKit", "java.awt"):
            self.assertNotIn(forbidden, source)

    def test_unlock_uses_the_common_field_and_keeps_clear_before_submit(self):
        source = (UNLOCK / "SharedUnlockScreen.kt").read_text(encoding="utf-8")
        self.assertIn("else SharedCredentialField(", source)
        self.assertNotIn("OutlinedTextField(", source)
        self.assertIn("label = strings.passwordLabel", source)
        self.assertIn("onSubmit = submitPassword", source)
        submit = source.split("val submitted = password", 1)[1]
        self.assertLess(submit.index('password = ""'), submit.index("onSubmit(submitted)"))
        self.assertNotIn("rememberSaveable", blank_comments(source))

    def test_autofill_provenance_is_not_inferred_from_regular_edits(self):
        source = (UNLOCK / "SharedCredentialField.kt").read_text()
        self.assertIn("onValueChange = { if (enabled && it.length <= maxChars) onValueChange(it) }", source)
        self.assertIn("onAutofillText { text ->", source)
        self.assertIn("onFillData { data ->", source)
        self.assertIn("data.textValue?.toString()", source)
        host = (ROOT / "ui-foundation/src/androidMain/kotlin/com/fairuniversal/offlineotp/ui/host/ComposeDialogViews.kt").read_text().split("class AuthenticationComposeView(", 1)[1].split("class ConfirmedSecretPreferenceComposeView", 1)[0]
        receiver = host.split("fun receiveAutofill(value: String)", 1)[1].split("fun clearCredential", 1)[0]
        self.assertIn("closed || !hostForeground || busy || blockAutofill", receiver)
        self.assertIn("if (autoUnlockAfterAutofill) selectAction", receiver)
        self.assertLess(host.index("val value = credential.take()"), host.index("onUnlock(value)"))
        self.assertIn("if (!foreground) { feedback = null; credential.clear() }", host)

    def test_common_input_clears_on_disposal_and_can_restore_focus_and_keyboard(self):
        source = (UNLOCK / "SharedCredentialInput.kt").read_text()
        self.assertIn("DisposableEffect(state) { onDispose { state.close() } }", source)
        self.assertIn("focus.requestFocus(); keyboard?.show()", source)
        self.assertNotIn("rememberSaveable", source)
        self.assertIn('fun clear() { value = ""; revealed = false }', source)
        self.assertIn("if (closed) return null", source)


if __name__ == "__main__":
    unittest.main()
