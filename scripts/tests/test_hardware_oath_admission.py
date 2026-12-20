"""Guards for the OATH calculation admission point.

`OathOperationPolicy` is the shared leaf that decides whether a hardware OATH code may be
calculated: a representable period (1..86400 seconds), or a counter-based credential only after
explicit consent. The Apple hardware reader has always used it. The JVM hosts left the decision to
their own dialogs and handed every credential straight to `HardwareOathClient.calculate`, so an
unconsented HOTP calculation could advance the counter that lives on the key.

A guard failure here means the admission moved back into a host, the consent flag became optional, or
the policy leaf lost a consumer again.
"""

import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
JVM_ADAPTERS_MAIN = ROOT / "jvm-adapters/src/main/kotlin/com/fairuniversal/offlineotp"
SHARED_DOMAIN = ROOT / "shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain"
ANDROID_MAIN = ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp"
DESKTOP_MAIN = ROOT / "desktop/src/main/kotlin/com/fairuniversal/offlineotp/desktop/control"
SWIFT = ROOT / "ios/App/Sources"


def read(path: Path) -> str:
    return path.read_text()


def call_arguments(text: str, start: int):
    """Top-level arguments of a call whose argument list starts at [start]."""
    depth = 0
    parts = []
    current = []
    for char in text[start:]:
        if char in "([{":
            depth += 1
        elif char in ")]}":
            depth -= 1
            if depth < 0:
                parts.append("".join(current).strip())
                return parts
        elif char == "," and depth == 0:
            parts.append("".join(current).strip())
            current = []
            continue
        current.append(char)
    raise AssertionError("unterminated call")


class OathCalculationAdmissionGuardTest(unittest.TestCase):
    def setUp(self):
        self.client = read(JVM_ADAPTERS_MAIN / "Utilities/HardwareOathClient.kt")
        self.policy = read(SHARED_DOMAIN / "OathOperationPolicy.kt")
        self.android = read(ANDROID_MAIN / "Activities/HardwareKeyActivity.kt")
        self.manager = read(DESKTOP_MAIN / "HardwareKeyManager.kt")

    def test_the_shared_policy_still_defines_the_rules(self):
        self.assertIn("fun permitsCalculation(period: Long, counterConsent: Boolean): Boolean", self.policy)
        self.assertIn("period in 1L..PortableInputLimits.MAX_PERIOD_SECONDS.toLong() ||", self.policy)
        self.assertIn("period == 0L && counterConsent", self.policy)
        self.assertIn("fun validTimeBasedPeriod(periodSeconds: Double): Boolean", self.policy)
        self.assertIn("PortableInputLimits.MAX_PERIOD_SECONDS.toDouble()", self.policy)

    def test_calculate_admits_through_the_policy_before_touching_the_key(self):
        calculate = self.client.split("fun calculate(", 1)[1].split("fun deleteFromKey(", 1)[0]
        self.assertIn("OathOperationPolicy().permitsCalculation(", calculate)
        self.assertIn("credential.period.toLong(), counterConsent", calculate)
        self.assertIn("require(", calculate)
        # The refusal happens before the session is opened, so a refused code never reaches the key.
        self.assertLess(calculate.index("permitsCalculation("), calculate.index("withSession("))
        # Consent is a required argument: a host cannot forget to state it.
        signature = calculate.split("): Account", 1)[0]
        self.assertIn("counterConsent: Boolean,", signature)
        self.assertNotIn("counterConsent: Boolean =", signature)

    def test_every_jvm_caller_states_its_consent(self):
        callers = 0
        for path in list(ROOT.glob("*/src/*/kotlin/**/*.kt")):
            text = read(path)
            for match in re.finditer(r"HardwareOathClient\.calculate\(", text):
                callers += 1
                arguments = call_arguments(text, match.end())
                # device, password, deviceId, credential, counterConsent, permitted — exactly six,
                # so a call that forgot the consent cannot pass by ending in its lambda.
                self.assertEqual(6, len(arguments), f"{path.name}: {arguments}")
                self.assertNotIn("{", arguments[4], f"{path.name}: {arguments}")
                # A named `counterConsent = …` would hide the decision inside a call; the value
                # itself may of course be an expression such as a type comparison.
                named = re.match(r"^[A-Za-z_]\w*\s*=(?!=)", arguments[4])
                self.assertIsNone(named, f"{path.name} passed a named argument: {arguments}")
        # Android and the desktop manager are both here; zero would mean the guard checks nothing.
        self.assertGreaterEqual(callers, 2)

    def test_android_passes_the_consent_its_prompt_collected(self):
        calculate = self.android.split("private fun calculate(", 1)[1].split("private fun ", 1)[0]
        self.assertIn("val hotp = account.credential.oathType == com.yubico.yubikit.oath.OathType.HOTP", calculate)
        self.assertIn("HardwareOathClient.calculate(device, pin, deviceId, account.credential, hotp, permitted)", calculate)
        # The counter prompt is the only path to a counter-based calculation on this host.
        prompt = self.android.split("private fun confirmHotp(", 1)[1].split("private fun ", 1)[0]
        self.assertIn("calculate(deviceId, account, password)", prompt)

    def test_desktop_records_the_consent_on_the_account_type(self):
        self.assertIn("account.credential.oathType == OathType.HOTP, permitted)", self.manager)
        self.assertIn("import com.yubico.yubikit.oath.OathType", self.manager)

    def test_the_apple_reader_keeps_using_the_same_leaf(self):
        reader = read(SWIFT / "HardwareOathReader.swift")
        self.assertIn("OathOperationPolicy().permitsCalculation(", reader)
        self.assertIn("oathPolicy.validTimeBasedPeriod(periodSeconds: period)", reader)
        self.assertNotIn("period <= 86400", reader)
        self.assertIn("OathOperationPolicy().uniqueMatch(", reader)
        self.assertIn("OathOperationPolicy().codeValidity(", reader)


if __name__ == "__main__":
    unittest.main()
