"""The vault's count label is one sentence, and the Swift copy has to agree with it.

F8 left two rules: `VaultScreen` built `12 entries` / `3 of 12` from `VaultStrings.entriesSuffix`, and
`ComposeVaultHost.swift` built the same sentence in Swift with the noun hardcoded. The Kotlin rule is
now `VaultStrings.countLabel`; iOS cannot call it (the module is not in the framework yet), so this pins
the Swift copy to the same three branches. A guard rather than a comment because the drift was silent:
both builds looked right on their own.
"""

import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
STRINGS = ROOT / "ui-model/src/jvmHostMain/kotlin/com/fairuniversal/offlineotp/ui/vault/VaultStrings.kt"
SCREEN = ROOT / "ui/src/jvmHostMain/kotlin/com/fairuniversal/offlineotp/ui/vault/VaultScreen.kt"
SWIFT = ROOT / "ios/App/Sources/ComposeVaultHost.swift"


class VaultCountLabelTest(unittest.TestCase):
    def test_the_rule_is_written_once_for_the_shared_page(self):
        screen = SCREEN.read_text(encoding="utf-8")
        self.assertIn("strings.countLabel(state.cards.size, state.totalEntries)", screen)
        # No second copy in the screen: the branches live in `VaultStrings.countLabel` alone.
        self.assertNotIn('" / "', screen)
        self.assertNotIn("entriesSuffix", screen)

    def test_the_rule_has_the_three_branches(self):
        rule = STRINGS.read_text(encoding="utf-8").split("fun VaultStrings.countLabel(", 1)[1]
        self.assertIn("total <= 0 -> \"\"", rule)
        self.assertIn('"$shown $entriesSuffix"', rule)
        self.assertIn('"$shown / $total $entriesSuffix"', rule)

    def test_the_swift_copy_agrees_with_the_kotlin_rule(self):
        swift = SWIFT.read_text(encoding="utf-8")
        block = swift.split("let countLabel: String = {", 1)[1].split("}()", 1)[0]
        self.assertIn('if totalEntries == 0 { return "" }', block, "the empty vault must show no count")
        self.assertIn('if cards.count == totalEntries { return "\\(cards.count) entries" }', block,
                      "the unfiltered vault must show one number")
        self.assertIn('return "\\(cards.count) / \\(totalEntries) entries"', block,
                      "a filtered vault must show both numbers")

    def test_the_page_shows_no_count_for_an_empty_vault(self):
        rule = STRINGS.read_text(encoding="utf-8").split("fun VaultStrings.countLabel(", 1)[1]
        self.assertLess(rule.index("total <= 0"), rule.index("shown == total"),
                        "an empty vault must be decided before the equal-count case")


if __name__ == "__main__":
    unittest.main()
