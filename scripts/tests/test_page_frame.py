"""Every page in the vault frame is the same page, and a page is not a dialog.

`SharedSurfacePage` owns the secondary-page frame: the Back row, the background, the 16 dp inset, the
12 dp rhythm and the scroll. The settings/backups page and the hardware page draw through it. The
About page did not: it called `SharedPageNavigation` itself and lay `AboutContent` out flush against
the screen edge, inside the *dialog's* 380 dp body window — so the one page in the vault had no inset,
no heading and a scrolling box floating in the top third of the screen, while the page beside it had
all three.

The two rules this file holds:

1. a page draws through the frame, never through the navigation widget underneath it;
2. a bounded body window belongs to the dialog. `AboutContent` takes one only when the caller asks
   for it, and the page asks not to.
"""

import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
VAULT = ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault"
FRAME = VAULT / "SharedSurfaceRows.kt"
ABOUT = VAULT / "AboutDialog.kt"

# A composable that draws a whole secondary page, and so must go through the frame.
PAGES = {
    "SharedVaultToolsScreen": VAULT / "SharedVaultToolsScreen.kt",
    "SharedHardwareKeysScreen": VAULT / "SharedHardwareKeysScreen.kt",
    "SharedAboutScreen": ABOUT,
}


class PageFrameTest(unittest.TestCase):
    def test_every_page_draws_through_the_frame(self):
        for name, path in PAGES.items():
            text = path.read_text(encoding="utf-8")
            with self.subTest(page=name):
                self.assertIn("SharedSurfacePage(", text, f"{name} must draw the page frame")
                self.assertNotIn("SharedPageNavigation(", text,
                                 f"{name} must not draw the navigation the frame already owns")

    def test_the_frame_states_the_inset_and_rhythm_once(self):
        text = FRAME.read_text(encoding="utf-8")
        self.assertIn("const val PAGE_INSET_DP = 16", text)
        self.assertIn("const val PAGE_SPACING_DP = 6", text)
        # A busy page disables its Back row with the other rows, not only inside the host handler.
        self.assertIn("SharedPageNavigation(onBack = onBack, enabled = !busy, strings = navigation)", text)
        self.assertIn(".padding(horizontal = PAGE_INSET_DP.dp, vertical = PAGE_INSET_VERTICAL_DP.dp)", text)
        self.assertIn("Arrangement.spacedBy(PAGE_SPACING_DP.dp)", text)

    def test_a_page_has_no_body_window(self):
        text = ABOUT.read_text(encoding="utf-8")
        self.assertIn("windowed: Boolean = true", text)
        # One bounded window, inside the branch that asks for it.
        self.assertEqual(1, text.count("heightIn(max = AboutMetrics.DIALOG_WINDOW_DP.dp)"))
        windowed = text.index("if (windowed) {")
        bounded = text.index("heightIn(max = AboutMetrics.DIALOG_WINDOW_DP.dp)")
        self.assertGreater(bounded, windowed, "the window must sit inside the dialog branch")
        # The page asks not to have one.
        page = text.index("fun SharedAboutScreen(")
        self.assertIn("windowed = false", text[page:], "the About page must not draw a dialog's window")
        self.assertIn("SharedSurfacePage(", text[page:])

    def test_the_dialog_keeps_its_window(self):
        """The dialog is where the window is right: it is the reason `windowed` exists at all."""
        text = ABOUT.read_text(encoding="utf-8")
        dialog = text.index("fun AboutDialog(")
        self.assertIn("AboutContent(version = version", text[dialog:])
        self.assertNotIn("windowed = false", text[dialog:text.index("fun SharedAboutScreen(")])

    def test_about_names_its_numbers(self):
        """No bare layout literal may come back into the page or the dialog."""
        text = ABOUT.read_text(encoding="utf-8")
        body = text[text.index("object AboutMetrics"):]
        after_metrics = body[body.index("}\n"):]
        for literal in ("380.dp", "6.dp", "8.dp", "4.dp", "12.dp"):
            with self.subTest(literal=literal):
                self.assertNotIn(f"= {literal}", after_metrics)
                self.assertNotIn(f"height({literal})", after_metrics)
        self.assertIn("const val DIALOG_WINDOW_DP = 380", body)


if __name__ == "__main__":
    unittest.main()
