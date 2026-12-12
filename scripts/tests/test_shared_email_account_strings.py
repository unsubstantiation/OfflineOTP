"""The shared email-account form takes its words from the host — all thirty-two of them.

This is the largest value in the migration: four mode switches, sixteen field labels, the artwork trio and
the buttons. Three shapes are deliberate and pinned here:

* the password labels are **pairs** (`incomingPassword` / `incomingPasswordStored`). In edit mode the field
  means "blank keeps stored", and a language that cannot append an English parenthetical to a label needs
  its own sentence;
* `encryptionLine` takes the section name, so "Incoming encryption" and "Outgoing encryption" share one
  pattern and a translator sets the word order once;
* `keepCurrent` and `automatic` stay separate — "keep the stored thumbnail" and "pick one from the issuer"
  are different choices, and the form renders each in a different mode.

The Android face **reuses seven names that already existed** (`compose_email_tags_field`,
`compose_email_artwork`, `compose_email_keep_current`, `compose_email_keep_current_artwork`,
`compose_email_choose_artwork`, `compose_email_saving`) plus the long-standing `button_save` and
`compose_cancel`, so none of them needed new work. The guard asserts those exact names so a later pass
cannot quietly "tidy" them into duplicates.

What this does not prove: no Android build, no device. The form is not rendered, so the longest label —
"Incoming authentication type (FairEmail numeric ID)" — is not measured against the dialog width in any
locale. The edit warning is `warning` here now (default: `PortableInputBounds.EMAIL_EDIT_WARNING`), mapped to the
one `compose_email_edit_warning` resource all five email editors share; `test_email_edit_warning.py` owns it.
"""
import re
import unittest
from pathlib import Path
from host_sources import read_main_activity

ROOT = Path(__file__).resolve().parents[2]
VAULT = ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault"
STRINGS = VAULT / "SharedEmailAccountStrings.kt"
DIALOG = VAULT / "SharedEmailAccountDialog.kt"
ADAPTER = ROOT / "ui/src/jvmHostMain/kotlin/com/fairuniversal/offlineotp/ui/vault/EmailEntryDialog.kt"
MAPPER = ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/ui/AndroidSharedEmailAccountStrings.kt"
HOST_VIEW = ROOT / "ui/src/androidMain/kotlin/com/fairuniversal/offlineotp/ui/vault/VaultComposeView.kt"
ACTIVITY = read_main_activity()
VALUES = ROOT / "app/src/main/res/values"

LITERAL = re.compile(r'(?:Text|ForestTextAction)\(\s*(?:text\s*=\s*)?"', re.S)
REUSED = (
    "compose_email_tags_field", "compose_email_artwork", "compose_email_keep_current",
    "compose_email_keep_current_artwork", "compose_email_choose_artwork", "compose_email_saving",
    "button_save", "compose_cancel",
)


def field_names():
    names = set()
    for line in STRINGS.read_text(encoding="utf-8").splitlines():
        line = line.strip()
        if line.startswith("val "):
            names.add(line[4:line.index(":")])
    return names


def mapped():
    # `choiceLine` is a two-argument formatter, so the lambda head is matched loosely rather than as one word.
    return dict(re.findall(r'(\w+) = (?:res\.getString|\{ [a-z][^}]*?->\s*res\.getString)\(R\.string\.(\w+)',
                           MAPPER.read_text(encoding="utf-8")))


BOUNDS = ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/PortableInputBounds.kt"


def constant_text(name):
    """The English a `= PortableInputBounds.NAME` default stands for, read from the contract."""
    block = re.search(r"const val %s: String =(.*?)(?:\n\s*\n|\n\})" % name,
                      BOUNDS.read_text(encoding="utf-8"), re.S)
    assert block, name
    return "".join(re.findall(r'"([^"]*)"', block.group(1)))


def resources():
    found = {}
    for path in sorted(VALUES.glob("*.xml")):
        for match in re.finditer(r'<string name="([a-z0-9_]+)"[^>]*>(.*?)</string>',
                                 path.read_text(encoding="utf-8"), re.S):
            found[match.group(1)] = match.group(2)
    return found


class SharedEmailAccountStringsParityTest(unittest.TestCase):
    def test_every_field_is_mapped_on_android(self):
        self.assertEqual(sorted(field_names()), sorted(mapped()))

    def test_every_mapped_resource_exists(self):
        res = resources()
        self.assertEqual([], sorted("R.string.%s" % n for n in mapped().values() if n not in res))

    def test_the_plain_english_agrees_with_the_default(self):
        res = resources()
        text = STRINGS.read_text(encoding="utf-8")
        defaults = dict(re.findall(r'val (\w+): String = "([^"]*)"', text))
        defaults.update({field: constant_text(name) for field, name in
                         re.findall(r'val (\w+): String = PortableInputBounds\.(\w+)', text)})
        self.assertEqual([], sorted(f for f, n in mapped().items()
                                    if f in defaults and defaults[f] != res[n]))

    def test_the_existing_names_are_reused_not_duplicated(self):
        res = resources()
        used = set(mapped().values())
        for name in REUSED:
            self.assertIn(name, used)
            self.assertIn(name, res)
        self.assertNotIn("compose_email_account_save", res)
        self.assertNotIn("compose_email_account_tags", res)

    def test_the_password_labels_are_pairs(self):
        names = field_names()
        for pair in (("incomingPassword", "incomingPasswordStored"),
                     ("outgoingPassword", "outgoingPasswordStored")):
            for field in pair:
                self.assertIn(field, names)
        text = DIALOG.read_text(encoding="utf-8")
        self.assertIn("if (editing) strings.incomingPasswordStored else strings.incomingPassword", text)
        self.assertIn("if (editing) strings.outgoingPasswordStored else strings.outgoingPassword", text)
        self.assertNotIn("passHint", text)

    def test_the_encryption_line_is_one_pattern(self):
        self.assertIn("encryptionLine = { section -> res.getString(R.string.compose_email_account_encryption, section) }",
                      MAPPER.read_text(encoding="utf-8"))
        self.assertIn("%1$s", resources()[mapped()["encryptionLine"]])


class SharedEmailAccountDialogTest(unittest.TestCase):
    def test_the_form_has_no_visible_literal(self):
        text = DIALOG.read_text(encoding="utf-8")
        self.assertEqual([], LITERAL.findall(text))
        self.assertEqual([], re.findall(r'"[A-Z][^"]{4,}"', text))

    def test_every_field_is_referenced(self):
        text = DIALOG.read_text(encoding="utf-8")
        self.assertEqual([], sorted(f for f in field_names() if "strings." + f not in text))

    def test_the_value_travels_from_the_activity_to_the_form(self):
        self.assertIn("strings: SharedEmailAccountStrings = SharedEmailAccountStrings()",
                      DIALOG.read_text(encoding="utf-8"))
        self.assertIn("strings: SharedEmailAccountStrings = SharedEmailAccountStrings()",
                      ADAPTER.read_text(encoding="utf-8"))
        self.assertIn("strings = strings", ADAPTER.read_text(encoding="utf-8"))
        host = HOST_VIEW.read_text(encoding="utf-8")
        self.assertIn("private val emailAccountStrings: SharedEmailAccountStrings", host)
        self.assertIn("strings = emailAccountStrings", host)
        self.assertIn("emailAccountStrings = AndroidSharedEmailAccountStrings.of(this)",
                      ACTIVITY)

    def test_the_adapter_picker_label_is_not_english(self):
        self.assertIn("pickerStrings = pickerStrings", ADAPTER.read_text(encoding="utf-8"))
        owner = (ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/EntryEditorSurface.kt").read_text()
        self.assertIn("else if (this is Email) strings.automatic", owner)
        self.assertNotIn('unchangedLabel = "Automatic from issuer"', ADAPTER.read_text(encoding="utf-8"))


if __name__ == "__main__":
    unittest.main()
