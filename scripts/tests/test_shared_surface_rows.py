"""One row list, one page frame. Does not render Compose; it reads the layout decisions."""
from pathlib import Path
import re
import unittest

ROOT = Path(__file__).resolve().parents[2]
FOUNDATION = ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault"
ROWS = FOUNDATION / "SharedSurfaceRows.kt"
PAGES = {
    "tools/settings/backups page": FOUNDATION / "SharedVaultToolsScreen.kt",
    "hardware page": FOUNDATION / "SharedHardwareKeysScreen.kt",
    "portable dialogs": FOUNDATION / "PortableVaultScreen.kt",
    "tools dialog": FOUNDATION / "SharedVaultToolsDialog.kt",
}


def text(path):
    return path.read_text(encoding="utf-8")


class OneRowListTest(unittest.TestCase):
    def test_the_row_list_is_the_only_place_a_row_is_drawn(self):
        rows = text(ROWS)
        for marker in ("class SurfaceRow(", "class SurfaceSection(", "fun SharedSurfaceBody(",
                       "fun SharedSurfaceRow(", "object SurfaceRowMetrics", "fun SharedSurfacePage(",
                       "fun PortableToolItem.asSurfaceRow()", "fun PortableRow.asSurfaceRow()"):
            self.assertIn(marker, rows, marker)
        # Every kind the iPhone's dialogs drew is still a kind: nothing was dropped to fit a page.
        for kind in ("ACTION", "INFO", "TOGGLE", "FIELD"):
            self.assertIn(kind, rows, kind)
        for kind in ("KIND_TOGGLE", "KIND_TEXT", "KIND_SECURE", "KIND_INFO"):
            self.assertIn("PortableRow." + kind, rows, kind)

    def test_no_page_or_dialog_draws_its_own_rows_or_frame(self):
        rows = text(ROWS)
        for name, path in PAGES.items():
            body = text(path)
            with self.subTest(page=name):
                # Rows come from the one body, never from a local loop over a contract's rows.
                self.assertNotIn("PortableRowView", body, name)
                self.assertNotIn("section.rows.forEach", body, name)
                self.assertNotIn("group.items.forEach", body, name)
                # And the frame's numbers live in SharedSurfaceRows.kt only.
                for number in ("padding(16.dp)", "spacedBy(12.dp)", "backgroundDeep"):
                    self.assertNotIn(number, body, name)
        self.assertIn("PAGE_INSET_DP = 16", rows)
        self.assertIn("PAGE_SPACING_DP = 12", rows)
        self.assertIn("SurfaceRowMetrics.SECTION_SPACING_DP.dp", rows)

    def test_every_page_and_dialog_goes_through_the_shared_body(self):
        pages = text(PAGES["tools/settings/backups page"])
        self.assertIn("SharedSurfacePage(", pages)
        hardware = text(PAGES["hardware page"])
        self.assertIn("SharedSurfacePage(", hardware)
        # The hardware page keeps its own control, in the frame's own slot.
        self.assertIn("fields = {", hardware)
        self.assertIn("PortableInputBounds.MAX_TEXT_CHARS", hardware)
        dialogs = text(PAGES["portable dialogs"])
        self.assertIn("SharedSurfaceBody(", dialogs)
        self.assertIn("enabled = !state.busy", dialogs)
        tools = text(PAGES["tools dialog"])
        self.assertIn("SharedSurfaceBody(", tools)

    def test_the_row_list_is_compiled_by_the_sandbox(self):
        run = text(ROOT / "scripts/kotlin-sandbox/run.sh")
        for name in ("SharedSurfaceRows.kt", "PortableVaultScreen.kt"):
            self.assertIn(name, run, name)

    def test_padding_is_not_spelled_by_the_pages_as_dp_literals(self):
        # The row list names the numbers; a page that spells `4.dp` has started its own layout again.
        for path in PAGES.values():
            body = text(path)
            literals = re.findall(r"\b\d+\.dp\b", body)
            self.assertEqual([], literals, f"{path.name} spells its own spacing: {literals}")


if __name__ == "__main__":
    unittest.main()
