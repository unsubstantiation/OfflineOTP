"""One vault page, three hosts.

`VaultScreen` (Android and desktop) and `PortableVaultScreen` (iOS) each built the unlocked page
themselves from the same `SharedVault*` components, and disagreed about the parts no single component
owns: the background, whether the empty state centres, the top bar's height, the filter band's
metrics, the gap under it, and the card list's insets and row spacing. Every one of those is a
decision about the *frame*, so it now lives in one place — `SharedVaultPage` — and both screens only
fill slots with content.

These guards keep it that way. What they do not prove: no device or window was run, so the shared
numbers are asserted, not seen.
"""

import pathlib
import unittest

ROOT = pathlib.Path(__file__).resolve().parents[2]
VAULT = ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault"
JVM_VAULT = ROOT / "ui/src/jvmHostMain/kotlin/com/fairuniversal/offlineotp/ui/vault"
PAGE = VAULT / "SharedVaultPage.kt"
PORTABLE = VAULT / "PortableVaultScreen.kt"
JVM_SCREEN = JVM_VAULT / "VaultScreen.kt"


def call_arguments(text, call):
    """Every argument list written for `call`, so a screen's overrides can be read without Compose."""
    start = text.index(call) + len(call)
    depth = 1
    for end in range(start, len(text)):
        if text[end] == "(":
            depth += 1
        elif text[end] == ")":
            depth -= 1
            if depth == 0:
                return text[start:end]
    raise AssertionError(f"unbalanced {call}")


class SharedVaultPageTest(unittest.TestCase):
    def test_both_screens_draw_through_the_one_page(self):
        for path in (JVM_SCREEN, PORTABLE):
            text = path.read_text(encoding="utf-8")
            self.assertIn("SharedVaultScreenRoot(", text,
                          f"{path.name} must fill the one vault screen")
            self.assertNotIn("SharedVaultScaffold(", text,
                             f"{path.name} must not build its own frame")
        root = (ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/SharedVaultScreenRoot.kt").read_text()
        self.assertIn("SharedVaultPage(", root, "the root is what draws the page")

    def test_the_page_is_the_only_scaffold(self):
        owners = []
        for path in ROOT.rglob("*.kt"):
            if "build/" in str(path) or "/reports/" in str(path):
                continue
            if "fun SharedVaultScaffold(" in path.read_text(encoding="utf-8"):
                continue
            if "SharedVaultScaffold(" in path.read_text(encoding="utf-8"):
                owners.append(path.name)
        self.assertEqual(["SharedVaultPage.kt"], owners)

    def test_the_page_is_the_only_filter_band(self):
        owners = []
        for path in ROOT.rglob("*.kt"):
            if "build/" in str(path) or "/reports/" in str(path):
                continue
            if "fun SharedVaultFilterHeader(" in path.read_text(encoding="utf-8"):
                continue
            if "SharedVaultFilterHeader(" in path.read_text(encoding="utf-8"):
                owners.append(path.name)
        self.assertEqual(["SharedVaultPage.kt"], owners)

    def test_the_page_owns_background_centring_and_filter_metrics(self):
        page = PAGE.read_text(encoding="utf-8")
        self.assertIn("backgroundColor = ForestPalette.backgroundDeep", page)
        self.assertIn("centerEmpty = true", page)
        self.assertIn("const val VAULT_PAGE_FILTER_HORIZONTAL_PADDING_DP = 16", page)
        self.assertIn("const val VAULT_PAGE_FILTER_VERTICAL_PADDING_DP = 10", page)
        self.assertIn("const val VAULT_PAGE_FILTER_ITEM_SPACING_DP = 10", page)

    def test_neither_screen_decides_the_frame(self):
        for path in (JVM_SCREEN, PORTABLE):
            text = path.read_text(encoding="utf-8")
            for frame in ("backgroundColor =", "centerEmpty =", "SharedVaultFilterHeader("):
                self.assertNotIn(frame, text, f"{path.name} must not pick {frame}")

    def test_neither_screen_overrides_the_list_insets(self):
        """The list's own defaults are the one set of insets; a page passing its own is how the two
        screens drifted from 12/12/4/24 with no row spacing to 16/16/4/24 with eight."""
        for path in (JVM_SCREEN, PORTABLE):
            args = call_arguments(path.read_text(encoding="utf-8"), "SharedVaultList(")
            for override in ("contentPadding", "spacingDp", "shadow"):
                self.assertNotIn(override, args, f"{path.name} must not override {override}")

    def test_the_filter_band_insets_the_chips_once(self):
        """A bar inside the band must not add its own inset: `VaultScreen` used to pass 8 and 16 to
        bars that already sat in a 16 dp band, so its chips ended at 24 and 32 dp."""
        jvm_components = (JVM_VAULT / "VaultComponents.kt").read_text(encoding="utf-8")
        for bar in ("SharedVaultCategoryBar(", "SharedVaultTagBar("):
            args = call_arguments(jvm_components, bar)
            self.assertRegex(args, r"horizontalPaddingDp\s*=\s*0", bar)
        portable = PORTABLE.read_text(encoding="utf-8")
        for bar in ("SharedVaultCategoryBar(", "SharedVaultTagBar("):
            self.assertRegex(call_arguments(portable, bar), r"horizontalPaddingDp\s*=\s*0", bar)

    def test_both_screens_keep_their_own_content(self):
        """Convergence is the frame, not the features: the iOS fallback actions and the tag-rule
        action stay, and the JVM page keeps its host count label and tools bar."""
        portable = PORTABLE.read_text(encoding="utf-8")
        for action in ('onTool("add")', 'onTool("sort")', 'onTool("backups")', 'onTool("settings")'):
            self.assertIn(action, portable)
        self.assertIn('onTool("tagRule")', portable)
        self.assertIn("SharedVaultRenderedCard(", portable)

        jvm = JVM_SCREEN.read_text(encoding="utf-8")
        self.assertIn("VaultToolsBar(", jvm)
        self.assertIn("countLabel(state, strings)", jvm)
        self.assertIn("VaultEntryCard(card, strings, appearance, actions, artwork)", jvm)


if __name__ == "__main__":
    unittest.main()
