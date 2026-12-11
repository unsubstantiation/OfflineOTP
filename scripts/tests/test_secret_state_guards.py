"""Guards for secret-bearing widget state and cleanup.

A password/PIN/seed widget that saves its text into Android view state leaks the secret into
the system's saved-state store (and onto the recent-tasks snapshot path), so the layouts of the
credential, authentication, intro, manual-entry and backup-password screens must keep
``android:saveEnabled="false"`` on those inputs, and the owning widgets must clear their text
when they hand ownership to a task or go away.
"""
import re
import unittest
from pathlib import Path
from xml.etree import ElementTree as ET

ROOT = Path(__file__).resolve().parents[2]
RES = ROOT / "app/src/main/res"
ANDROID = "{http://schemas.android.com/apk/res/android}"

# layout file -> ids of the secret-bearing inputs in that layout
SECRET_INPUTS = {
    "component_password.xml": {"passwordEntry", "passwordConfirm"},
    "content_authenticate.xml": {"passwordEdit"},
}


def layout_inputs(layout):
    root = ET.parse(layout).getroot()
    for element in root.iter():
        if element.tag.endswith("EditText") or "TextInputEditText" in element.tag:
            yield element


class SecretWidgetStateTest(unittest.TestCase):
    def test_hardware_page_has_no_hidden_secret_widgets(self):
        self.assertFalse((RES / "layout/activity_hardware_keys.xml").exists(),
                         "the page is the activity's content; a layout could hold a second control")
        activity = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/HardwareKeyActivity.kt").read_text()
        for legacy in ("EditText", "TextView", "LinearLayout", "Button(", "performClick", "hardwareTargets", "String(typedPassword)"):
            self.assertNotIn(legacy, activity)
        self.assertIn("typedPassword.copyOf()", activity)
        self.assertIn("typedPassword.fill", activity)
        self.assertIn("owned?.fill", activity)

    def test_hardware_unlock_has_no_hidden_pin_buffer(self):
        self.assertFalse((RES / "layout/activity_hardware_unlock.xml").exists(),
                         "the window is an empty frame built in the activity")
        activity = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/HardwareUnlockActivity.kt").read_text()
        for legacy in ("EditText", "String(typedPin)", "pin.setText", "findViewById"):
            self.assertNotIn(legacy, activity)
        self.assertIn("unlock(typedPin.copyOf())", activity)
        # The PIN buffer is owned by the shared handoff (wiped by it if never taken) and wiped by
        # the worker that took it, rather than by an ad-hoc wipe at each exit of this activity.
        self.assertIn("OperationHandoff<CharArray, Unit>(chars", activity)
        self.assertIn("supplied.fill(", activity)

    def test_secret_inputs_do_not_save_view_state(self):
        problems = []
        for layout_name, ids in SECRET_INPUTS.items():
            layout = RES / "layout" / layout_name
            self.assertTrue(layout.is_file(), f"{layout_name} is missing")
            for element in layout_inputs(layout):
                element_id = element.get(ANDROID + "id", "")
                element_id = element_id.replace("@+id/", "").replace("@id/", "")
                if element_id in ids:
                    if element.get(ANDROID + "saveEnabled") != "false":
                        problems.append(f"{layout_name}: {element_id} lacks android:saveEnabled=\"false\"")
        self.assertEqual([], problems,
                         "secret-bearing inputs must not persist their text as view state")

    def test_every_declared_secret_input_layout_is_covered(self):
        """A layout gaining a password/secret input must be added to SECRET_INPUTS."""
        known = set(SECRET_INPUTS)
        for layout in sorted((RES / "layout").glob("*.xml")):
            for element in layout_inputs(layout):
                element_id = element.get(ANDROID + "id", "").replace("@+id/", "").replace("@id/", "")
                if re.search(r"password|secret", element_id, re.IGNORECASE):
                    self.assertIn(layout.name, known,
                                  f"{layout.name} has a secret-looking input {element_id}; "
                                  "add it to SECRET_INPUTS or rename it")


class SecretWidgetCleanupTest(unittest.TestCase):
    def app_source(self, relative):
        return (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp" / relative).read_text(encoding="utf-8")

    def test_authentication_clears_input_on_task_handoff_and_teardown(self):
        text = self.app_source("Activities/AuthenticateActivity.kt")
        self.assertIn("startBackgroundTask(task)\n        } finally {\n            // The task owns its immutable copy; do not leave another copy in the UI widget.\n            clearPasswordInput()", text)
        self.assertIn("override fun onDestroy() {\n        biometricAttempt.close(); hardwareAttempt.close()\n        clearPasswordInput()", text)

    def test_the_shared_entry_form_clears_secrets_on_dismissal(self):
        """The shared form is what holds the typed secrets now."""
        shared = (ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/SharedManualEntryDialog.kt").read_text()
        # Dismissal resets the draft to an empty one, and a submit scrubs the copy that leaves.
        self.assertIn("input = PortableEntryDraft()", shared)
        self.assertIn("secretFormSubmit(input, PortableEntryDraft::withoutSecrets", shared)
        submit_rule = (ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/FormSubmit.kt").read_text()
        # The shared rule owns the order: snapshot, wipe the live draft, only then submit.
        self.assertLess(submit_rule.index("update(wipe(current))"), submit_rule.index("submit(submitted)"))
        picker_tail = (ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/SharedArtworkThumbnailPicker.kt").read_text()
        self.assertIn("chosen.ifEmpty { initial }", picker_tail)
        model = (ROOT / "ui-model/src/jvmHostMain/kotlin/com/fairuniversal/offlineotp/ui/vault/ManualEntryInput.kt").read_text()
        self.assertIn("fun withoutSecrets()", model)

    def test_password_prompt_clears_when_dismissed(self):
        """The prompt that replaced the AppCompat dialog clears both fields on dismiss."""
        self.assertFalse((ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Dialogs/PasswordEntryDialog.kt").exists())
        text = (ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/EncryptedExportDialog.kt").read_text()
        self.assertIn('fun clear() { password = ""; confirmation = ""; recoveryPassword = "" }', text)
        self.assertIn("fun dismiss() { clear(); onDismiss() }", text)
        # Nothing else may keep the typed secrets: clearing is the only way they leave the dialog.
        self.assertEqual(1, text.count('password = ""; confirmation = ""; recoveryPassword = ""'))

    def test_intro_clears_credentials_after_transfer(self):
        # The shared wizard holds the typed password; the activity must drop that snapshot once
        # setup owns it, and the wizard's close() clears it again on teardown.
        text = self.app_source("Activities/IntroScreenActivity.kt")
        setup = text.split("internal fun createInitialVaultFromSetup", 1)[1]
        setup = setup.split("internal fun chooseFirstRunBackup", 1)[0]
        self.assertIn("wizard.clearCredentials()", setup)
        self.assertLess(setup.index("wizard.clearCredentials()"), setup.index("saveSettings("))
        self.assertIn("override fun onDestroy() {\n        wizardView?.close(); wizardView = null", text)
        # The rule is the shared state's: teardown closes and clears, and the host only forwards.
        wizard = (ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/unlock/SharedSetupWizard.kt").read_text()
        close = wizard.split("fun close() {", 1)[1].split("fun goBack", 1)[0]
        self.assertIn("closed = true", close)
        self.assertIn("clearCredentials()", close)

    def test_password_encrypted_preference_keeps_no_decrypted_field(self):
        text = self.app_source("Activities/SettingsActivity.kt").split("private fun showSharedSeparateBackupPassword", 1)[1].split("private fun showSharedBackupPasswordSource", 1)[0]
        self.assertNotRegex(text, r"private var (plain|decrypted)\w*[Pp]assword", text)


if __name__ == "__main__":
    unittest.main()
