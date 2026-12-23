"""The shared preferences import confirmation takes its words from the host.

`PreferencesImportFlowComposeView` opens it from the settings screen, so its chrome is translated:
`compose_preferences_import_*` plus the generic `compose_cancel`.

Three splits this guard keeps deliberate:

* the platform name is an **argument** to two formatters, not part of the sentence. A preferences file is
  addressed to one client and only the host knows which — "Android", "iOS", "desktop";
* the apply detail stays **the host's** when it has one. Android resolves its own translated
  `preferences_import_question_detail`; the value's copy is only the fallback, and iOS carries different
  settings (no card layout) so its own wording is correct there;
* `failureText` still overrides, for a host that can name the problem safely.

What this does not prove: no Android build, no device. The two-placeholder count line (`%1$d`/`%2$d`) is
checked as a resource, not rendered, and nothing here says a translation keeps both numbers in a sensible
order.
"""
import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
VAULT = ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault"
STRINGS = VAULT / "PreferencesImportStrings.kt"
DIALOG = VAULT / "PreferencesImportDialog.kt"
MAPPER = ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/ui/AndroidPreferencesImportStrings.kt"
HOST_VIEWS = ROOT / "ui-foundation/src/androidMain/kotlin/com/fairuniversal/offlineotp/ui/host/ComposeDialogViews.kt"
ACTIVITY = ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/SettingsActivity.kt"
VALUES = ROOT / "app/src/main/res/values"

LITERAL = re.compile(r'(?:Text|ForestTextAction)\(\s*(?:text\s*=\s*)?"', re.S)


def field_names():
    names = set()
    for line in STRINGS.read_text(encoding="utf-8").splitlines():
        line = line.strip()
        if line.startswith("val "):
            names.add(line[4:line.index(":")])
    return names


def mapped():
    return dict(re.findall(r'(\w+) = (?:res\.getString|\{ [a-z, ]+ ->\s*res\.getString)\(R\.string\.(\w+)',
                           MAPPER.read_text(encoding="utf-8")))


def resources():
    found = {}
    for path in sorted(VALUES.glob("*.xml")):
        for match in re.finditer(r'<string name="([a-z0-9_]+)"[^>]*>(.*?)</string>',
                                 path.read_text(encoding="utf-8"), re.S):
            found[match.group(1)] = match.group(2)
    return found


class PreferencesImportStringsParityTest(unittest.TestCase):
    def test_every_field_is_mapped_on_android(self):
        self.assertEqual(sorted(field_names()), sorted(mapped()))

    def test_every_mapped_resource_exists(self):
        res = resources()
        self.assertEqual([], sorted("R.string.%s" % n for n in mapped().values() if n not in res))

    def test_the_platform_is_a_placeholder_not_a_word(self):
        res = resources()
        self.assertIn("%1$s", res[mapped()["onlyLine"]])
        self.assertIn("%1$s", res[mapped()["failureLine"]])

    def test_the_count_line_carries_both_numbers(self):
        res = resources()[mapped()["readyLine"]]
        self.assertIn("%1$d", res)
        self.assertIn("%2$d", res)

    def test_the_cancel_button_uses_the_generic_resource(self):
        self.assertEqual("compose_cancel", mapped()["cancel"])

    def test_the_apostrophe_is_escaped_for_aapt(self):
        self.assertIn(chr(92) + "'s", resources()[mapped()["failureLine"]])


class PreferencesImportDialogTest(unittest.TestCase):
    def test_the_prompt_has_no_visible_literal(self):
        text = DIALOG.read_text(encoding="utf-8")
        self.assertEqual([], LITERAL.findall(text))
        self.assertEqual([], re.findall(r'"[A-Z][^"]{4,}"', text))

    def test_every_field_is_referenced(self):
        text = DIALOG.read_text(encoding="utf-8")
        self.assertEqual([], sorted(f for f in field_names() if "strings." + f not in text))

    def test_the_host_overrides_still_win(self):
        text = DIALOG.read_text(encoding="utf-8")
        self.assertIn("Text(text = applyDetail ?: strings.applyDetail)", text)
        self.assertIn("message = if (failed) failureText ?: strings.failureLine(platformName) else retryError", text)

    def test_the_prompt_takes_the_value_with_a_default(self):
        self.assertIn("strings: PreferencesImportStrings = PreferencesImportWording.of()",
                      DIALOG.read_text(encoding="utf-8"))

    def test_the_host_view_and_the_activity_resolve_a_value(self):
        hosts = HOST_VIEWS.read_text(encoding="utf-8")
        self.assertIn("private val strings: com.fairuniversal.offlineotp.ui.vault.PreferencesImportStrings", hosts)
        self.assertIn("PreferencesImportFlowContent(flow, detail, strings, onApplied, onDismiss)", hosts)
        # The direct wrapper that used to forward the same value was superseded by the flow host
        # above and deleted when nothing mounted it (chunk C7 census).
        self.assertNotIn("class PreferencesImportComposeView(", hosts)
        self.assertIn("strings = AndroidPreferencesImportStrings.of(this)",
                      ACTIVITY.read_text(encoding="utf-8"))

    def test_no_android_source_constructs_the_value_by_hand(self):
        for path in (ROOT / "app/src/main/kotlin").rglob("*.kt"):
            if path.name == "AndroidPreferencesImportStrings.kt":
                continue
            self.assertNotIn("PreferencesImportStrings(", path.read_text(encoding="utf-8"),
                             "%s builds the wording instead of resolving it" % path)


if __name__ == "__main__":
    unittest.main()
