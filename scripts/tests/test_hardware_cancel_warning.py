"""Guards for the "a canceled hardware command may already have reached the key" warning.

Canceling a delete, rename or counter calculation cannot undo a command the key may already have
received. Android has always reported that from its busy dialog (`interruptedMessage`); the desktop
OATH form used to close silently and drop the late result, so a user who dismissed while a mutation
was in flight saw nothing. The desktop form now returns the warning and its Compose host shows it.

A guard failure means the warning became silent again on one of the hosts, or the kind-specific
wording (which tells the user to read the key before retrying) was dropped.
"""

import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
DESKTOP_CONTROL = ROOT / "desktop/src/main/kotlin/com/fairuniversal/offlineotp/desktop/control"
DESKTOP_COMPOSE = ROOT / "desktop-compose/src/main/kotlin/com/fairuniversal/offlineotp/desktop/compose/ComposeMain.kt"
ANDROID_MAIN = ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp"


class HardwareCancelWarningGuardTest(unittest.TestCase):
    def setUp(self):
        self.oath = (DESKTOP_CONTROL / "DesktopHardwareOath.kt").read_text()
        self.compose = DESKTOP_COMPOSE.read_text()
        self.android = (ANDROID_MAIN / "Activities/HardwareKeyActivity.kt").read_text()

    def test_desktop_dismissal_returns_the_warning_for_a_command_in_flight(self):
        dismiss = self.oath.split("fun dismiss(request: Request): String?", 1)[1].split("fun close()", 1)[0]
        self.assertIn("val inFlight = work", dismiss)
        self.assertIn("return inFlight?.interruptedMessage", dismiss)
        self.assertIn("if (pending !== request) return null", dismiss)

    def test_each_irreversible_command_names_the_uncertainty(self):
        work = self.oath.split("private class Work(", 1)[1].split("fun cancel()", 1)[0]
        self.assertIn("val interruptedMessage: String?", work)
        for kind, phrase in (
            ("Rename canceled.", "\"Rename canceled."),
            ("Deletion canceled.", "\"Deletion canceled."),
            ("Counter code canceled.", "\"Counter code canceled."),
        ):
            self.assertIn(phrase, self.oath, kind)
            self.assertIn("may already have", self.oath)
            self.assertIn("read the key", self.oath)
        # A time-based read or code leaves nothing uncertain behind.
        self.assertIn("else -> null", self.oath)

    def test_the_compose_host_shows_the_warning(self):
        self.assertIn("hardwareOath.dismiss(request)?.let { warning -> copyNotice = warning; revision++ }",
                      self.compose)
        self.assertIn("hardwareCopy.dismiss(request)?.let { warning -> copyNotice = warning; revision++ }",
                      self.compose)

    def test_a_canceled_seed_export_warns_like_the_android_copy_flow(self):
        copy = (DESKTOP_CONTROL / "DesktopHardwareCopy.kt").read_text()
        dismiss = copy.split("fun dismiss(request: Request): String?", 1)[1].split("fun close()", 1)[0]
        self.assertIn("val writing = work != null", dismiss)
        self.assertIn("return if (writing) VaultSentences.hardware.seedUncertain else null", dismiss)
        # The cancel-path wording lives in the shared catalogue beside the rename/delete pair;
        # DesktopHardwareCopy reads it instead of keeping its own.
        catalogue = (ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/VaultHardwareStrings.kt").read_text()
        self.assertIn("val seedUncertain: String =", catalogue)
        self.assertIn("It may already have completed; check the key before retrying; no automatic retry was made. Vault unchanged.", catalogue)
        # Android's copy flow carries the matching interruption resource, pinned to the catalogue.
        self.assertIn("R.string.hardware_copy_uncertain", self.android)

    def test_android_still_reports_the_interruption_from_its_busy_dialog(self):
        run_operation = self.android.split("private fun <T> runOperation(", 1)[1].split("private fun listAccounts(", 1)[0]
        self.assertIn("interruptedMessage: Int? = null", run_operation)
        self.assertIn("if (interruptedMessage != null && sessionReady()) showHardwareStatus(interruptedMessage)",
                      run_operation)
        for resource in ("R.string.hardware_delete_uncertain", "R.string.hardware_rename_uncertain",
                         "R.string.hardware_hotp_uncertain"):
            self.assertIn(resource, self.android, resource)


if __name__ == "__main__":
    unittest.main()
