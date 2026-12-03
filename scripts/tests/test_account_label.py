"""Guards for the one account-name display rule.

A name that came from outside the vault — from a security key, a QR, or an imported CSV — is
attacker-controlled: a bidi override or a line separator can reorder the row a destructive
confirmation names, or forge an extra line in a list of imported accounts. Five copies of the rule had
drifted (phone hardware page, desktop OATH form, phone import preview, desktop email export picker,
desktop Thunderbird export picker) and the Swift hosts still carry inline ones.

`ui-model` `AccountLabel` owns the join, the duplicate dropping, the character set, the bound and the
empty case; the host still owns the copy shown when nothing printable survives.

A guard failure means a host started spelling the rule again, the shared bound or character set changed
without the tests, or the Apple mirror stopped being recorded.
"""

import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
MODEL = ROOT / "ui-model/src/jvmHostMain/kotlin/com/fairuniversal/offlineotp/ui/vault/AccountLabel.kt"
MODEL_TEST = ROOT / "ui-model/src/desktopTest/kotlin/com/fairuniversal/offlineotp/ui/vault/AccountLabelTest.kt"
ANDROID_PAGE = ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/HardwareKeyActivity.kt"
ANDROID_MAIN = ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/MainActivity.kt"
DESKTOP_CONTROL = ROOT / "desktop/src/main/kotlin/com/fairuniversal/offlineotp/desktop/control"
DESKTOP_OATH = DESKTOP_CONTROL / "DesktopHardwareOath.kt"
DESKTOP_COPY = DESKTOP_CONTROL / "DesktopHardwareCopy.kt"
DESKTOP_EMAIL = DESKTOP_CONTROL / "DesktopEmailExport.kt"
DESKTOP_THUNDERBIRD = DESKTOP_CONTROL / "DesktopThunderbirdExport.kt"
INVENTORY = ROOT / "docs/ios-swift-kit-inventory.md"
PINNED = ROOT / "scripts/tests/test_compose_ui_module.py"


class AccountLabelGuardTest(unittest.TestCase):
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
        # Blanks are dropped, an exact repeat is shown once, the cut cannot leave a trailing space, and
        # the empty case is host copy.
        self.assertIn(".mapNotNull { it?.trim() }", self.rule)
        self.assertIn(".filter { it.isNotEmpty() }", self.rule)
        self.assertIn(".distinct()", self.rule)
        self.assertIn(".take(maxChars.coerceAtLeast(1)).trimEnd()", self.rule)
        self.assertIn("return plain.ifEmpty { unnamed }", self.rule)
        self.assertIn("fun of(issuer: String?, account: String?, unnamed: String, maxChars: Int = MAX_CHARS)",
                      self.rule)

    def test_the_android_page_delegates_and_no_longer_spells_it(self):
        self.assertIn("import com.fairuniversal.offlineotp.ui.vault.AccountLabel", self.android)
        self.assertIn('AccountLabel.of(issuer, account, getString(R.string.hardware_unnamed))', self.android)
        self.assertNotIn('joinToString(" / ")', self.android)
        self.assertNotIn(".take(256)", self.android)

    def test_the_android_import_preview_delegates_with_its_own_bound(self):
        preview = ANDROID_MAIN.read_text()
        self.assertIn("import com.fairuniversal.offlineotp.ui.vault.AccountLabel", preview)
        self.assertIn("AccountLabel.of(entry.getIssuer(), entry.getLabel(),", preview)
        self.assertIn('getString(R.string.google_import_unnamed), maxChars = 100)', preview)
        # The preview used to filter the characters out (joining words) and ignore the line separators.
        self.assertNotIn("fun safeText(", preview)
        self.assertNotIn('joinToString(" — ")', preview)

    def test_the_desktop_forms_delegate_and_keep_their_own_copy(self):
        self.assertIn("import com.fairuniversal.offlineotp.ui.vault.AccountLabel", self.desktop)
        self.assertIn("AccountLabel.of(account.credential.issuer, account.credential.accountName, UNNAMED)",
                      self.desktop)
        self.assertIn('const val UNNAMED = "Unnamed account"', self.desktop)
        self.assertNotIn('joinToString(" — ")', self.desktop)
        self.assertNotIn(".take(512)", self.desktop)

    def test_copy_candidates_use_the_same_rule_plus_the_type(self):
        self.assertIn("fun forCopy(issuer: String?, account: String?, type: String, unnamed: String): String",
                      self.rule)
        self.assertIn('return if (token.isEmpty()) base else "$base ($token)"', self.rule)
        self.assertIn("AccountLabel.forCopy(it.getIssuer(), it.getLabel(), it.getType().toString(),",
                      self.android)
        copy = DESKTOP_COPY.read_text()
        self.assertIn("AccountLabel.forCopy(it.getIssuer(), it.getLabel(), it.getType().toString(), UNNAMED)", copy)
        self.assertIn('const val UNNAMED = "Unnamed account"', copy)
        self.assertNotIn('${it.getLabel()} (${it.getType()})', copy)

    def test_the_desktop_export_pickers_no_longer_join_labels_themselves(self):
        email = DESKTOP_EMAIL.read_text()
        thunderbird = DESKTOP_THUNDERBIRD.read_text()
        self.assertIn('AccountLabel.of(entry.getIssuer(), entry.getLabel(), "Email account")', email)
        self.assertIn('AccountLabel.of(entry.getIssuer(), entry.getLabel(), kindTag)', thunderbird)
        for name, text in (("email", email), ("thunderbird", thunderbird)):
            self.assertNotIn('joinToString(" — ")', text, name)
            # An export picker that lists an unsanitised, attacker-controlled name is the bug this pins.
            self.assertNotIn("entry.getIssuer().trim(), entry.getLabel().trim()", text, name)

    def test_the_rule_is_pinned_off_device(self):
        self.assertTrue(MODEL_TEST.is_file(), "the label test must exist in the frame layer")
        pinned = PINNED.read_text()
        self.assertIn('"AccountLabelTest.kt"', pinned)
        self.assertIn('"vault/AccountLabel.kt"', pinned)

    def test_the_apple_copies_are_recorded_as_known_mirrors(self):
        inventory = INVENTORY.read_text()
        self.assertIn("AccountLabel", inventory)
        self.assertIn("ComposeVaultHost.swift", inventory)
        # The record must stay true: the Swift hardware picker still joins inline.
        swift = (ROOT / "ios/App/Sources/ComposeVaultHost.swift").read_text()
        self.assertIn('entry.issuer + " — " + entry.label', swift)


if __name__ == "__main__":
    unittest.main()
