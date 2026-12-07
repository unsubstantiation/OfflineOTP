"""The shared FairEmail backup import takes its words from the host.

`EmailImportPasswordComposeView` opens `EmailImportDialog` on Android when the vault reads an encrypted
FairEmail backup, so all nine messages are translated: `compose_email_import_*` plus the generic
`compose_cancel`.

Two details the guard pins deliberately: the account count is a `%1$d` placeholder inside the sentence, and
the failure text stays **one** message even though it lists five things to check — a host cannot show three
quarters of a remedy.

What this does not prove: no Android build, no device. Nothing here renders the dialog, so a translated
count line with a plural form of another shape is a risk this file cannot measure; nor does it check that
the staged backup bytes are zeroed on the retry path, which is a host concern with its own tests.
"""
import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
VAULT = ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault"
STRINGS = VAULT / "EmailImportStrings.kt"
DIALOG = VAULT / "EmailImportDialog.kt"
MAPPER = ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/ui/AndroidEmailImportStrings.kt"
HOST_VIEWS = ROOT / "ui/src/androidMain/kotlin/com/fairuniversal/offlineotp/ui/host/ComposeDialogViews.kt"
ACTIVITY = ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/MainActivity.kt"
VALUES = ROOT / "app/src/main/res/values"

LITERAL = re.compile(r'(?:Text|ForestTextAction)\(\s*(?:text\s*=\s*)?"', re.S)


def field_names():
    names = set()
    for line in STRINGS.read_text(encoding="utf-8").splitlines():
        line = line.strip()
        if line.startswith("val ") and (": String =" in line or ": (Int) -> String" in line):
            names.add(line[4:line.index(":")])
    return names


def mapped():
    return dict(re.findall(r'(\w+) = (?:res\.getString|\{ count -> res\.getString)\(R\.string\.(\w+)',
                           MAPPER.read_text(encoding="utf-8")))


def resources():
    found = {}
    for path in sorted(VALUES.glob("*.xml")):
        for match in re.finditer(r'<string name="([a-z0-9_]+)"[^>]*>(.*?)</string>',
                                 path.read_text(encoding="utf-8"), re.S):
            found[match.group(1)] = match.group(2)
    return found


class EmailImportStringsParityTest(unittest.TestCase):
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

    def test_the_failure_stays_one_message(self):
        source = STRINGS.read_text(encoding="utf-8")
        self.assertIn("val failure: String", source)
        self.assertNotIn("val passwordFailure", source)
        self.assertIn("message = if (failed) strings.failure else null", DIALOG.read_text(encoding="utf-8"))

    def test_the_cancel_button_uses_the_generic_resource(self):
        self.assertEqual("compose_cancel", mapped()["cancel"])


class EmailImportDialogTest(unittest.TestCase):
    def test_the_prompt_has_no_visible_literal(self):
        text = DIALOG.read_text(encoding="utf-8")
        self.assertEqual([], LITERAL.findall(text))
        self.assertIn("strings.readyLine(count)", text)

    def test_every_field_is_referenced(self):
        text = DIALOG.read_text(encoding="utf-8")
        self.assertEqual([], sorted(f for f in field_names() if "strings." + f not in text))

    def test_the_prompt_takes_the_value_with_a_default(self):
        self.assertIn("strings: EmailImportStrings = EmailImportStrings())",
                      DIALOG.read_text(encoding="utf-8"))

    def test_the_host_view_and_the_activity_resolve_a_value(self):
        hosts = HOST_VIEWS.read_text(encoding="utf-8")
        self.assertIn("private val strings: EmailImportStrings", hosts)
        self.assertIn("onDismiss = onDismiss,\n                strings = strings", hosts)
        self.assertIn("strings = AndroidEmailImportStrings.of(this)", ACTIVITY.read_text(encoding="utf-8"))

    def test_no_android_source_constructs_the_value_by_hand(self):
        for path in (ROOT / "app/src/main/kotlin").rglob("*.kt"):
            if path.name == "AndroidEmailImportStrings.kt":
                continue
            self.assertNotIn("EmailImportStrings(", path.read_text(encoding="utf-8"),
                             "%s builds the wording instead of resolving it" % path)


if __name__ == "__main__":
    unittest.main()
