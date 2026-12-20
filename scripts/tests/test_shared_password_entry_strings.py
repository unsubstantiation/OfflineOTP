"""The shared password/archive entry form takes its words from the host.

`SharedPasswordEntryDialog` is the largest shared form: one composable serving add, password edit and
archive edit, with thirty-odd messages including two "blank keeps the stored value" notes that exist
only because a stored password is never preloaded. All of it was English in `:ui-foundation`.

Android does not render this form — it has its own entry screens — so the value has no Android face
today: `PasswordEntryDialog` (the JVM host seam the desktop uses) and the Kotlin/Native host pass
nothing and render the defaults. These guards keep that state honest and the literals out:

* the dialog contains no visible literal and references every field of the value, so a message cannot
  be added and quietly stay English;
* the value defaults to the English text and is a `data class`, so a host can copy it;
* the two formatters take the stored column name / byte count and the artwork summary as parameters,
  because those are data and the prefix or parenthetical is the part a translation moves;
* no Android source constructs the value by hand — when a face arrives it must resolve resources, not
  embed English.

What this does not prove: no Android build, no desktop window, no iPhone. Nothing here shows the form
fits on a small screen in a language that runs longer than English; that needs a device.
"""
import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
VAULT = ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault"
STRINGS = VAULT / "SharedPasswordEntryStrings.kt"
DIALOG = VAULT / "SharedPasswordEntryDialog.kt"
HOST_SEAM = ROOT / "ui-foundation/src/jvmHostMain/kotlin/com/fairuniversal/offlineotp/ui/vault/PasswordEntryDialog.kt"

LITERAL = re.compile(r'(?:Text|ForestTextAction)\(\s*(?:text\s*=\s*)?"', re.S)


def fields():
    return set(re.findall(r'val (\w+): (?:String|\(\w+\) -> String)', STRINGS.read_text(encoding="utf-8")))


class SharedPasswordEntryStringsTest(unittest.TestCase):
    def test_the_value_covers_the_form(self):
        self.assertGreaterEqual(len(fields()), 30)

    def test_the_value_still_defaults_to_the_english_text(self):
        source = STRINGS.read_text(encoding="utf-8")
        self.assertIn("data class SharedPasswordEntryStrings(", source)
        self.assertIn('val addTitle: String = "Add password"', source)
        self.assertIn('val editArchiveTitle: String = "Edit password archive"', source)

    def test_the_formatters_take_their_data_as_a_parameter(self):
        source = STRINGS.read_text(encoding="utf-8")
        self.assertIn("val archiveSize: (Int) -> String", source)
        self.assertIn("val secretFieldLabel: (String) -> String", source)
        self.assertIn("val artworkLine: (String) -> String", source)

    def test_the_dialog_has_no_visible_literal(self):
        text = DIALOG.read_text(encoding="utf-8")
        self.assertEqual([], LITERAL.findall(text))
        self.assertIn("strings.addTitle", text)
        self.assertIn("strings.archiveSize(input.archiveSizeBytes)", text)
        self.assertIn("strings.secretFieldLabel(field.name)", text)
        self.assertIn("strings.artworkLine(artworkSummary)", text)

    def test_every_field_is_referenced(self):
        text = DIALOG.read_text(encoding="utf-8")
        missing = sorted(field for field in fields() if "strings." + field not in text)
        self.assertEqual([], missing, "unused style fields: %s" % missing)

    def test_the_form_takes_the_value_with_a_default(self):
        self.assertIn("strings: SharedPasswordEntryStrings = SharedPasswordEntryStrings()",
                      DIALOG.read_text(encoding="utf-8"))

    def test_no_android_source_constructs_the_value_by_hand(self):
        for path in (ROOT / "app/src/main/kotlin").rglob("*.kt"):
            self.assertNotIn("SharedPasswordEntryStrings(", path.read_text(encoding="utf-8"),
                             "%s builds the wording instead of resolving it" % path)

    def test_the_host_seam_still_passes_nothing(self):
        # The desktop has no resource bundle; if this seam ever needs a value it must come from
        # resources, and this test is the reminder to add the face at the same time.
        # The seam may now pass a *picker* value (the artwork picker is a separate shared component);
        # what it still must not do is build or pass wording for the password form itself.
        seam = HOST_SEAM.read_text(encoding="utf-8")
        self.assertIn("pickerStrings = pickerStrings", seam)
        self.assertNotIn("strings = SharedPasswordEntryStrings", seam)
        self.assertNotIn("SharedPasswordEntryStrings(", seam)


if __name__ == "__main__":
    unittest.main()
