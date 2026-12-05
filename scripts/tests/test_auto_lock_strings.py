"""The shared auto-lock timeout dialog takes its words from the host.

Two shapes mattered here.

* **The "Selected:" marker is a formatter.** The old row was `if (seconds == selected) "Selected: $label" else
  label`, which put the marker first with a colon after it in English. `selectedOption(label)` fills one `%1$s`
  placeholder instead, so a language can put the marker after the label or use a different word.
* **The background-relock label is an override, not a copy.** Android, the desktop window and the iOS app each
  do something different when backgrounded, so each passes its own phrase; the shared default lives in the value
  and the dialog falls back to it when a host passes none. The parameter is nullable for exactly that reason and
  is not a second way to hide the checkbox — that is `relockOnBackground`, a separate `Boolean?`.

What this does not prove: no Android build, no device, no Xcode, no desktop window. `AutoLockOptions.label` still
builds "Disabled", "1 minute", "30 seconds" in English in `:ui-contract`, so the rows inside a translated dialog
remain English, and those are the strings a user scans before choosing a timeout.
"""
import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
VAULT = ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault"
STRINGS = VAULT / "AutoLockStrings.kt"
DIALOG = VAULT / "AutoLockDialog.kt"
MAPPER = ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/ui/AndroidAutoLockStrings.kt"
HOST_VIEWS = ROOT / "ui/src/androidMain/kotlin/com/fairuniversal/offlineotp/ui/host/ComposeDialogViews.kt"
ACTIVITY = ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/MainActivity.kt"
DESKTOP = ROOT / "desktop-compose/src/main/kotlin/com/fairuniversal/offlineotp/desktop/compose/ComposeMain.kt"
IOS = ROOT / "ui-foundation/src/iosMain/kotlin/com/fairuniversal/offlineotp/ui/vault/PortableVaultViewController.kt"
OPTIONS = ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/AutoLockOptions.kt"
VALUES = ROOT / "app/src/main/res/values"

VISIBLE = re.compile(r'(?:Text|ForestTextAction)\(\s*(?:text\s*=\s*)?"', re.S)
PROSE = re.compile(r'"[A-Z][^"]{4,}"')


def field_names():
    return {line.strip()[4:line.strip().index(":")]
            for line in STRINGS.read_text(encoding="utf-8").splitlines()
            if line.strip().startswith("val ")}


def mapped():
    return dict(re.findall(r'(\w+) = (?:res\.getString|\{ [a-z]+ ->\s*res\.getString)\(R\.string\.(\w+)',
                           MAPPER.read_text(encoding="utf-8")))


def resources():
    found = {}
    for path in sorted(VALUES.glob("*.xml")):
        for match in re.finditer(r'<string name="([a-z0-9_]+)"[^>]*>(.*?)</string>',
                                 path.read_text(encoding="utf-8"), re.S):
            found[match.group(1)] = match.group(2)
    return found


class AutoLockStringsParityTest(unittest.TestCase):
    def test_every_field_is_mapped_on_android(self):
        self.assertEqual(sorted(field_names()), sorted(mapped()))

    def test_every_mapped_resource_exists(self):
        res = resources()
        self.assertEqual([], sorted("R.string.%s" % n for n in mapped().values() if n not in res))

    def test_the_plain_english_agrees_with_the_default(self):
        res = resources()
        defaults = dict(re.findall(r'val (\w+): String = "([^"]*)"',
                                   STRINGS.read_text(encoding="utf-8")))
        self.assertEqual([], sorted(f for f, n in mapped().items()
                                    if f in defaults and defaults[f] != res[n]))

    def test_the_selected_marker_is_a_one_argument_formatter(self):
        res = resources()[mapped()["selectedOption"]]
        self.assertIn("%1$s", res)
        self.assertNotIn("%", res.replace("%1$s", ""))

    def test_the_cancel_button_uses_the_generic_resource(self):
        self.assertEqual("compose_cancel", mapped()["cancel"])


class AutoLockDialogTest(unittest.TestCase):
    def test_the_prompt_has_no_visible_literal(self):
        text = DIALOG.read_text(encoding="utf-8")
        self.assertEqual([], VISIBLE.findall(text))
        self.assertEqual([], PROSE.findall(text))

    def test_every_field_is_referenced(self):
        text = DIALOG.read_text(encoding="utf-8")
        self.assertEqual([], sorted(f for f in field_names() if "strings." + f not in text))

    def test_the_selected_row_is_a_formatter_not_a_prefix(self):
        text = DIALOG.read_text(encoding="utf-8")
        self.assertIn("strings.selectedOption(label)", text)
        self.assertNotIn('"Selected: ', text)

    def test_the_host_label_is_an_override_with_the_value_behind_it(self):
        text = DIALOG.read_text(encoding="utf-8")
        self.assertIn("relockOnBackgroundLabel: String? = null", text)
        self.assertIn("relockOnBackgroundLabel ?: strings.relockOnBackground", text)
        # The checkbox's own presence is still gated by the Boolean, so null cannot mean two things.
        self.assertIn("if (relockOnBackground != null) {", text)

    def test_every_host_carries_a_value(self):
        self.assertIn("private val strings: AutoLockStrings", HOST_VIEWS.read_text(encoding="utf-8"))
        self.assertIn("strings = AndroidAutoLockStrings.of(this)", ACTIVITY.read_text(encoding="utf-8"))
        self.assertIn("strings = autoLockStrings", DESKTOP.read_text(encoding="utf-8"))
        self.assertIn("strings = autoLockStrings", IOS.read_text(encoding="utf-8"))

    def test_the_two_host_overrides_are_still_distinct(self):
        """Each platform names its own background affordance; the shared default is not a fifth copy."""
        desktop = DESKTOP.read_text(encoding="utf-8")
        ios = IOS.read_text(encoding="utf-8")
        self.assertIn('relockOnBackgroundLabel = "Lock immediately when window is minimized"', desktop)
        self.assertIn('relockOnBackgroundLabel = "Lock immediately when app enters background"', ios)

    def test_the_option_labels_are_still_shared_english(self):
        """Recorded on purpose: this is the next slice, not an oversight."""
        labels = OPTIONS.read_text(encoding="utf-8")
        self.assertIn('seconds <= 0 -> "Disabled"', labels)
        self.assertIn('"${seconds / 60} minutes"', labels)


if __name__ == "__main__":
    unittest.main()
