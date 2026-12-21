"""The count line under the vault name is gone, on every host at once.

The app bar used to draw a second line below the name — `12 entries` when a filter hid nothing,
`3 of 12` when it did — built by `VaultCountLabel.of` in `ui-contract`, handed its noun from
`VaultStrings.entriesSuffix` on the Kotlin hosts and from a hardcoded word in
`ComposeVaultHost.swift`. It was unnecessary, so it was removed with the whole rule rather than
left computed and undrawn: the contract type, the noun, the resource and each host's plumbing
went with it.

This guard holds the removal the way the old label's guard held the feature. The failure that
guard existed for was one host drifting from another — a translated phone and an iPhone reading
the same screen differently — so the mirror image fails here too: any host building, carrying or
drawing the count sentence again, while the others do not, fails this file.
"""

import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
CONTRACT = ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable"
CONTRACT_TEST = ROOT / "ui-contract/src/commonTest/kotlin/com/fairuniversal/offlineotp/ui/portable"
TOP_BAR = ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/SharedVaultComponents.kt"
SCREEN = ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/SharedVaultScreenContent.kt"
JVM_SCREEN = ROOT / "ui-foundation/src/jvmHostMain/kotlin/com/fairuniversal/offlineotp/ui/vault/VaultView.kt"
PORTABLE_SCREEN = ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/PortableVaultScreen.kt"
STRINGS = ROOT / "jvm-adapters/src/main/kotlin/com/fairuniversal/offlineotp/ui/vault/VaultStrings.kt"
SHARED_STRINGS = ROOT / "jvm-adapters/src/main/kotlin/com/fairuniversal/offlineotp/ui/vault/SharedVaultStrings.kt"
SWIFT = ROOT / "ios/App/Sources/ComposeVaultHost.swift"
COMPOSE_FACE = ROOT / "app/src/main/res/values/strings_compose.xml"


class VaultCountLabelTest(unittest.TestCase):
    def test_the_rule_and_its_own_test_are_deleted(self):
        # The sentence had exactly one implementation and one test of that implementation; both
        # went with it, so no host can rebuild the line from a leftover rule.
        self.assertFalse((CONTRACT / "VaultCountLabel.kt").exists(),
                         "the count sentence's rule is back in the contract")
        self.assertFalse((CONTRACT_TEST / "VaultCountLabelTest.kt").exists())

    def test_the_top_bar_draws_only_the_name(self):
        top_bar = TOP_BAR.read_text(encoding="utf-8")
        self.assertIn("fun SharedVaultTopBar(", top_bar)
        self.assertIn("Text(text = title,", top_bar)
        self.assertNotIn("countLabel", top_bar,
                         "the app bar draws the count line again")
        # The parameter went with the line: a label nothing can pass cannot be drawn.
        screen = SCREEN.read_text(encoding="utf-8")
        self.assertNotIn("countLabel", screen)

    def test_no_screen_computes_the_sentence(self):
        for path in (JVM_SCREEN, PORTABLE_SCREEN):
            source = path.read_text(encoding="utf-8")
            self.assertNotIn("countLabel", source, path.name)
            self.assertNotIn("entriesSuffix", source, path.name)
            self.assertNotIn('" / "', source, path.name)

    def test_the_noun_and_its_resource_are_gone(self):
        # The noun existed only for the line: a field on `VaultStrings`, the Android mapping of
        # `compose_entries_suffix`, and the resource itself.
        strings = STRINGS.read_text(encoding="utf-8")
        self.assertNotIn("entriesSuffix", strings)
        self.assertNotIn("countLabel", strings)
        self.assertNotIn("entriesSuffix", SHARED_STRINGS.read_text(encoding="utf-8"))
        self.assertNotIn("compose_entries_suffix", SHARED_STRINGS.read_text(encoding="utf-8"))
        self.assertNotIn("compose_entries_suffix", COMPOSE_FACE.read_text(encoding="utf-8"))

    def test_the_swift_host_builds_no_sentence_of_its_own(self):
        swift = SWIFT.read_text(encoding="utf-8")
        self.assertNotIn("VaultCountLabel", swift,
                         "the iPhone builds the count sentence itself again")
        self.assertNotIn("countLabel", swift)


if __name__ == "__main__":
    unittest.main()
