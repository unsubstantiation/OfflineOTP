"""Guards for the one account-name display rule.

A name that came from outside the vault — from a security key, a QR, or an imported CSV — is
attacker-controlled: a bidi override or a line separator can reorder the row a destructive
confirmation names, or forge an extra line in a list of accounts about to be imported. The rule had
been written six times with five answers (phone hardware page, desktop OATH form, the two import
previews, the desktop email and Thunderbird export pickers), and the copies disagreed about the
separator, about deleting versus replacing characters, and about the bound.

`shared-domain` `AccountName` owns it now, in common code, because the JVM frame layer and the Apple
app both need it — the Apple host reaches it from the migration preview, the seed picker, the
key-side rows and the archive-export picker. It walks code points, so the supplementary-plane format characters that a
per-Char category reads as surrogates are caught too. The host still owns the copy shown when nothing
printable survives.

A guard failure means a host started spelling the rule again, the character policy or the bound
changed without the tests, or the Apple mirror stopped being recorded.
"""

import unittest
from pathlib import Path
from host_sources import read_main_activity

ROOT = Path(__file__).resolve().parents[2]
RULE = ROOT / "shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/AccountName.kt"
MIGRATION = ROOT / "shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/MigrationPresentation.kt"
RULE_TEST = ROOT / "ui-model/src/desktopTest/kotlin/com/fairuniversal/offlineotp/ui/vault/AccountNameTest.kt"
ANDROID_PAGE = ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/HardwareKeyActivity.kt"
ANDROID_MAIN = read_main_activity()
DESKTOP_CONTROL = ROOT / "desktop/src/main/kotlin/com/fairuniversal/offlineotp/desktop/control"
DESKTOP_OATH = DESKTOP_CONTROL / "DesktopHardwareOath.kt"
DESKTOP_COPY = DESKTOP_CONTROL / "DesktopHardwareCopy.kt"
DESKTOP_EMAIL = DESKTOP_CONTROL / "DesktopEmailExport.kt"
DESKTOP_THUNDERBIRD = DESKTOP_CONTROL / "DesktopThunderbirdExport.kt"
INVENTORY = ROOT / "docs/ios-swift-kit-inventory.md"
PINNED = ROOT / "scripts/tests/test_compose_ui_module.py"


class AccountNameGuardTest(unittest.TestCase):
    def setUp(self):
        self.rule = RULE.read_text()
        self.android = ANDROID_PAGE.read_text()
        self.desktop = DESKTOP_OATH.read_text()

    def test_the_rule_lives_in_common_code_and_owns_the_policy(self):
        self.assertIn('const val SEPARATOR = " — "', self.rule)
        self.assertIn("const val MAX_CHARS = 256", self.rule)
        self.assertIn("fun of(issuer: String?, account: String?, unnamed: String, maxChars: Int = MAX_CHARS)",
                      self.rule)
        # Blanks dropped, an exact repeat shown once, the empty case is host copy.
        self.assertIn(".mapNotNull { it?.trim() }", self.rule)
        self.assertIn(".filter { it.isNotEmpty() }", self.rule)
        self.assertIn(".distinct()", self.rule)
        self.assertIn("return plain.ifEmpty { unnamed }", self.rule)

    def test_the_character_policy_is_per_code_point(self):
        # Formats and non-whitespace controls are removed; word breaks become a space.
        self.assertIn("char.isHighSurrogate()", self.rule)
        self.assertIn("CharCategory.FORMAT -> Unit", self.rule)
        self.assertIn("CharCategory.CONTROL -> if (char.isWhitespace()) out.append(' ')", self.rule)
        self.assertIn("CharCategory.LINE_SEPARATOR, CharCategory.PARAGRAPH_SEPARATOR -> out.append(' ')",
                      self.rule)
        # The supplementary-plane ranges a per-Char category cannot see.
        for code_point in ("0x13430..0x1343f", "0x1bca0..0x1bca3", "0x1d173..0x1d17a",
                           "codePoint == 0xe0001", "0xe0020..0xe007f", "0x110bd", "0x110cd"):
            self.assertIn(code_point, self.rule)
        # The cut never leaves half a surrogate pair.
        self.assertIn("if (end > 0 && text[end - 1].isHighSurrogate()) end--", self.rule)

    def test_the_android_page_delegates_and_no_longer_spells_it(self):
        self.assertIn("import com.fairuniversal.offlineotp.domain.AccountName", self.android)
        self.assertIn("AccountName.of(issuer, account, activity.getString(R.string.hardware_unnamed))", self.android)
        self.assertNotIn('joinToString(" / ")', self.android)
        self.assertNotIn(".take(256)", self.android)

    def test_both_import_previews_use_the_same_rule(self):
        preview = ANDROID_MAIN
        self.assertIn("AccountName.of(entry.getIssuer(), entry.getLabel(),", preview)
        self.assertIn("getString(R.string.google_import_unnamed), maxChars = 100)", preview)
        self.assertNotIn("fun safeText(", preview)
        self.assertNotIn('joinToString(" — ")', preview)
        migration = MIGRATION.read_text()
        self.assertIn("AccountName.of(issuers[index], labels[index], unnamed, maxChars = PREVIEW_CHARS)",
                      migration)
        self.assertNotIn("private fun clean(text: String)", migration)

    def test_the_desktop_forms_delegate_and_keep_their_own_copy(self):
        self.assertIn("import com.fairuniversal.offlineotp.domain.AccountName", self.desktop)
        self.assertIn("AccountName.of(account.credential.issuer, account.credential.accountName, UNNAMED)",
                      self.desktop)
        self.assertIn('const val UNNAMED = "Unnamed account"', self.desktop)
        self.assertNotIn('joinToString(" — ")', self.desktop)
        self.assertNotIn(".take(512)", self.desktop)

    def test_copy_candidates_use_the_same_rule_plus_the_type(self):
        self.assertIn("fun forCopy(issuer: String?, account: String?, type: String, unnamed: String): String",
                      self.rule)
        self.assertIn('return if (token.isEmpty()) base else "$base ($token)"', self.rule)
        self.assertIn("AccountName.forCopy(it.getIssuer(), it.getLabel(), it.getType().toString(),",
                      self.android)
        copy = DESKTOP_COPY.read_text()
        self.assertIn("AccountName.forCopy(it.getIssuer(), it.getLabel(), it.getType().toString(), UNNAMED)", copy)
        self.assertIn('const val UNNAMED = "Unnamed account"', copy)
        self.assertNotIn('${it.getLabel()} (${it.getType()})', copy)

    def test_the_desktop_export_pickers_no_longer_join_labels_themselves(self):
        email = DESKTOP_EMAIL.read_text()
        thunderbird = DESKTOP_THUNDERBIRD.read_text()
        self.assertIn('CredentialExportChecklist.label(', email)
        self.assertIn('CredentialExportChecklist.label(', thunderbird)
        common = (ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/CredentialExportChecklist.kt").read_text()
        self.assertIn('AccountName.of(null, words.choiceLabel(issuer, account), fallback)', common)
        for name, text in (("email", email), ("thunderbird", thunderbird)):
            self.assertNotIn('joinToString(" — ")', text, name)
            self.assertNotIn("entry.getIssuer().trim(), entry.getLabel().trim()", text, name)

    def test_the_rule_is_pinned_off_device(self):
        self.assertTrue(RULE_TEST.is_file(), "the name rule must be exercised by a running test set")
        pinned = PINNED.read_text()
        self.assertIn('"AccountNameTest.kt"', pinned)

    def test_the_apple_seed_picker_offers_the_same_name_as_the_other_hosts(self):
        swift = (ROOT / "ios/App/Sources/ComposeVaultHost.swift").read_text()
        self.assertIn("AccountName.shared.forCopy(issuer: entry.issuer, account: entry.label,", swift)
        self.assertIn('type: entry.kind?.rawValue ?? "",', swift,
                      "the Apple picker stopped naming the type the key will hold")
        self.assertIn('unnamed: wording.surface.hardware.unnamedAccount)', swift)
        shared_words = (ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/VaultHardwareStrings.kt").read_text()
        self.assertIn('val unnamedAccount: String = "Unnamed account"', shared_words)
        self.assertNotIn('private static let hardwareUnnamedAccount', swift)
        # One picker row and one selected-account line, both through the shared naming helper.
        self.assertEqual(2, swift.count("hardwareCopyName(entry)") + swift.count("hardwareCopyName($0)"),
                         "a seed-export row joins the name itself again")
        self.assertNotIn('entry.issuer + " — " + entry.label', swift)
        # The Apple host's copy for a nameless entry is the phone's `hardware_unnamed` resource.
        android_copy = (ROOT / "app/src/main/res/values/strings_hardware.xml").read_text()
        self.assertIn('<string name="hardware_unnamed">Unnamed account</string>', android_copy)

    def test_the_key_side_rows_use_the_shared_rule(self):
        reader = (ROOT / "ios/App/Sources/HardwareOathReader.swift").read_text(encoding="utf-8")
        self.assertIn("AccountName.shared.named(issuer: credential.issuer, account: credential.name,", reader)
        self.assertNotIn('joined(separator: " — ")', reader)
        self.assertNotIn("isUnsafeHardwareLabelCharacter", reader)
        self.assertNotIn("prefix(512)", reader)

    def test_the_archive_picker_uses_the_shared_rule(self):
        swift = (ROOT / "ios/App/Sources/ComposeVaultHost.swift").read_text(encoding="utf-8")
        self.assertIn("AccountName.shared.named(issuer: entry.issuer, account: entry.label,", swift)
        self.assertIn("unnamed: wording.surface.operations.passwordArchiveLabel)", swift)
        self.assertNotIn('label.isEmpty ? "Password archive" : label', swift)

    def test_the_no_default_entry_point_is_the_same_rule(self):
        # `named` exists because the Apple app cannot pass a Kotlin default argument; it delegates.
        self.assertIn("fun named(issuer: String?, account: String?, unnamed: String): String = of(issuer, account, unnamed)",
                      self.rule)
        pinned = (ROOT / "ui-model/src/desktopTest/kotlin/com/fairuniversal/offlineotp/ui/vault/AccountNameTest.kt").read_text(encoding="utf-8")
        self.assertIn("fun aHostThatCannotPassTheDefaultBoundGetsTheSameRule()", pinned)

    def test_the_inventory_records_no_host_side_copy(self):
        inventory = INVENTORY.read_text()
        self.assertIn("AccountName", inventory)
        self.assertIn("ComposeVaultHost.swift", inventory)
        self.assertIn("hardwareCopyName", inventory)
        self.assertIn("None remain", inventory)
        self.assertNotIn("`ComposeVaultHost.swift` does **not**", inventory)


if __name__ == "__main__":
    unittest.main()
