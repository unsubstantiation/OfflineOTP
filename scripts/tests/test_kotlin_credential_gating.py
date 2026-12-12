"""Guards for the active shared credential policy and Android Compose adapter."""
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
POLICY = ROOT / "core/src/main/kotlin/com/fairuniversal/offlineotp/Utilities/CredentialPolicy.kt"
ACTIVITY = ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/SettingsActivity.kt"


class CredentialGatingGuardTest(unittest.TestCase):
    def setUp(self):
        self.text = POLICY.read_text()

    def test_save_state_comes_from_the_shared_predicate(self):
        form = ACTIVITY.read_text().split("private fun showSharedAuthenticationPassword", 1)[1].split("private fun showSharedSeparateBackupPassword", 1)[0]
        self.assertIn("CredentialPolicy.canSaveCredentials(", form)
        # Validity is derived from the supplied predicate, never a manually latched flag.
        self.assertIn("Constants.AUTH_MIN_PASSWORD_LENGTH", form)
        pair = (ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/unlock/SharedCredentialPair.kt").read_text()
        self.assertIn("canConfirm(password, confirmation)", pair)

    def test_a_too_short_credential_does_not_leave_save_enabled(self):
        self.assertIn("typed.length >= minLength", self.text)
        # A lone surrogate collapses at the KDF to U+FFFD, so the form rejects it outright.
        self.assertIn("typed == confirmed", self.text)
        self.assertIn("hasUnpairedSurrogates(typed)", self.text)
        self.assertIn("hasUnpairedSurrogates(confirmed)", self.text)
        self.assertIn("typed.length <= InputPolicy.MAX_TEXT_CHARS", self.text)

    def test_none_and_device_stay_saveable_without_a_credential(self):
        self.assertIn("method == Constants.AuthMethod.NONE || method == Constants.AuthMethod.DEVICE", self.text)

    def test_the_minimum_comes_from_the_shared_constant(self):
        self.assertIn("AuthMethod.PASSWORD, Constants.AUTH_MIN_PASSWORD_LENGTH, value, repeated", ACTIVITY.read_text())
        self.assertNotIn("AUTH_MIN_PIN_LENGTH", self.text)
