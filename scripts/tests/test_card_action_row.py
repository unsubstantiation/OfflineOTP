"""Guards for the order of a card's action row.

`portableCardContent` (the Apple path) built the row as reveal, copy, copyAccount, copyPassword, pin,
move, step, emailDetails, edit; `vaultCardContent` (the phone and the desktop) built copy, copyAccount,
copyPassword, pin, step, reveal, emailDetails, edit. The two rows were exact mirrors of each other, and
the test that compared them said so: it reversed the Apple list before comparing. So an iPhone card
offered Reveal where the other two hosts offered Copy, and every row read backwards between hosts.

The shared adapter now emits the row in the order the phone and the desktop already drew it, with the
Apple-only reorder pair leading it in place of the drag handle those hosts use instead.

A guard failure means one adapter's row was reordered again, or the pinned comparison went back to
comparing a mirrored list.
"""

import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
APPLE_ADAPTER = ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/PortableCardPresentation.kt"
JVM_ADAPTER = ROOT / "ui-model/src/jvmHostMain/kotlin/com/fairuniversal/offlineotp/ui/vault/VaultCardPresentation.kt"
TEST = ROOT / "ui-model/src/desktopTest/kotlin/com/fairuniversal/offlineotp/ui/vault/VaultRenderContractTest.kt"

# The keys are `PortableCardCommands` constants now, so the guard names the constant rather than the
# string: a key can no longer drift between the two adapters without both of them changing.
ORDER = ["COPY", "COPY_ACCOUNT", "COPY_PASSWORD", "PIN", "STEP", "REVEAL", "EMAIL_DETAILS", "EDIT"]


def positions(text: str, keys, marker: str) -> list[int]:
    return [text.index("%s(PortableCardCommands.%s" % (marker, key)) for key in keys]


class CardActionRowGuardTest(unittest.TestCase):
    def setUp(self):
        self.apple = APPLE_ADAPTER.read_text()
        self.jvm = JVM_ADAPTER.read_text()
        self.projection = (ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/VaultCardCommandProjection.kt").read_text()

    def test_the_apple_row_is_in_the_order_the_other_hosts_use(self):
        found = positions(self.projection, ORDER, "addCommand")
        self.assertEqual(sorted(found), found,
                         "the Apple card's action row is out of order again")

    def test_the_reorder_pair_leads_the_apple_row(self):
        # The Apple card has no drag handle; its move pair stands where that handle sits.
        self.assertLess(self.projection.index("addCommand(PortableCardCommands.MOVE_UP"),
                        self.projection.index("addCommand(PortableCardCommands.COPY"))

    def test_the_jvm_row_keeps_the_same_relative_order(self):
        found = positions(self.projection, ORDER, "addCommand")
        self.assertEqual(sorted(found), found, "the JVM card's action row is out of order again")
        self.assertNotIn("command(PortableCardCommands.MOVE_UP", self.jvm,
                         "the JVM hosts reorder by dragging, not by a command")

    def test_reveal_comes_after_the_actions_that_hand_over_secrets(self):
        for name, text in (("apple", self.apple), ("jvm", self.jvm)):
            self.assertIn("VaultCardCommandProjection.commands(", text, name)
        self.assertLess(self.projection.index("addCommand(PortableCardCommands.COPY"),
                        self.projection.index("addCommand(PortableCardCommands.REVEAL"))

    def test_the_pinned_comparison_no_longer_mirrors_the_apple_row(self):
        test = TEST.read_text()
        self.assertIn('listOf("moveUp", "moveDown", "copy", "copyAccount", "copyPassword", "pin",\n'
                      '            "step", "reveal", "emailDetails", "edit")', test)
        self.assertIn('listOf("copy", "copyAccount", "copyPassword", "pin", "step", "reveal",\n'
                      '            "emailDetails", "edit")', test)
        self.assertNotIn('portable.actions.filter { it.key != "edit" }.map { it.key }.reversed()', test,
                         "the comparison went back to reversing the Apple row")


if __name__ == "__main__":
    unittest.main()
