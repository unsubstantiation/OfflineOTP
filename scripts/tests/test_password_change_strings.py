"""The shared vault-password change takes its words from the host.

`PasswordChangeComposeView` opens it on the re-encrypt path (`requiresUnlock = false`), so all twelve
messages are translated: `compose_password_change_*` plus the generic `compose_cancel`.

Two pairs are separate fields rather than one message with a suffix, because the dialog *means* different
things in the two modes: whether the change locks the vault. The note and the submit label both change, and a
language must be able to say each its own way. The guard fails if either pair collapses.

`invalid` stays one message even though it lists four conditions: the form is refused wholesale, the remedy
is "re-enter all fields", and splitting it would put the burden of assembling a sentence on a host that has
no business building prose.

What this does not prove: no Android build, no device. Android only ever renders the `rekey` branch; the
face maps the locked branch too, but nothing exercises it from Android, and no test renders either mode.
"""
import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
VAULT = ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault"
STRINGS = VAULT / "PasswordChangeStrings.kt"
DIALOG = VAULT / "PasswordChangeDialog.kt"
MAPPER = ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/ui/AndroidPasswordChangeStrings.kt"
HOST_VIEWS = ROOT / "ui/src/androidMain/kotlin/com/fairuniversal/offlineotp/ui/host/ComposeDialogViews.kt"
ACTIVITY = ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/MainActivity.kt"
VALUES = ROOT / "app/src/main/res/values"

LITERAL = re.compile(r'(?:Text|ForestTextAction)\(\s*(?:text\s*=\s*)?"', re.S)


def field_names():
    names = set()
    for line in STRINGS.read_text(encoding="utf-8").splitlines():
        line = line.strip()
        if line.startswith("val ") and ": String =" in line:
            names.add(line[4:line.index(":")])
    return names


def mapped():
    return dict(re.findall(r'(\w+) = res\.getString\(R\.string\.(\w+)', MAPPER.read_text(encoding="utf-8")))


def resources():
    found = {}
    for path in sorted(VALUES.glob("*.xml")):
        for match in re.finditer(r'<string name="([a-z0-9_]+)"[^>]*>(.*?)</string>',
                                 path.read_text(encoding="utf-8"), re.S):
            found[match.group(1)] = match.group(2)
    return found


class PasswordChangeStringsParityTest(unittest.TestCase):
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

    def test_the_two_modes_stay_pairs(self):
        text = DIALOG.read_text(encoding="utf-8")
        for field in ("noteLocked", "noteRekey", "doneUnlock", "done", "submitLocked", "submit"):
            self.assertIn(field, field_names())
        self.assertIn("if (requiresUnlock) strings.noteLocked else strings.noteRekey", text)
        self.assertIn("if (requiresUnlock) strings.submitLocked else strings.submit", text)
        self.assertIn("if (requiresUnlock) strings.doneUnlock else strings.done", text)

    def test_the_cancel_button_uses_the_generic_resource(self):
        self.assertEqual("compose_cancel", mapped()["cancel"])


class PasswordChangeDialogTest(unittest.TestCase):
    def test_the_prompt_has_no_visible_literal(self):
        text = DIALOG.read_text(encoding="utf-8")
        self.assertEqual([], LITERAL.findall(text))
        self.assertEqual([], re.findall(r'"[A-Z][^"]{4,}"', text))

    def test_every_field_is_referenced(self):
        text = DIALOG.read_text(encoding="utf-8")
        self.assertEqual([], sorted(f for f in field_names() if "strings." + f not in text))

    def test_the_prompt_takes_the_value_with_a_default(self):
        self.assertIn("strings: PasswordChangeStrings = PasswordChangeStrings())",
                      DIALOG.read_text(encoding="utf-8"))

    def test_the_host_view_and_the_activity_resolve_a_value(self):
        hosts = HOST_VIEWS.read_text(encoding="utf-8")
        self.assertIn("private val strings: PasswordChangeStrings", hosts)
        self.assertIn("onDismiss = { if (!busy) onDismiss() },\n                strings = strings", hosts)
        self.assertIn("strings = AndroidPasswordChangeStrings.of(this)",
                      ACTIVITY.read_text(encoding="utf-8"))

    def test_no_android_source_constructs_the_value_by_hand(self):
        for path in (ROOT / "app/src/main/kotlin").rglob("*.kt"):
            if path.name == "AndroidPasswordChangeStrings.kt":
                continue
            self.assertNotIn("PasswordChangeStrings(", path.read_text(encoding="utf-8"),
                             "%s builds the wording instead of resolving it" % path)


if __name__ == "__main__":
    unittest.main()
