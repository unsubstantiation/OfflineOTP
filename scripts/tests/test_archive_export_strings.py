"""The shared archive-export chooser takes its words from the host.

`MainActivity` opens it from two places in the vault, so all five messages are translated:
`compose_archive_export_*` plus the generic `compose_cancel`.

The archive line is a **formatter with two placeholders** — a positional number and the stored label — so a
translation can order them freely and choose its own separator. The old code concatenated
`"Archive ${index + 1}: $label"`, which fixed both the order and the colon in English.

What this does not prove: no Android build, no device. The label half is user data and may be long or RTL;
nothing here renders a long archive name next to its number, and the caveat paragraph is the longest text in
the dialog and is not measured against the dialog height.
"""
import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
VAULT = ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault"
STRINGS = VAULT / "ArchiveExportStrings.kt"
DIALOG = VAULT / "ArchiveExportDialog.kt"
MAPPER = ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/ui/AndroidArchiveExportStrings.kt"
HOST_VIEWS = ROOT / "ui/src/androidMain/kotlin/com/fairuniversal/offlineotp/ui/host/ComposeDialogViews.kt"
ACTIVITY = ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/MainActivity.kt"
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


class ArchiveExportStringsParityTest(unittest.TestCase):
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

    def test_the_archive_line_is_a_two_argument_formatter(self):
        res = resources()[mapped()["archiveLine"]]
        self.assertIn("%1$d", res)
        self.assertIn("%2$s", res)
        self.assertIn("strings.archiveLine(index + 1, label)", DIALOG.read_text(encoding="utf-8"))

    def test_the_cancel_button_uses_the_generic_resource(self):
        self.assertEqual("compose_cancel", mapped()["cancel"])


class ArchiveExportDialogTest(unittest.TestCase):
    def test_the_prompt_has_no_visible_literal(self):
        text = DIALOG.read_text(encoding="utf-8")
        self.assertEqual([], LITERAL.findall(text))
        self.assertEqual([], re.findall(r'"[A-Z][^"]{4,}"', text))

    def test_every_field_is_referenced(self):
        text = DIALOG.read_text(encoding="utf-8")
        self.assertEqual([], sorted(f for f in field_names() if "strings." + f not in text))

    def test_the_prompt_takes_the_value_with_a_default(self):
        self.assertIn("strings: ArchiveExportStrings = ArchiveExportStrings())",
                      DIALOG.read_text(encoding="utf-8"))

    def test_both_activity_openers_and_the_host_view_carry_a_value(self):
        hosts = HOST_VIEWS.read_text(encoding="utf-8")
        self.assertIn("private val strings: ArchiveExportStrings", hosts)
        self.assertIn("onDismiss = onDismiss,\n                strings = strings", hosts)
        activity = ACTIVITY.read_text(encoding="utf-8")
        self.assertEqual(2, activity.count("strings = AndroidArchiveExportStrings.of(this)"))

    def test_no_android_source_constructs_the_value_by_hand(self):
        for path in (ROOT / "app/src/main/kotlin").rglob("*.kt"):
            if path.name == "AndroidArchiveExportStrings.kt":
                continue
            self.assertNotIn("ArchiveExportStrings(", path.read_text(encoding="utf-8"),
                             "%s builds the wording instead of resolving it" % path)


if __name__ == "__main__":
    unittest.main()
