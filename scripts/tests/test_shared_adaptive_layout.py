"""One adaptive rule for the vault and every secondary page.

The builds shared their layout already, and then each host decided how wide it was allowed to be:
the desktop opened a fixed 520x820 dp window and the phone used the whole viewport. There was no
breakpoint anywhere in the tree (`WindowSizeClass`, `BoxWithConstraints`, `maxWidth` had no hits),
so the same page on a tablet or a resized window stretched one column across the screen.

`SharedAdaptiveContent` is now the only place width is decided: compact viewports draw edge to edge,
wider ones centre the same column at a readable measure. It takes no platform argument; a page asks
how wide it is, not what it runs on. Mobile system-bar and IME padding stays where it was — the host
applies it before this frame measures — so nothing here can remove the phone's safe-area inset.

What this does not prove: no window is measured and no breakpoint is executed. The arithmetic is
checked by source and the numbers are also plain constants a host test could call.
"""
import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
FOUNDATION = ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui"
ADAPTIVE = FOUNDATION / "vault/SharedAdaptiveLayout.kt"
SCREEN = FOUNDATION / "vault/SharedVaultScreen.kt"


def read(path):
    return path.read_text(encoding="utf-8")


class SharedAdaptiveLayoutTest(unittest.TestCase):
    def test_breakpoints_are_stated_once(self):
        text = read(ADAPTIVE)
        self.assertIn("enum class SharedWindowWidth { COMPACT, MEDIUM, EXPANDED }", text)
        self.assertIn("const val SHARED_MEDIUM_WIDTH_DP = 600f", text)
        self.assertIn("const val SHARED_EXPANDED_WIDTH_DP = 840f", text)
        self.assertIn("const val SHARED_CONTENT_MAX_WIDTH_DP = 720", text)
        self.assertIn("widthDp < SHARED_MEDIUM_WIDTH_DP -> SharedWindowWidth.COMPACT", text)
        self.assertIn("widthDp < SHARED_EXPANDED_WIDTH_DP -> SharedWindowWidth.MEDIUM", text)
        self.assertIn("Modifier.widthIn(max = SHARED_CONTENT_MAX_WIDTH_DP.dp).fillMaxSize()", text)

    def test_the_vault_and_secondary_pages_use_it(self):
        text = read(SCREEN)
        self.assertEqual(2, text.count("SharedAdaptiveContent(modifier = Modifier.weight(1f))"),
                         "the vault scaffold and the page frame must both use the adaptive column")
        self.assertIn("Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center)",
                      text)

    def test_no_second_width_rule_exists(self):
        offenders = []
        for path in FOUNDATION.rglob("*.kt"):
            if path == ADAPTIVE:
                continue
            text = read(path)
            for marker in ("BoxWithConstraints(", "calculateWindowSizeClass", "WindowSizeClass",
                           "SHARED_MEDIUM_WIDTH_DP", "SHARED_CONTENT_MAX_WIDTH_DP"):
                if marker in text:
                    offenders.append(f"{path.relative_to(ROOT)}: {marker}")
        self.assertEqual([], offenders, "a page invented its own breakpoint")

    def test_mobile_insets_stay_host_side(self):
        insets = ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Utilities/ActivityContentInsets.kt"
        themed = ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/ThemedActivity.kt"
        self.assertTrue(insets.is_file())
        self.assertIn("ActivityContentInsets.install", read(themed))
        text = read(insets)
        for inset in ("systemBars", "displayCutout", "ime"):
            self.assertIn(inset, text)
        # The shared layout never imports an Android inset type; the phone keeps owning its edges.
        self.assertNotIn("WindowInsets", read(ADAPTIVE))
        self.assertNotIn("android.", read(ADAPTIVE))


if __name__ == "__main__":
    unittest.main()
