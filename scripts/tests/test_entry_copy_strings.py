"""The copy chooser's title and dismiss verb are a value, not signature defaults.

`EntryCopyDialog` declared `title: String = "Choose what to copy"` and `cancelLabel: String = "Cancel"`. Both were
overrides in practice — Android and iOS pass the title and dismiss label from the same payload that supplies the
rows — so the defaults were unreachable from a translated host and invisible to the prose census, which counts call
sites and literals in a body, not default arguments.

`EntryCopyStrings` now holds them and the parameters are nullable: null means "use the value", nothing else. That
is the same shape the auto-lock dialog's background label and the SSHBoss import's field label use.

What this does not prove: no Android build, no device, no desktop window. The desktop's default title is checked as
text; how it reads above a list of field names is unmeasured.
"""
import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
VAULT = ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault"
STRINGS = VAULT / "EntryCopyStrings.kt"
DIALOG = VAULT / "EntryCopyDialog.kt"
HOST_VIEWS = ROOT / "ui-foundation/src/androidMain/kotlin/com/fairuniversal/offlineotp/ui/host/ComposeDialogViews.kt"
IOS = ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/SharedPortableSurface.kt"
DESKTOP = ROOT / "desktop-compose/src/main/kotlin/com/fairuniversal/offlineotp/desktop/compose/ComposeMain.kt"

VISIBLE = re.compile(r'(?:Text|ForestTextAction)\(\s*(?:text\s*=\s*)?"', re.S)


class TheValueTest(unittest.TestCase):
    def test_it_carries_both_words(self):
        text = STRINGS.read_text(encoding="utf-8")
        self.assertIn('val title: String = "Choose what to copy"', text)
        self.assertIn('val cancel: String = "Cancel"', text)


class TheDialogTest(unittest.TestCase):
    def test_no_wording_is_left_in_the_signature(self):
        text = DIALOG.read_text(encoding="utf-8")
        self.assertNotIn('title: String = "', text)
        self.assertNotIn('cancelLabel: String = "', text)
        self.assertIn("title: String? = null", text)
        self.assertIn("cancelLabel: String? = null", text)
        self.assertIn("strings: EntryCopyStrings = EntryCopyStrings()", text)

    def test_the_fallbacks_are_the_value(self):
        text = DIALOG.read_text(encoding="utf-8")
        self.assertIn("title = title ?: strings.title,", text)
        self.assertIn("dismissLabel = cancelLabel ?: strings.cancel", text)

    def test_no_visible_literal_survives(self):
        self.assertEqual([], VISIBLE.findall(DIALOG.read_text(encoding="utf-8")))


class TheHostsTest(unittest.TestCase):
    def test_android_still_supplies_its_payload_wording(self):
        hosts = HOST_VIEWS.read_text(encoding="utf-8")
        self.assertIn("private val title: String,", hosts)
        self.assertIn("cancelLabel = cancelLabel,", hosts)

    def test_ios_still_supplies_its_payload_wording(self):
        ios = IOS.read_text(encoding="utf-8")
        self.assertIn("title = dialog.title,", ios)
        self.assertIn("cancelLabel = dialog.dismissLabel,", ios)

    def test_the_desktop_takes_the_default(self):
        """It has no payload wording, so it renders the value's English — as it did before this slice."""
        desktop = DESKTOP.read_text(encoding="utf-8")
        call = desktop.split("ActionChooserSurfaceContent(ActionChooserSurface(", 1)[1].split("onDismiss", 1)[0]
        self.assertNotIn("title =", call)
        self.assertNotIn("EntryCopyStrings", desktop)


if __name__ == "__main__":
    unittest.main()
