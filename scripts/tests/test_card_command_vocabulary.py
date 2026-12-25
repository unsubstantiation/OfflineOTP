"""One vocabulary for the keys a vault card sends back, and no host may invent one.

A card action is a string: the renderer builds the row with a key, and the host matches that key in a
`when`/`switch` somewhere else. Nothing type-checks the pair, so a mismatch is silent — the row renders,
the tap does nothing, and no log line says so. The same key was also spelled by hand in four places: the
contract's own card presentation, the JVM frame adapter that builds the same rows for Android and
desktop, the surface that draws a confirm button, and the Swift switch that answers them.

`PortableCardCommands` is that vocabulary. This guard holds both ends:

* the declared set is pinned, so adding a key is a deliberate edit to this file as well;
* no Kotlin file outside the object spells one of those keys as a literal, so the send side cannot drift
  back to strings;
* every host's `case "…"` is a declared key, so a host cannot answer something no surface sends.

The set is a union on purpose: the phone has no drag handle, so it answers the move pair from another
surface, and a host without a password copy answers nothing for `copyPassword`. What the guard does not
claim is that every host answers every key — only that a key a host answers is one that exists.

What this does not prove: that any Swift or Kotlin compiles. It reads source text.
"""
import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
VOCABULARY = ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/PortableCardCommands.kt"
SWIFT = ROOT / "ios/App/Sources/ComposeVaultHost.swift"

# The three files that build a card's keys. Deliberately not "every Kotlin file": other vocabularies
# share spellings — the settings catalogue has a `doubleTap` preference, the surface keys include
# `delete`, the hardware page has its own `copy` and `delete` commands — so a directory-wide scan would
# report drift that is not drift.
CARD_SENDERS = [
    "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/VaultCardCommandProjection.kt",
    "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/PortableCardPresentation.kt",
    "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/PortableVaultScreen.kt",
    "jvm-adapters/src/main/kotlin/com/fairuniversal/offlineotp/ui/vault/VaultCardPresentation.kt",
]

DECLARED = {
    "copy", "copyBackground", "sendKeystrokes", "copyAccount", "copyPassword", "reveal", "pin", "step",
    "counter", "details", "emailDetails", "edit", "delete", "moveUp", "moveDown", "confirm", "tap",
    "doubleTap",
}


def declared_keys():
    text = VOCABULARY.read_text(encoding="utf-8")
    return set(re.findall(r'const val \w+ = "([^"]+)"', text))


class VocabularyTest(unittest.TestCase):
    def test_the_declared_set_is_the_one_this_guard_pins(self):
        self.assertEqual(DECLARED, declared_keys(),
                         "a card key was added or removed; update the table with it")

    def test_every_key_is_in_all(self):
        text = VOCABULARY.read_text(encoding="utf-8")
        block = text.split("val ALL: Set<String> = setOf(", 1)[1].split(")", 1)[0]
        for name in re.findall(r"const val (\w+) =", text):
            self.assertIn(name, block, f"{name} is declared but missing from ALL")

    def test_no_sender_spells_a_key(self):
        offenders = []
        for name in CARD_SENDERS:
            path = ROOT / name
            self.assertTrue(path.exists(), name)
            text = re.sub(r"/\*.*?\*/", "", path.read_text(encoding="utf-8"), flags=re.S)
            text = re.sub(r"//[^\n]*", "", text)
            for key in DECLARED:
                if f'"{key}"' in text:
                    offenders.append(f"{name}: {key}")
        self.assertEqual([], sorted(offenders), "a card key is spelled by hand again")

    def test_the_phone_only_answers_declared_keys(self):
        swift = SWIFT.read_text(encoding="utf-8")
        # The card command switch is the one that starts at `func card(index: Int32, action: String)`.
        dispatch = swift.split("func card(index: Int32, action: String)", 1)[1].split("func showQrUnavailable", 1)[0]
        cases = set()
        for line in dispatch.splitlines():
            if line.strip().startswith("case "):
                cases.update(re.findall(r'"(\w+)"', line))
        self.assertGreaterEqual(len(cases), 10, "the card dispatch lost its cases")
        self.assertEqual(set(), cases - DECLARED, "the phone answers a key no surface sends")
        # The keys the phone has no surface for: recorded, so closing one is noticed rather than
        # assumed. `tap`/`doubleTap` are the JVM frame's single- and double-tap mappings;
        # `confirm` is a page row; `copyBackground`/`sendKeystrokes` are performed as `copy` on
        # this host, so its switch never sees them.
        self.assertEqual({"tap", "doubleTap", "confirm", "copyBackground", "sendKeystrokes"}, DECLARED - cases)

    def test_the_jvm_dispatch_covers_the_keys_the_jvm_frame_sends(self):
        adapter = (ROOT / "jvm-adapters/src/main/kotlin/com/fairuniversal/offlineotp/ui/vault/VaultCardPresentation.kt").read_text(encoding="utf-8")
        handled = set(re.findall(r"PortableCardCommands\.(\w+) ->", adapter))
        sent = set(re.findall(r"command\(PortableCardCommands\.(\w+)", adapter))
        self.assertEqual(set(), sent - handled, "the frame sends a key its dispatch does not answer")


if __name__ == "__main__":
    unittest.main()
