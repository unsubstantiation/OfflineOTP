"""The vault screen's header decisions are made in one file now.

F8 left two composition roots over one component set, and the difference between them was not layout
(the frame is `SharedVaultPage`) but *policy*: which header regions exist for a given state. The
desktop hid its top bar, progress, tools, search, tabs and sort strip behind "show controls"; the
iPhone drew them regardless. Each build answered the question in its own file, so a change to one
answer could not be seen in the other. One rule answers for every build now: controls off hides the
whole header, on every host.
"""

import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
ROOT_FILE = ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/SharedVaultScreenRoot.kt"
DESKTOP = ROOT / "ui-foundation/src/jvmHostMain/kotlin/com/fairuniversal/offlineotp/ui/vault/VaultView.kt"
IOS = ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/PortableVaultScreen.kt"
SANDBOX = ROOT / "scripts/kotlin-sandbox/run.sh"


class VaultScreenRootTest(unittest.TestCase):
    def test_both_hosts_fill_one_root(self):
        for name, path in (("desktop", DESKTOP), ("iOS", IOS)):
            with self.subTest(host=name):
                self.assertIn("SharedVaultScreenContent(", path.read_text(encoding="utf-8"))
        common = ROOT_FILE.with_name("SharedVaultScreenContent.kt").read_text()
        self.assertIn("SharedVaultScreenRoot(", common)

    def test_neither_host_decides_which_regions_exist(self):
        for name, path in (("desktop", DESKTOP), ("iOS", IOS)):
            text = path.read_text(encoding="utf-8")
            with self.subTest(host=name):
                self.assertNotIn("vaultPageSlot(", text,
                                 "a host must hand its state to the policy, not gate the slots")

    def test_the_progress_rule_is_written_once(self):
        text = ROOT_FILE.read_text(encoding="utf-8")
        self.assertIn("globalProgress > 0f", text)
        self.assertIn("!hideGlobalTimeout && hasEntries", text)
        for name, path in (("desktop", DESKTOP), ("iOS", IOS)):
            with self.subTest(host=name):
                self.assertNotIn("> 0f", path.read_text(encoding="utf-8"))

    def test_each_host_states_only_its_inputs(self):
        for name, path in (("iOS", IOS), ("root", ROOT_FILE)):
            with self.subTest(host=name):
                text = path.read_text(encoding="utf-8")
                self.assertNotIn("progressFollowsControls", text,
                                 "the controls-hidden rule is written once in the root, not per host")
                self.assertNotIn("topBarFollowsControls", text,
                                 "the controls-hidden rule is written once in the root, not per host")
        desktop = DESKTOP.read_text(encoding="utf-8")
        common = ROOT_FILE.with_name("SharedVaultScreenContent.kt").read_text()
        self.assertNotIn("hasTags", common)

    def test_only_common_assembly_chooses_screen_widgets(self):
        common = ROOT_FILE.with_name("SharedVaultScreenContent.kt").read_text()
        for widget in ("SharedVaultTopBar(", "SharedVaultGlobalProgressBar(", "SharedVaultToolsDialog(",
                       "SharedVaultHeaderIconAction(", "SharedVaultSearchField(", "SharedVaultCategoryBar(",
                       "SharedVaultEmptyState(", "SharedVaultList(", "SharedVaultRenderedCard("):
            self.assertIn(widget, common)
            for path in (DESKTOP, IOS):
                self.assertNotIn(widget, path.read_text(), f"{path.name} must supply values, not assemble {widget}")
        # The tools band is gone: the catalogue is the header's overflow dialog, so no host can
        # grow a second row of tool buttons beside it.
        self.assertNotIn("SharedVaultToolsBar(", common)
        for path in (DESKTOP, IOS):
            self.assertNotIn("SharedVaultToolsBar(", path.read_text())
        # Entry tags were removed in 0935655; there is no tag bar to assemble on any host.
        self.assertNotIn("SharedVaultTagBar(", common)
        for path in (DESKTOP, IOS):
            self.assertNotIn("SharedVaultTagBar(", path.read_text())
        self.assertIn("hasEntries = state.hasEntriesInAnyTab", IOS.read_text())
        self.assertNotIn("hasEntries = state.cards.isNotEmpty()", IOS.read_text())
        self.assertIn("onCardCommand(card, command)", common)
        self.assertIn("canMove = canMove, onMove = onMove", common)

    def test_the_sandbox_compiles_the_root(self):
        self.assertIn('"$ROOT/ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/SharedVaultScreenRoot.kt"',
                      SANDBOX.read_text(encoding="utf-8"))


if __name__ == "__main__":
    unittest.main()
