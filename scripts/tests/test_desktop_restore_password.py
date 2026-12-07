"""First-run restore on the desktop must not ask for the new vault password twice.

F24: the wizard's step 2 owns the new password, and `NewVaultRestoreDialog` then asked for it again
plus a confirmation, so a desktop restore typed the same secret twice. The dialog takes the password
the host already holds (`knownNewPassword`) and hides its own two fields; the iPhone, which mounts the
same dialog without a wizard password to hand, keeps the fields.
"""

import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
DIALOG = ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/unlock/NewVaultRestoreDialog.kt"
DESKTOP = ROOT / "desktop-compose/src/main/kotlin/com/fairuniversal/offlineotp/desktop/compose/ComposeMain.kt"
IOS = ROOT / "ui-foundation/src/iosMain/kotlin/com/fairuniversal/offlineotp/ui/unlock/NewVaultRestoreViewController.kt"


class RestorePasswordPromptTest(unittest.TestCase):
    def test_the_fields_are_gated_on_a_host_password(self):
        dialog = DIALOG.read_text(encoding="utf-8")
        self.assertIn("knownNewPassword: String? = null", dialog)
        content = dialog.split("if (knownNewPassword == null) {", 1)
        self.assertEqual(2, len(content), "the two new-password fields must sit behind one condition")
        self.assertIn("strings.newVaultPasswordField", content[1])
        self.assertIn("strings.confirmNewVaultPasswordField", content[1])

    def test_confirm_needs_the_backup_password_only_when_the_host_has_one(self):
        dialog = DIALOG.read_text(encoding="utf-8")
        self.assertIn("(knownNewPassword != null || (newPassword.isNotEmpty() && newPassword == confirmation))", dialog)
        self.assertIn("val password = knownNewPassword ?: newPassword", dialog,
                      "the host's password is submitted as typed, never re-collected")

    def test_the_desktop_hands_over_the_wizards_password(self):
        desktop = DESKTOP.read_text(encoding="utf-8")
        self.assertIn("knownNewPassword = setup.passwordSnapshot()", desktop)

    def test_the_iphone_keeps_its_own_fields(self):
        ios = IOS.read_text(encoding="utf-8")
        self.assertNotIn("knownNewPassword", ios,
                         "the iPhone has no wizard password to hand, so the dialog must ask there")


if __name__ == "__main__":
    unittest.main()
