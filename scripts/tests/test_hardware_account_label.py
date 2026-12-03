"""Guards for the one hardware account label rule.

A key (or a QR an entry came from) supplies the issuer and the account name, so the label is
attacker-controlled: a bidi override could reorder the row a destructive confirmation names. Three
hosts spelled the rule themselves and had drifted — the phone joined `" / "` and truncated at 256 with
a resource fallback, the desktop joined `" — "` and truncated at 512 with no fallback, and the Swift
hosts join `" — "` inline twice without dropping a blank part.

`ui-model` `HardwareAccountLabel` now owns the join, the character set, the bound and the empty case;
the host still owns the copy shown when nothing printable survives.

A guard failure means one of the JVM hosts started spelling the label again, the shared bound or
character set changed without the tests, or the Apple mirror stopped being recorded.
"""

import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
MODEL = ROOT / "ui-model/src/jvmHostMain/kotlin/com/fairuniversal/offlineotp/ui/vault/HardwareAccountLabel.kt"
MODEL_TEST = ROOT / "ui-model/src/desktopTest/kotlin/com/fairuniversal/offlineotp/ui/vault/HardwareAccountLabelTest.kt"
ANDROID_PAGE = ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/HardwareKeyActivity.kt"
DESKTOP_OATH = ROOT / "desktop/src/main/kotlin/com/fairuniversal/offlineotp/desktop/control/DesktopHardwareOath.kt"
INVENTORY = ROOT / "docs/ios-swift-kit-inventory.md"
PINNED = ROOT / "scripts/tests/test_compose_ui_module.py"


class HardwareAccountLabelGuardTest(unittest.TestCase):
    def setUp(self):
        self.rule = MODEL.read_text()
        self.android = ANDROID_PAGE.read_text()
        self.desktop = DESKTOP_OATH.read_text()

    def test_the_rule_owns_the_join_the_character_set_and_the_bound(self):
        self.assertIn('const val SEPARATOR = " — "', self.rule)
        self.assertIn("const val MAX_CHARS = 256", self.rule)
        for guard in ("character.isISOControl()", "character == '\\u2028'", "character == '\\u2029'",
                      "Character.getType(character) == Character.FORMAT.toInt()"):
            self.assertIn(guard, self.rule)
        # Blanks are dropped, the cut cannot leave a trailing space, and the empty case is host copy.
        self.assertIn(".mapNotNull { it?.trim() }", self.rule)
        self.assertIn(".filter { it.isNotEmpty() }", self.rule)
        self.assertIn(".take(MAX_CHARS).trimEnd()", self.rule)
        self.assertIn("return plain.ifEmpty { unnamed }", self.rule)

    def test_the_android_page_delegates_and_no_longer_spells_it(self):
        self.assertIn("import com.fairuniversal.offlineotp.ui.vault.HardwareAccountLabel", self.android)
        self.assertIn('HardwareAccountLabel.of(issuer, account, getString(R.string.hardware_unnamed))',
                      self.android)
        self.assertNotIn('joinToString(" / ")', self.android)
        self.assertNotIn(".take(256)", self.android)

    def test_the_desktop_form_delegates_and_keeps_its_own_copy(self):
        self.assertIn("import com.fairuniversal.offlineotp.ui.vault.HardwareAccountLabel", self.desktop)
        self.assertIn("HardwareAccountLabel.of(account.credential.issuer, account.credential.accountName, UNNAMED)",
                      self.desktop)
        self.assertIn('const val UNNAMED = "Unnamed account"', self.desktop)
        self.assertNotIn('joinToString(" — ")', self.desktop)
        self.assertNotIn(".take(512)", self.desktop)

    def test_copy_candidates_use_the_same_rule_plus_the_type(self):
        self.assertIn("fun forCopy(issuer: String?, account: String?, type: String, unnamed: String): String",
                      self.rule)
        self.assertIn('return if (token.isEmpty()) base else "$base ($token)"', self.rule)
        self.assertIn("HardwareAccountLabel.forCopy(it.getIssuer(), it.getLabel(), it.getType().toString(),",
                      self.android)
        copy = (ROOT / "desktop/src/main/kotlin/com/fairuniversal/offlineotp/desktop/control/DesktopHardwareCopy.kt").read_text()
        self.assertIn("HardwareAccountLabel.forCopy(it.getIssuer(), it.getLabel(), it.getType().toString(), UNNAMED)",
                      copy)
        self.assertIn('const val UNNAMED = "Unnamed account"', copy)
        # The desktop used to spell the label inline, unsanitised and without dropping a blank part.
        self.assertNotIn('${it.getLabel()} (${it.getType()})', copy)

    def test_the_round_trip_is_pinned_off_device(self):
        self.assertTrue(MODEL_TEST.is_file(), "the label test must exist in the frame layer")
        self.assertIn('"HardwareAccountLabelTest.kt"', PINNED.read_text())
        self.assertIn('"vault/HardwareAccountLabel.kt"', PINNED.read_text())

    def test_the_apple_copies_are_recorded_as_known_mirrors(self):
        inventory = INVENTORY.read_text()
        self.assertIn("HardwareAccountLabel", inventory)
        self.assertIn("ComposeVaultHost.swift", inventory)
        # The record must stay true: the Swift hardware picker still joins inline.
        swift = (ROOT / "ios/App/Sources/ComposeVaultHost.swift").read_text()
        self.assertIn('entry.issuer + " — " + entry.label', swift)


if __name__ == "__main__":
    unittest.main()
