"""Every screen shown before a vault is open draws in one frame.

Unlock spelled its frame out: the deep background, the centred column, the 380 dp cap, the scroll,
the 24 dp inset, the 12 dp rhythm. The first-run wizard drew none of it — no background at all, a
full-width column at a 16 dp inset, and its step counter and Back/Next row pinned to the two ends of
the window instead of sitting in the card with the form. The two screens ask the same thing of the
user, and one of them was invisible on the desktop: nothing painted the background behind it.

`SharedPreVaultFrame` is that frame now. This file holds the rule that both pre-vault screens ask for
it — and that neither paints a background, caps its own width, or insets and scrolls its own page
inside the one it was given.
"""

import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
UNLOCK = ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/unlock"
FRAME = UNLOCK / "SharedPreVaultFrame.kt"

# One host-independent screen shown before a vault is open, and the file that draws it.
SCREENS = {
    "SharedUnlockScreen": UNLOCK / "SharedUnlockScreen.kt",
    "SharedSetupWizardScreen": UNLOCK / "SharedSetupShell.kt",
}

# The wizard's pages draw inside the shell's frame, so they own neither the inset nor the scroll.
PAGES = {
    "SharedSetupCredentialsScreen": UNLOCK / "SharedSetupCredentialsScreen.kt",
    "SharedSetupCompletionScreen": UNLOCK / "SharedSetupCompletionScreen.kt",
}


class PreVaultFrameTest(unittest.TestCase):
    def test_both_pre_vault_screens_draw_one_frame(self):
        for name, path in SCREENS.items():
            text = path.read_text(encoding="utf-8")
            with self.subTest(screen=name):
                calls = text.count("SharedPreVaultFrame(") + text.count("SharedPreVaultFrame {")
                self.assertGreaterEqual(calls, 1, f"{name} must draw the pre-vault frame")
                self.assertNotIn("background(", text, f"{name} must not paint its own background")
                self.assertNotIn("widthIn(", text, f"{name} must not cap its own width")

    def test_the_frame_states_the_card_once(self):
        text = FRAME.read_text(encoding="utf-8")
        self.assertIn("const val CARD_MAX_WIDTH_DP = 380", text)
        self.assertIn("const val CARD_PADDING_DP = 24", text)
        self.assertIn("const val CONTENT_SPACING_DP = 6", text)
        self.assertIn("background(ForestPalette.backgroundDeep)", text)
        self.assertIn("widthIn(max = PreVaultMetrics.CARD_MAX_WIDTH_DP.dp)", text)
        self.assertIn("padding(horizontal = PreVaultMetrics.CARD_PADDING_DP.dp,", text)
        self.assertIn("verticalScroll(rememberScrollState())", text)

    def test_the_wizard_pages_do_not_inset_themselves(self):
        for name, path in PAGES.items():
            text = path.read_text(encoding="utf-8")
            with self.subTest(page=name):
                self.assertNotIn("padding(16.dp)", text, f"{name} must leave the inset to the frame")
                self.assertNotIn("verticalScroll(", text, f"{name} must leave the scroll to the frame")
                self.assertIn("PreVaultMetrics.CONTENT_SPACING_DP.dp", text)

    def test_the_wizard_shell_keeps_its_gate(self):
        """The frame moved; the wiring that stops a blocked step did not."""
        text = SCREENS["SharedSetupWizardScreen"].read_text(encoding="utf-8")
        self.assertIn("enabled = step > 0 && !busy && !completed", text)
        self.assertIn("enabled = !busy && (step < count - 1 || completed)", text)
        self.assertIn("strings.stepCounter(step + 1, count)", text)


if __name__ == "__main__":
    unittest.main()
