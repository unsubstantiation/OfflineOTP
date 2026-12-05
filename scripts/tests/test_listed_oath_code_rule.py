"""Which OATH code a host may display for a listed hardware account.

The list command makes the key calculate every stored code in one go
(`HardwareOathClient.list` -> `OathSession.calculateCodes()`), so "the list already holds a code"
is a property of the shared client, not of a host. The two JVM hosts used to disagree about what to
do with it: the phone's page displayed every code while the key's validity window was open, while
the desktop form displayed only the single row it had recalculated last, so a live code read
"Hidden or expired" until the user paid a second PIN entry for a code the device had already
returned.

The rule now stated once — a listed code is displayable exactly while `Account.usableAt(now)` says
the key's window is open, with no per-row "was calculated here" latch in host state — is pinned
here from source, because the desktop page cannot be driven headlessly and the phone needs a device.
"""

import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
DESKTOP = ROOT / "desktop/src/main/kotlin/com/fairuniversal/offlineotp/desktop"
APP = ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp"
CORE = ROOT / "core/src/main/kotlin/com/fairuniversal/offlineotp"


def read(path: Path) -> str:
    return path.read_text()


class ListedOathCodeRuleTest(unittest.TestCase):
    def setUp(self):
        self.oath = read(DESKTOP / "control/DesktopHardwareOath.kt")
        self.page = read(APP / "Activities/HardwareKeyActivity.kt")
        self.client = read(CORE / "Utilities/HardwareOathClient.kt")

    def test_the_shared_client_is_where_a_listed_code_comes_from(self):
        # If listing ever stopped calculating codes, both hosts would be showing something else.
        self.assertIn("calculateCodes()", self.client)
        self.assertIn("fun usableAt(time: Long)", self.client)
        self.assertIn("credential.oathType == OathType.HOTP || time >= validFrom && time < validUntil",
                      self.client)

    def test_the_desktop_form_shows_every_usable_listed_code(self):
        self.assertIn("account.code.takeIf { account.usableAt(now) })", self.oath,
                      "the desktop rows must gate a listed code on the key's window alone")
        self.assertNotIn("shown", self.oath,
                         "host state must not decide which listed code is visible")

    def test_the_phone_page_applies_the_same_rule(self):
        self.assertIn("account.code?.takeIf { index !in expiredAccounts && account.usableAt(clock()) }",
                      self.page)
        # The phone's set is a repaint latch for a scheduled expiry, never a wider rule: it is only
        # ever filled when the same usableAt check fails.
        self.assertIn("if (!account.usableAt(now)) expiredAccounts.add(index)",
                      self.page)

    def test_the_apple_reader_keeps_its_documented_per_request_shape(self):
        # Swift's YubiKit calculates one credential per request, so the kit lists identities without
        # codes; that is a different command, documented in ios-hardware.md, not a third rule here.
        reader = read(ROOT / "ios/App/Sources/HardwareOathReader.swift")
        self.assertIn("listCredentials()", reader)
        self.assertIn("guard let selected = account else { return Result(accounts: accounts, code: nil",
                      reader)
        hardware_doc = read(ROOT / "docs/ios-hardware.md")
        self.assertIn("lists credentials without calculating codes", hardware_doc)

    def test_the_dialog_still_renders_a_code_cell_per_row(self):
        # The shared dialog has always had a nullable code per row; the fix is that it now receives
        # more than one live value, not a change of shape.
        dialog = read(ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/"
                           "ui/vault/HardwareOathDialog.kt")
        self.assertIn("codes: List<String?>", dialog)
        self.assertIn("Text(text = currentCode ?: strings.hiddenOrExpired)", dialog)
        self.assertIn('val hiddenOrExpired: String = "Hidden or expired"',
                      (ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault"
                       / "HardwareOathDialogStrings.kt").read_text())


if __name__ == "__main__":
    unittest.main()
