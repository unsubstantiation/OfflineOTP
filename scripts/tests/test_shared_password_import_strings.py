"""The shared browser/password-file import takes its words from the host.

`PasswordImportComposeView` opens it from the vault, so all thirteen messages are translated:
`compose_password_import_*` plus the generic `compose_cancel`.

The point of this slice is the two modes. They are **four** names, not two nouns plus an English
"Selected: " prefix — a language that marks selection with a suffix, a case change or a different word
order cannot express that with a glued-on prefix, and gluing one on is exactly the failure this migration
exists to prevent. The guard fails if the quadruple collapses.

What this does not prove: no Android build, no device. Nothing here renders the dialog, and nothing checks
that the archive mode's explanation matches what the host actually stores — that is
`PasswordImport.prepare`'s contract, not this value's.
"""
import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
VAULT = ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault"
STRINGS = VAULT / "SharedPasswordImportStrings.kt"
DIALOG = VAULT / "SharedPasswordImportDialog.kt"
ADAPTER = ROOT / "ui/src/jvmHostMain/kotlin/com/fairuniversal/offlineotp/ui/vault/PasswordImportDialog.kt"
MAPPER = ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/ui/AndroidSharedPasswordImportStrings.kt"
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


class SharedPasswordImportStringsParityTest(unittest.TestCase):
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

    def test_the_two_modes_stay_four_names(self):
        names = field_names()
        for field in ("individual", "individualSelected", "archive", "archiveSelected"):
            self.assertIn(field, names)
        text = DIALOG.read_text(encoding="utf-8")
        self.assertIn("strings.individualSelected else strings.individual", text)
        self.assertIn("strings.archiveSelected else strings.archive", text)

    def test_no_prefix_is_glued_on_in_code(self):
        for path in (STRINGS, DIALOG, MAPPER):
            self.assertNotIn('"Selected: " +', path.read_text(encoding="utf-8"))

    def test_the_cancel_button_uses_the_generic_resource(self):
        self.assertEqual("compose_cancel", mapped()["cancel"])


class SharedPasswordImportDialogTest(unittest.TestCase):
    def test_the_prompt_has_no_visible_literal(self):
        text = DIALOG.read_text(encoding="utf-8")
        self.assertEqual([], LITERAL.findall(text))
        self.assertEqual([], re.findall(r'"[A-Z][^"]{4,}"', text))

    def test_every_field_is_referenced(self):
        text = DIALOG.read_text(encoding="utf-8")
        self.assertEqual([], sorted(f for f in field_names() if "strings." + f not in text))

    def test_the_value_travels_from_the_activity_to_the_dialog(self):
        self.assertIn("strings: SharedPasswordImportStrings = SharedPasswordImportStrings()",
                      DIALOG.read_text(encoding="utf-8"))
        self.assertIn("strings: SharedPasswordImportStrings = SharedPasswordImportStrings()",
                      ADAPTER.read_text(encoding="utf-8"))
        self.assertIn("strings = strings", ADAPTER.read_text(encoding="utf-8"))
        self.assertIn("private val strings: SharedPasswordImportStrings",
                      HOST_VIEWS.read_text(encoding="utf-8"))
        self.assertIn("strings = AndroidSharedPasswordImportStrings.of(this)",
                      ACTIVITY.read_text(encoding="utf-8"))

    def test_no_android_source_constructs_the_value_by_hand(self):
        for path in (ROOT / "app/src/main/kotlin").rglob("*.kt"):
            if path.name == "AndroidSharedPasswordImportStrings.kt":
                continue
            self.assertNotIn("SharedPasswordImportStrings(", path.read_text(encoding="utf-8"),
                             "%s builds the wording instead of resolving it" % path)


if __name__ == "__main__":
    unittest.main()
