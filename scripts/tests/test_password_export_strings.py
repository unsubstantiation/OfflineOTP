"""The shared browser-password CSV chooser takes its words from the host.

Six messages, and two of them are formatters: the excluded line carries two counts and the group row carries a
position, a browser name and a record count. The old code interpolated all of that into English sentences in
Kotlin, fixing the order and the separators.

What this does not prove: no Android build, no device, no desktop window. Nothing renders the long note at a
real dialog height, and the Kotlin/Native host still builds its `pwGroup:` row titles in Swift, so the iOS rows
remain English even though the dialog chrome around them is translated.
"""
import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
VAULT = ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault"
STRINGS = VAULT / "PasswordExportStrings.kt"
DIALOG = VAULT / "PasswordExportDialog.kt"
MAPPER = ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/ui/AndroidPasswordExportStrings.kt"
HOST_VIEWS = ROOT / "ui/src/androidMain/kotlin/com/fairuniversal/offlineotp/ui/host/ComposeDialogViews.kt"
ACTIVITY = ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/MainActivity.kt"
DESKTOP = ROOT / "desktop-compose/src/main/kotlin/com/fairuniversal/offlineotp/desktop/compose/ComposeMain.kt"
VALUES = ROOT / "app/src/main/res/values"

VISIBLE = re.compile(r'(?:Text|ForestTextAction)\(\s*(?:text\s*=\s*)?"', re.S)


def field_names():
    return {line.strip()[4:line.strip().index(":")]
            for line in STRINGS.read_text(encoding="utf-8").splitlines()
            if line.strip().startswith("val ")}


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


class PasswordExportStringsParityTest(unittest.TestCase):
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

    def test_the_excluded_line_is_a_two_argument_formatter(self):
        res = resources()[mapped()["excludedLine"]]
        self.assertIn("%1$d", res)
        self.assertIn("%2$d", res)
        self.assertIn("strings.excludedLine(foreign, archives)", DIALOG.read_text(encoding="utf-8"))

    def test_the_group_label_is_a_three_argument_formatter(self):
        res = resources()[mapped()["groupLabel"]]
        for placeholder in ("%1$d", "%2$s", "%3$d"):
            self.assertIn(placeholder, res)
        activity = " ".join(ACTIVITY.read_text(encoding="utf-8").split())
        self.assertIn("groupLabel( index + 1, PasswordCsvExport.browserName(group.key.first), "
                      "group.value.size )", activity)
        self.assertIn("groupLabel(index + 1, PasswordCsvExport.browserName(group.dialect), group.count)",
                      DESKTOP.read_text(encoding="utf-8"))

    def test_the_cancel_button_uses_the_generic_resource(self):
        self.assertEqual("compose_cancel", mapped()["cancel"])


class PasswordExportDialogTest(unittest.TestCase):
    def test_the_prompt_has_no_visible_literal(self):
        text = DIALOG.read_text(encoding="utf-8")
        self.assertEqual([], VISIBLE.findall(text))
        self.assertEqual([], re.findall(r'"[A-Z][^"]{4,}"', text))

    def test_every_field_reaches_a_screen(self):
        """`groupLabel` is the exception: the rows arrive pre-formatted, so the hosts fill it."""
        text = DIALOG.read_text(encoding="utf-8")
        hosts = ACTIVITY.read_text(encoding="utf-8") + DESKTOP.read_text(encoding="utf-8")
        self.assertEqual([], sorted(f for f in field_names()
                                    if "strings." + f not in text and f + "(" not in hosts))

    def test_no_host_builds_the_sentences_by_hand(self):
        for path in (ROOT / "app/src/main/kotlin").rglob("*.kt"):
            if path.name == "AndroidPasswordExportStrings.kt":
                continue
            text = path.read_text(encoding="utf-8")
            self.assertNotIn("PasswordExportStrings(", text, "%s builds the wording" % path)
            self.assertNotIn("non-browser password records", text, path)
            self.assertNotIn(" records\"" , text, path)

    def test_both_hosts_and_the_android_view_carry_a_value(self):
        self.assertIn("private val strings: PasswordExportStrings",
                      HOST_VIEWS.read_text(encoding="utf-8"))
        activity = ACTIVITY.read_text(encoding="utf-8")
        self.assertIn("val chooserStrings = AndroidPasswordExportStrings.of(this)", activity)
        self.assertIn("strings = chooserStrings,", activity)
        desktop = DESKTOP.read_text(encoding="utf-8")
        self.assertIn("strings = passwordExportStrings", desktop)

    def test_the_no_group_message_is_separate_from_the_excluded_line(self):
        text = DIALOG.read_text(encoding="utf-8")
        self.assertIn("if (groups.isEmpty()) Text(text = strings.empty)", text)


if __name__ == "__main__":
    unittest.main()
