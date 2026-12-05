"""The shared choice button stopped deciding what its line looks like.

`EmailChoiceField` is the compact selector both email editors use for protocol, encryption and the yes/no
fields. It built its own text in two places:

    Text("$label: ${options.firstOrNull { it.first == value }?.second ?: "Unknown ($value)"}")

The colon and its position are a language decision — some locales use a full-width colon, some put a space
before it, some would rather use a dash — and "Unknown (…)" is a sentence, not a symbol. Both are now parameters
with English defaults, and the three dialogs' call sites pass them from the value they already hold.

The third encryption choice was the other user-visible word in this file: `"None (unencrypted)"` sat in
`EMAIL_ENCRYPTION_OPTIONS`, a list no census table counts. IMAP, POP3, SSL and STARTTLS are protocol names and
stay as they are; the sentence moved to `noneUnencrypted` and the list is built by `emailEncryptionOptions`.

What this does not prove: no Android build, no device, no rendered dropdown. The line is checked as text and as
resource names; whether a full-width colon fits beside a long protocol label is unmeasured.
"""
import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
VAULT = ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault"
FIELD = VAULT / "EmailChoiceField.kt"
EDIT_DIALOG = VAULT / "SharedEmailEditDialog.kt"
ACCOUNT_DIALOG = VAULT / "SharedEmailAccountDialog.kt"
VALUES_WITH_CHOICE = ("EmailDialogStrings", "SharedEmailAccountStrings")
MAPPERS = ("AndroidEmailDialogStrings", "AndroidSharedEmailAccountStrings")
APP = ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/ui"
RESOURCES = ROOT / "app/src/main/res/values"

VISIBLE = re.compile(r'Text\(\s*(?:text\s*=\s*)?"', re.S)
MEMBERS = {
    "choiceLine": "compose_email_choice_line",
    "unknownChoice": "compose_email_unknown_choice",
    "noneUnencrypted": "compose_email_none_unencrypted",
}


def code_text():
    """The file without its comments: the KDoc quotes the strings this guard is about."""
    return re.sub(r"/\*.*?\*/", "", FIELD.read_text(encoding="utf-8"), flags=re.S)


def resources():
    found = {}
    for path in sorted(RESOURCES.glob("*.xml")):
        for match in re.finditer(r'<string name="([a-z0-9_]+)"[^>]*>(.*?)</string>',
                                 path.read_text(encoding="utf-8"), re.S):
            found[match.group(1)] = match.group(2)
    return found


class TheFieldHoldsNoWordsTest(unittest.TestCase):
    def test_no_visible_literal_and_no_label_value_line(self):
        text = code_text()
        self.assertEqual([], VISIBLE.findall(text))
        self.assertNotIn('"$label: ', text)
        self.assertNotIn('"Unknown ($value)"', text)
        # The English that survives is the parameter default, which is the seam a host replaces.
        self.assertEqual(1, text.count('"Unknown ($raw)"'))

    def test_the_line_and_the_fallback_are_parameters(self):
        text = FIELD.read_text(encoding="utf-8")
        self.assertIn("line: (String, String) -> String = { prefix, shown -> \"$prefix: $shown\" }", text)
        self.assertIn("unknown: (String) -> String = { raw -> \"Unknown ($raw)\" }", text)
        self.assertIn("Text(line(label, options.firstOrNull { it.first == value }?.second ?: unknown(value)))", text)

    def test_the_option_travels_last_so_callers_can_use_a_trailing_lambda(self):
        """`onChange` must stay the final parameter; a value after it would break every call site."""
        signature = FIELD.read_text(encoding="utf-8").split("fun EmailChoiceField(", 1)[1].split(") {", 1)[0]
        self.assertLess(signature.index("line:"), signature.index("onChange:"))
        self.assertLess(signature.index("unknown:"), signature.index("onChange:"))

    def test_only_the_sentence_moved_out_of_the_option_list(self):
        text = code_text()
        self.assertIn("listOf(\"0\" to \"SSL\", \"1\" to \"STARTTLS\", \"2\" to noneLabel)", text)
        self.assertNotIn("None (unencrypted)", text)
        # Protocol names are not words: a translator must not be asked for them.
        self.assertIn('listOf("0" to "IMAP", "1" to "POP3")', text)


class TheValuesCarryThemTest(unittest.TestCase):
    def test_both_values_declare_all_three(self):
        for name in VALUES_WITH_CHOICE:
            text = (VAULT / (name + ".kt")).read_text(encoding="utf-8")
            for member in MEMBERS:
                self.assertIn("val " + member, text, name)

    def test_the_defaults_are_still_english(self):
        for name in VALUES_WITH_CHOICE:
            text = (VAULT / (name + ".kt")).read_text(encoding="utf-8")
            self.assertIn('val noneUnencrypted: String = "None (unencrypted)"', text, name)

    def test_both_dialogs_pass_them(self):
        edit = EDIT_DIALOG.read_text(encoding="utf-8")
        account = ACCOUNT_DIALOG.read_text(encoding="utf-8")
        for text, name in ((edit, "edit"), (account, "account")):
            self.assertIn("strings.choiceLine", text, name)
            self.assertIn("strings.unknownChoice", text, name)
            self.assertIn("emailEncryptionOptions(strings.noneUnencrypted)", text, name)
        self.assertNotIn("EMAIL_ENCRYPTION_OPTIONS", edit)
        self.assertNotIn("EMAIL_ENCRYPTION_OPTIONS", account)


class AndroidMapsThemTest(unittest.TestCase):
    def test_both_mappers_read_the_three_names(self):
        for name in MAPPERS:
            text = (APP / (name + ".kt")).read_text(encoding="utf-8")
            for member, resource in MEMBERS.items():
                self.assertIn("%s = " % member, text, name)
                self.assertIn("R.string.%s" % resource, text, (name, member))

    def test_the_line_keeps_both_placeholders_in_order(self):
        catalogue = resources()
        self.assertEqual("%1$s: %2$s", catalogue["compose_email_choice_line"])
        self.assertEqual("Unknown (%1$s)", catalogue["compose_email_unknown_choice"])
        self.assertEqual("None (unencrypted)", catalogue["compose_email_none_unencrypted"])

    def test_the_english_agrees_with_the_defaults(self):
        catalogue = resources()
        self.assertIn("Unknown (%1$s)", catalogue["compose_email_unknown_choice"])
        self.assertIn("None (unencrypted)", catalogue["compose_email_none_unencrypted"])


if __name__ == "__main__":
    unittest.main()
