"""Guards for the two lines a revealed card adds beside its title.

A revealed row prints an auxiliary line under its name (the entry's hidden label, or an SSH key's
connection) and a second line for what the entry is: a note body, a mail address, the public half of a
key, a password entry's site, an archive's size. The phone and the desktop shared that rule; the Apple
host wrote it again in Swift, and four answers came out differently — the iPhone dropped the hidden
label entirely, printed a whole public key where the others print its first line, showed nothing for a
password entry whose site lives in a `host` or `site` column, and showed nothing for a mail account
whose address is blank where the others fall back to the account name.

`PortableCardDetail` (common code, plain-string arguments) owns the rule now. A host extracts the
values from its own entry type; the rule decides what the line says. A guard failure means a host
started deciding one of these again, or the rule grew an argument that only one host can supply.
"""

import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
RULE = ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/PortableCardDetail.kt"
JVM_CARDS = ROOT / "ui-model/src/jvmHostMain/kotlin/com/fairuniversal/offlineotp/ui/vault/VaultCards.kt"
APPLE_HOST = ROOT / "ios/App/Sources/ComposeVaultHost.swift"
RULE_TEST = ROOT / "ui-model/src/desktopTest/kotlin/com/fairuniversal/offlineotp/ui/vault/PortableCardDetailTest.kt"


class CardDetailLineGuardTest(unittest.TestCase):
    def test_the_rule_lives_in_common_code_with_plain_arguments(self):
        text = RULE.read_text(encoding="utf-8")
        for signature in (
            "fun detailLabel(hiddenLabel: String, sshSummary: String): String = hiddenLabel.ifEmpty { sshSummary }",
            "fun sshContent(publicKey: String): String = publicKey.lineSequence().firstOrNull().orEmpty()",
            "fun emailContent(address: String, name: String): String = address.ifBlank { name }",
            "fun passwordContent(url: String, host: String, site: String, columns: String): String",
            "fun archiveContentWithStrings(bytes: Int, strings: PortableCardStrings): String = strings.archive(bytes)",
        ):
            self.assertIn(signature, text)
        # Every argument is a string or a count: no entry type, list or map reaches the shared rule.
        self.assertNotIn("Entry", text)
        self.assertNotIn("List<", text)

    def test_the_jvm_cards_delegate(self):
        text = JVM_CARDS.read_text(encoding="utf-8")
        self.assertIn("import com.fairuniversal.offlineotp.ui.portable.PortableCardDetail", text)
        for call in ("PortableCardDetail.detailLabel(", "PortableCardDetail.emailContent(",
                     "PortableCardDetail.sshContent(", "PortableCardDetail.archiveContent(",
                     "PortableCardDetail.passwordContent("):
            self.assertIn(call, text)
        self.assertNotIn('"Password archive (${entry.getSecretSize()} bytes)"', text)
        self.assertNotIn('.publicKey.lineSequence().firstOrNull().orEmpty()', text)
        self.assertNotIn('listOf("url", "host", "site").firstNotNullOfOrNull', text)

    def test_the_apple_host_delegates_and_no_longer_decides_itself(self):
        text = APPLE_HOST.read_text(encoding="utf-8")
        self.assertIn("PortableCardDetail.shared.detailLabel(", text)
        self.assertIn("hiddenLabel: entry.hiddenLabel,", text)
        self.assertIn("PortableCardDetail.shared.sshContent(", text)
        self.assertIn("PortableCardDetail.shared.passwordContent(", text)
        self.assertIn("PortableCardDetail.shared.emailContent(", text)
        self.assertIn("PortableCardDetail.shared.archiveContentWithStrings(", text)
        # The four answers that differed: no whole-key return, no URL-only site, no address-only mail,
        # no "revealed SSH key" gate that drops the hidden label.
        self.assertNotIn('case .sshKey: return (try? entry.sshKeys().publicKey) ?? ""', text)
        self.assertNotIn('case .password: return (try? entry.passwordFields().value(PasswordCsvExport.fieldURL)) ?? ""',
                         text)
        self.assertNotIn('case .email: return (try? entry.emailAccount().address) ?? ""', text)
        self.assertNotIn('"Password archive (\\(entry.passwordArchiveBytes?.count ?? 0) bytes)"', text)

    def test_the_rule_is_pinned_by_a_running_test(self):
        pinned = RULE_TEST.read_text(encoding="utf-8")
        for case in ("theHiddenLabelWinsAndAnSshKeyFallsBackToItsConnection",
                     "aPublicKeyIsPrintedAsItsFirstLine", "aMailAddressFallsBackToTheAccountName",
                     "aPasswordEntryShowsItsSiteAndOnlyNamesItsColumnsOtherwise",
                     "anArchiveSaysWhatItIsAndHowLarge"):
            self.assertIn(case, pinned)
        names = (ROOT / "scripts/tests/test_compose_ui_module.py").read_text(encoding="utf-8")
        self.assertIn('"PortableCardDetailTest.kt"', names)


if __name__ == "__main__":
    unittest.main()
