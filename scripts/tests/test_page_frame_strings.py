"""The shared page frame and first-run wizard take their two hardcoded strings from values.

Two literals, both shapes this migration has met before:

* `ForestTextAction(text = "Back", …)` in `SharedPageNavigation` — the frame every secondary page renders. The
  page content inside it was already translated, so a localized device showed a translated Settings/Tools page
  under an English back button;
* `Text("${step + 1} / $count")` in `SharedSetupShell` — a separator and an order fixed in Kotlin. The counter is
  a `%1$d` / `%2$d` formatter and receives the step already one-based, because counting from zero is a property of
  the wizard, not of the language.

Both values are wired on the builds that render them: `VaultPageComposeView` — the one view settings and backups
mount — takes the page body and resolves its Back word through the shared chrome (`PortablePageChrome`) in the
activity's locale, `SetupShellComposeView` takes `setup`, and the activities resolve them from resources. The
constructor parameter sits *before* the trailing lambda, because a trailing lambda can only bind to the last
parameter — the first attempt put it after and the sandbox refused to compile.

What this does not prove: no Android build, no device, no desktop window. Nothing here presses Back on a
localized device or walks the wizard through its two steps in a longer language.
"""
import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
SHARED = ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui"
NAV_STRINGS = SHARED / "vault/SharedNavigationStrings.kt"
NAV_VIEW = SHARED / "vault/SharedVaultScreen.kt"
SETUP_STRINGS = SHARED / "unlock/SharedSetupStrings.kt"
SETUP_VIEW = SHARED / "unlock/SharedSetupShell.kt"
CHROME = ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/PortablePageChrome.kt"
SETUP_MAPPER = ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/ui/AndroidSharedSetupStrings.kt"
HOST_VIEWS = ROOT / "ui/src/androidMain/kotlin/com/fairuniversal/offlineotp/ui/host/ComposeDialogViews.kt"
VALUES = ROOT / "app/src/main/res/values"


def resources():
    found = {}
    for path in sorted(VALUES.glob("*.xml")):
        for match in re.finditer(r'<string name="([a-z0-9_]+)"[^>]*>(.*?)</string>',
                                 path.read_text(encoding="utf-8"), re.S):
            found[match.group(1)] = match.group(2)
    return found


class NavigationStringsTest(unittest.TestCase):
    def test_the_frame_no_longer_hardcodes_the_back_verb(self):
        text = NAV_VIEW.read_text(encoding="utf-8")
        self.assertNotIn('text = "Back"', text)
        self.assertIn("ForestTextAction(text = strings.back", text)

    def test_the_shared_chrome_agrees_with_the_default(self):
        res = resources()
        self.assertEqual('val back: String = "Back"'.split(" = ")[1].strip('"'), res["compose_navigation_back"])
        chrome = CHROME.read_text(encoding="utf-8")
        self.assertIn('t(locale, "compose_navigation_back")', chrome)

    def test_the_android_page_takes_a_body_value(self):
        hosts = HOST_VIEWS.read_text(encoding="utf-8")
        # One view for both pages, so one place to wire the host's words: the page body the
        # contract states decides the frame, and the locale the activity renders decides the words.
        block = hosts[hosts.index("class VaultPageComposeView("):]
        block = block[:block.index(") : AbstractComposeView(context)")]
        self.assertIn("body: com.fairuniversal.offlineotp.ui.portable.VaultPageBody", block)
        self.assertNotIn("navigation", block)
        self.assertNotIn("class SettingsOverviewComposeView(", hosts)
        self.assertNotIn("class BackupOverviewComposeView(", hosts)
        # The body owns the frame now; the shared page content hands it the chrome's words and
        # the Back row, so no host spells the Back word itself.
        self.assertIn("VaultSecondaryPageContent(", hosts)
        self.assertNotIn("SharedPageNavigation(", hosts)
        self.assertNotIn('text = "Back"', hosts)


class SetupStringsTest(unittest.TestCase):
    def test_the_counter_is_a_formatter(self):
        self.assertIn("strings.stepCounter(step + 1, count)", SETUP_VIEW.read_text(encoding="utf-8"))
        self.assertNotIn('"${step + 1} / $count"', SETUP_VIEW.read_text(encoding="utf-8"))

    def test_the_resource_keeps_both_placeholders(self):
        res = resources()["compose_setup_step_counter"]
        self.assertIn("%1$d", res)
        self.assertIn("%2$d", res)

    def test_the_one_based_step_is_computed_at_the_call_site(self):
        """Counting from zero belongs to the wizard; the message only ever sees "2 / 2"."""
        self.assertIn("val stepCounter: (Int, Int) -> String", SETUP_STRINGS.read_text(encoding="utf-8"))
        self.assertIn("res.getString(R.string.compose_setup_step_counter, step, count)",
                      SETUP_MAPPER.read_text(encoding="utf-8"))

    def test_the_wizard_takes_the_value_before_the_trailing_lambda(self):
        """A trailing lambda binds to the last parameter only; the value must come first."""
        hosts = HOST_VIEWS.read_text(encoding="utf-8")
        block = hosts[hosts.index("class SetupWizardComposeView("):]
        block = block[:block.index(") : AbstractComposeView(context)")]
        self.assertIn("private val chrome: SharedSetupStrings,", block)
        self.assertLess(block.index("chrome: SharedSetupStrings"), block.index("onFinish"))
        self.assertLess(block.index("onCreateVault"), block.index("onRestore"))


if __name__ == "__main__":
    unittest.main()
