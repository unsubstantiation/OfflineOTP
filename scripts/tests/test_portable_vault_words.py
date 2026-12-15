"""Shared tab counts and card titles; retired tag words and state stay absent."""
import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
WORDING = ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/PortableVaultWording.kt"
STATE = ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/PortablePresentation.kt"
CONTRACT_TEST = ROOT / "ui-contract/src/commonTest/kotlin/com/fairuniversal/offlineotp/ui/portable/PortableVaultWordingTest.kt"
SCREEN = ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/PortableVaultScreen.kt"
SCREEN_STRINGS = ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/PortableVaultScreenStrings.kt"
JVM_STRINGS = ROOT / "ui-model/src/jvmHostMain/kotlin/com/fairuniversal/offlineotp/ui/vault/VaultStrings.kt"
CARD_STATE = ROOT / "ui-model/src/jvmHostMain/kotlin/com/fairuniversal/offlineotp/ui/vault/VaultCardState.kt"
SWIFT_HOST = ROOT / "ios/App/Sources/ComposeVaultHost.swift"

# Words a host must never spell again, and the member that states each one.
WORDS = {
    "Untitled entry": "UNTITLED_ENTRY",
    "Concealed": "CONCEALED",
}


def read(path: Path) -> str:
    return path.read_text(encoding="utf-8")


class PortableVaultWordingTest(unittest.TestCase):
    def test_the_wording_is_declared_once(self):
        text = read(WORDING)
        for word, member in WORDS.items():
            self.assertIn(f'const val {member}: String = "{word}"', text,
                          f"PortableVaultWording lost {member}")
    def test_the_rules_have_a_shared_test(self):
        # `:ui-contract`'s own source set: Gradle runs it for every target, including both iOS ones.
        text = read(CONTRACT_TEST)
        for expected in ('assertEquals("OTP (4)", PortableVaultWording.counted("OTP", 4))',
                         'assertEquals("OTP", PortableVaultWording.counted("OTP", 0))',
                         'assertEquals("OTP", PortableVaultWording.counted("OTP", -1))',
                         'assertEquals("Untitled entry", PortableVaultWording.cardTitle(issuer = "", label = ""))',
                         'assertEquals("Concealed", PortableVaultWording.concealedTitle(label = ""))'):
            self.assertIn(expected, text)

    def test_retired_tag_words_and_state_are_absent(self):
        for path in (WORDING, STATE, SCREEN, SCREEN_STRINGS, JVM_STRINGS, SWIFT_HOST):
            text = read(path)
            for retired in ("TAG_RULE_ANY", "TAG_RULE_ALL", "TAG_RULE_SINGLE", "UNTAGGED_KEY", "tagFunctionality", "untaggedCount"):
                self.assertNotIn(retired, text, str(path))

    def test_the_phone_and_the_desktop_read_the_same_words(self):
        text = read(JVM_STRINGS)
        self.assertIn("PortableVaultWording.counted(categoryTitle(category), count)", text)
        self.assertIn("PortableVaultWording.cardTitle(issuer, label)", read(CARD_STATE))

    def test_the_iphone_spells_none_of_them(self):
        swift = read(SWIFT_HOST)
        for word in WORDS:
            self.assertNotIn(f'"{word}"', swift, f"the iPhone host spells {word!r} again")
        self.assertIn("PortableVaultWording.shared.cardTitle(issuer: entry.issuer, label: entry.label)", swift)
        self.assertIn("PortableVaultWording.shared.concealedTitle(label: entry.label)", swift)


if __name__ == "__main__":
    unittest.main()
