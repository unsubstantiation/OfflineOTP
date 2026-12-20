"""Guards for the active shared credential policy and Android Compose adapter."""
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
POLICY = ROOT / "jvm-adapters/src/main/kotlin/com/fairuniversal/offlineotp/Utilities/CredentialPolicy.kt"
ACTIVITY = ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/SettingsActivity.kt"


class CredentialGatingGuardTest(unittest.TestCase):
    def setUp(self):
        self.text = POLICY.read_text()

    def test_save_state_comes_from_the_shared_predicate(self):
        form = ACTIVITY.read_text().split("private fun showSharedAuthenticationPassword", 1)[1].split("private fun showSharedSeparateBackupPassword", 1)[0]
        self.assertIn("AndroidAuthenticationPasswordEntry.entry(this)", form)
        common = (ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/SharedAuthenticationPasswordEntry.kt").read_text()
        self.assertIn("AuthenticationPasswordPolicy::valid", common)
        # Validity is derived from the supplied predicate, never a manually latched flag.
        portable = (ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/AuthenticationPasswordPolicy.kt").read_text()
        self.assertIn("PortableInputBounds.MIN_PASSWORD_CHARS", portable)
        pair = (ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/unlock/SharedCredentialPair.kt").read_text()
        self.assertIn("canConfirm(password, confirmation)", pair)

    def test_a_too_short_credential_does_not_leave_save_enabled(self):
        self.assertIn("PasswordPairPolicy.valid(typed, confirmed, minLength, InputPolicy.MAX_TEXT_CHARS, allowEmpty = false)", self.text)
        domain = (ROOT / "shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/PasswordPairPolicy.kt").read_text()
        for marker in ("password.length in minimum..maximum", "password == confirmation",
                       "hasUnpairedSurrogates(password)", "hasUnpairedSurrogates(confirmation)"):
            self.assertIn(marker, domain)

    def test_none_and_device_stay_saveable_without_a_credential(self):
        self.assertIn("method == Constants.AuthMethod.NONE || method == Constants.AuthMethod.DEVICE", self.text)

    def test_the_minimum_comes_from_the_shared_constant(self):
        portable = (ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/AuthenticationPasswordPolicy.kt").read_text()
        self.assertIn("PortableInputBounds.MIN_PASSWORD_CHARS", portable)
        flow = (ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/CredentialsChangeFlow.kt").read_text()
        self.assertIn("AuthenticationPasswordPolicy.valid(password, password)", flow)
        self.assertIn("credentialsFlow.begin(", ACTIVITY.read_text())
        self.assertNotIn("AUTH_MIN_PIN_LENGTH", self.text)
