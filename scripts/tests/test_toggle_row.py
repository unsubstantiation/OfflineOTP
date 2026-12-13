"""A two-state row is drawn once, like every other row.

The shared surface renderer has exactly one toggle row: the label on the left, the checkbox on the
right, `SurfaceRowMetrics` around it. Nine dialogs did not use it — they built `Row { Checkbox(..);
Text(..) }` themselves, with the checkbox on the *left* in most of them, an 8 dp gap here and none
there, and 4 dp of vertical padding or 8 or none per file. The same setting therefore looked different
depending on which surface opened it, and the difference was invisible to every existing guard because
each file was internally consistent.

Now `SharedToggleRow` is the one implementation, delegating to `SharedSurfaceRow`, and this file holds
the rule: no other Compose file in `ui-foundation` draws a `Checkbox` at all.
"""

import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
FOUNDATION = ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui"
ROWS = FOUNDATION / "vault/SharedSurfaceRows.kt"

# Every surface that shows a two-state row, and shows it through the shared row.
USERS = [
    "vault/AutoLockDialog.kt",
    "vault/HideableDialog.kt",
    "vault/EntryConfirmationDialog.kt",
    "vault/HardwareCopyDialog.kt",
    "vault/PreferencesExportDialog.kt",
    "vault/MultiChoiceSelectionDialog.kt",
    "vault/SharedCardLayoutDialog.kt",
    "vault/SshBossExportDialog.kt",
    "vault/TagsDialog.kt",
]


class ToggleRowTest(unittest.TestCase):
    def test_only_the_row_renderer_draws_a_checkbox(self):
        offenders = []
        for path in FOUNDATION.rglob("*.kt"):
            if path == ROWS:
                continue
            if "Checkbox(" in path.read_text(encoding="utf-8"):
                offenders.append(str(path.relative_to(ROOT)))
        self.assertEqual([], offenders,
                         "a dialog is drawing its own checkbox row; draw SharedToggleRow instead")

    def test_the_row_renderer_draws_one(self):
        text = ROWS.read_text(encoding="utf-8")
        self.assertEqual(1, text.count("Checkbox("), "the toggle row is the one checkbox in the tree")
        self.assertIn("SurfaceRowKind.TOGGLE -> Row(", text)

    def test_every_toggle_surface_uses_the_row(self):
        for relative in USERS:
            text = (FOUNDATION / relative).read_text(encoding="utf-8")
            with self.subTest(surface=relative):
                self.assertIn("SharedToggleRow(", text)

    def test_the_row_is_the_shared_one(self):
        text = ROWS.read_text(encoding="utf-8")
        start = text.index("fun SharedToggleRow(")
        body = text[start:text.index("\n}", start)]
        self.assertIn("SharedSurfaceRow(", body, "the toggle row must be the shared row, not a copy")
        self.assertIn("kind = SurfaceRowKind.TOGGLE", body)
        # One press flips it: the click and the checkbox cannot disagree about the next state.
        self.assertIn("onAction = { if (enabled) onCheckedChange(!checked) }", body)


if __name__ == "__main__":
    unittest.main()
