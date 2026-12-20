"""The vault's count label is one sentence, and both builds ask the contract for it.

F8 left two rules: `VaultScreen` built `12 entries` / `3 of 12` from `VaultStrings.entriesSuffix`, and
`ComposeVaultHost.swift` built the same sentence in Swift with the noun hardcoded — so a translated
Android and a translated iPhone read differently in the one label above the cards, and neither build
looked wrong on its own.

The rule is `VaultCountLabel.of` in `ui-contract` now, which is the only module the iPhone's framework
exports. The Kotlin side hands it `entriesSuffix`; the Swift host hands it its own noun; neither keeps
a copy of the three branches. This guard holds all four of those facts.
"""

import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
CONTRACT = ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/VaultCountLabel.kt"
STRINGS = ROOT / "jvm-adapters/src/main/kotlin/com/fairuniversal/offlineotp/ui/vault/VaultStrings.kt"
SCREEN = ROOT / "ui-foundation/src/jvmHostMain/kotlin/com/fairuniversal/offlineotp/ui/vault/VaultView.kt"
SWIFT = ROOT / "ios/App/Sources/ComposeVaultHost.swift"
RUN_SH = ROOT / "scripts/kotlin-sandbox/run.sh"


class VaultCountLabelTest(unittest.TestCase):
    def test_the_rule_is_the_contracts(self):
        rule = CONTRACT.read_text(encoding="utf-8").split("fun of(shown: Int, total: Int, entries: String)", 1)[1]
        self.assertIn("total <= 0 -> \"\"", rule)
        self.assertIn("\"$shown $entries\"", rule)
        self.assertIn("\"$shown / $total $entries\"", rule)
        # An empty vault is decided before the equal-count case, or `0 / 0` would win.
        self.assertLess(rule.index("total <= 0"), rule.index("shown == total"))

    def test_the_kotlin_side_hands_the_rule_its_own_noun_and_no_branches(self):
        strings = STRINGS.read_text(encoding="utf-8")
        call = strings.split("fun VaultStrings.countLabel(", 1)[1].split("\n}", 1)[0]
        self.assertIn("VaultCountLabel.of(shown, total, entriesSuffix)", call)
        self.assertNotIn("->", call, "the Kotlin side kept a second copy of the branches")

    def test_the_screen_calls_the_rule(self):
        screen = SCREEN.read_text(encoding="utf-8")
        self.assertIn("strings.countLabel(state.cards.size, state.totalEntries)", screen)
        self.assertNotIn('" / "', screen)
        self.assertNotIn("entriesSuffix", screen)

    def test_the_swift_host_asks_the_contract_instead_of_building_the_sentence(self):
        swift = SWIFT.read_text(encoding="utf-8")
        self.assertIn("VaultCountLabel.shared.of(", swift,
                      "the iPhone builds the count sentence itself again")
        call = swift.split("VaultCountLabel.shared.of(", 1)[1][:200]
        self.assertIn("shown:", call)
        self.assertIn("total:", call)
        self.assertIn("entries:", call, "the noun is not passed; it would default to nothing")
        # The three branches moved out of Swift with the rule.
        self.assertNotIn('return "\\(cards.count) entries"', swift)
        self.assertNotIn('return "\\(cards.count) / \\(totalEntries) entries"', swift)

    def test_the_contract_file_is_compiled(self):
        # The contract half of the sandbox compiles a directory, so the file is covered by that
        # pattern; this fails only if that assertion ever changes to a hand-kept list.
        self.assertIn('"$ROOT"/ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/*/*.kt',
                      RUN_SH.read_text(encoding="utf-8"))


if __name__ == "__main__":
    unittest.main()
