"""The iPhone's vault page must not word its own states.

Three controls on the unlocked page read differently on the iPhone because the host wrote them
itself while the page drew them from state the phone and the desktop had already worded:

* the tag-rule button: "Rule: Any tag" (`compose_tag_rule_any`) on the phone and the desktop,
  "Any tag" from a three-branch `switch` in `ComposeVaultHost.swift`;
* the chip for rows with no tags: `compose_tag_chip_untagged` on two builds, a Swift literal on the
  third — and that literal was also the thing the tap was matched on (`if tag == "Untagged"`), so
  translating the label would have silently broken the filter;
* the count beside a tab or a chip: `Name (3)` with the count hidden at zero on two builds, and
  `Name (3)`/`Name (-1)`/`Name (0)` built inline in `PortableVaultScreen.kt` for the third.

Two more were card words rather than page words, and disagreed just as visibly: an entry with no
issuer and no label read "Untitled entry" on the iPhone and drew an empty title elsewhere, and a row
whose issuer is hidden read "Concealed" there and nothing elsewhere.

`PortableVaultWording` in `:ui-contract` states all five now, `PortableVaultState` carries the stored
tag functionality and the untagged count (state, not sentences), and the page words them. This guard
fails if a host types one of the words again, if the untagged chip is matched on a word instead of
the contract's key, or if the page stops reading the shared value.
"""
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
    "Untagged": "UNTAGGED",
    "Rule: Any tag": "TAG_RULE_ANY",
    "Rule: All tags": "TAG_RULE_ALL",
    "Rule: One tag": "TAG_RULE_SINGLE",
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
        # The key a host receives for the untagged chip is not the word it draws.
        self.assertIn('const val UNTAGGED_KEY: String = ""', text)
        self.assertNotEqual(re.search(r'const val UNTAGGED: String = "(.*)"', text).group(1), "")

    def test_the_rules_have_a_shared_test(self):
        # `:ui-contract`'s own source set: Gradle runs it for every target, including both iOS ones.
        text = read(CONTRACT_TEST)
        for expected in ('assertEquals("Rule: Any tag", PortableVaultWording.tagRule("OR"))',
                         'assertEquals("Rule: All tags", PortableVaultWording.tagRule("AND"))',
                         'assertEquals("Rule: One tag", PortableVaultWording.tagRule("SINGLE"))',
                         'assertEquals("work (4)", PortableVaultWording.counted("work", 4))',
                         'assertEquals("work", PortableVaultWording.counted("work", 0))',
                         'assertEquals("Untitled entry", PortableVaultWording.cardTitle(issuer = "", label = ""))',
                         'assertEquals("Concealed", PortableVaultWording.concealedTitle(label = ""))'):
            self.assertIn(expected, text)

    def test_the_state_carries_state_not_a_sentence(self):
        text = read(STATE)
        self.assertIn('val tagFunctionality: String = "OR",', text)
        self.assertIn("val untaggedCount: Int = 0", text)
        self.assertNotIn("val tagRule: String", text)

    def test_the_page_words_the_controls(self):
        screen = read(SCREEN)
        self.assertIn("strings.tagRuleTitle(state.tagFunctionality)", screen)
        self.assertIn("strings.countText(tag.label, tag.count)", screen)
        self.assertIn("strings.countText(strings.untagged, state.untaggedCount)", screen)
        # The untagged chip answers with the key, never with the label it draws.
        self.assertIn("onTag(state.tags.getOrNull(index)?.label ?: PortableVaultWording.UNTAGGED_KEY)", screen)
        self.assertNotIn('"${tab.label} (${tab.count})"', screen)
        self.assertNotIn('"${tag.label} (${tag.count})"', screen)

    def test_the_page_strings_default_to_the_shared_words(self):
        text = read(SCREEN_STRINGS)
        for member in ("TAG_RULE_ANY", "TAG_RULE_ALL", "TAG_RULE_SINGLE", "UNTAGGED"):
            self.assertIn(f"PortableVaultWording.{member}", text)
        self.assertIn("PortableVaultWording.counted(name, count)", text)

    def test_the_phone_and_the_desktop_read_the_same_words(self):
        text = read(JVM_STRINGS)
        for member in ("TAG_RULE_ANY", "TAG_RULE_ALL", "TAG_RULE_SINGLE"):
            self.assertIn(f"PortableVaultWording.{member}", text)
        self.assertIn("val tagChipUntagged: String = PortableVaultWording.UNTAGGED", text)
        self.assertIn("fun tagCount(name: String, count: Int): String = PortableVaultWording.counted(name, count)", text)
        self.assertIn("PortableVaultWording.counted(categoryTitle(category), count)", text)
        self.assertIn("PortableVaultWording.cardTitle(issuer, label)", read(CARD_STATE))

    def test_the_iphone_spells_none_of_them(self):
        swift = read(SWIFT_HOST)
        for word in WORDS:
            self.assertNotIn(f'"{word}"', swift, f"the iPhone host spells {word!r} again")
        self.assertIn("PortableVaultWording.shared.cardTitle(issuer: entry.issuer, label: entry.label)", swift)
        self.assertIn("PortableVaultWording.shared.concealedTitle(label: entry.label)", swift)
        self.assertIn("tagFunctionality: store.tagFunctionality.rawValue", swift)
        self.assertIn("untaggedCount: Int32(untaggedCount)", swift)
        # The untagged tap is matched on the key, not on the label the page drew.
        self.assertIn("if tag == PortableVaultWording.shared.UNTAGGED_KEY { store.toggleUntagged() }", swift)
        self.assertNotIn("tagRule:", swift)


if __name__ == "__main__":
    unittest.main()
