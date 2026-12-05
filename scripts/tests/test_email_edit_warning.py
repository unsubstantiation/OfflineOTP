"""The email editors' warning paragraph is a value, not a constant a dialog reaches for.

Five shared dialogs — edit, passwords, settings, account and the read-only details sheet — show the same
paragraph above their rows:

    Warning: You should only make edits if you know what you are doing and that it will work. No changes you
    make here will be reflected on your server, If you make a mistake in edits you may disable your ability to
    connect, there is no edit history, edits are not recoverable

It lived in `PortableInputBounds.EMAIL_EDIT_WARNING`, an English constant in `:ui-contract`, and every dialog
rendered it directly. That made it invisible to both census tables (they scan `ui-foundation` for literals) and
left a translated dialog opening with an English paragraph.

The paragraph did not move far, and that is deliberate: five copies of one sentence in five dictionaries is how
two of them start to differ. Instead each of the three values the five dialogs already take carries `warning`,
whose *default* is still the contract constant. A host with resources maps it (Android:
`compose_email_edit_warning`, one resource for all five), a host without them renders exactly what it did before,
and the dialogs only ever read `strings.warning` — the constant is the default, not a path.

What this does not prove: no Android build, no device, no rendered dialog. The paragraph is checked as text and
as resource names; its wrapping and length in a narrow dialog are unmeasured.
"""
import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
VAULT = ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault"
BOUNDS = ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/PortableInputBounds.kt"
VALUES = ROOT / "app/src/main/res/values"
APP = ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/ui"

DIALOGS = ("SharedEmailEditDialog", "SharedEmailPasswordDialog", "SharedEmailSettingsDialog",
           "SharedEmailAccountDialog", "SharedEmailDetailsDialog")
VALUES_WITH_WARNING = ("EmailDialogStrings", "SharedEmailAccountStrings", "SharedEmailDetailsStrings")
MAPPERS = ("AndroidEmailDialogStrings", "AndroidSharedEmailAccountStrings", "AndroidEmailDetailsStrings")

RESOURCE = "compose_email_edit_warning"


def constant_text():
    """The English `EMAIL_EDIT_WARNING` stands for, assembled from its concatenated literals."""
    block = re.search(r"const val EMAIL_EDIT_WARNING: String =(.*?)(?:\n\s*\n|\n\})",
                      BOUNDS.read_text(encoding="utf-8"), re.S)
    assert block, "PortableInputBounds.EMAIL_EDIT_WARNING is gone"
    return "".join(re.findall(r'"([^"]*)"', block.group(1)))


def resources():
    found = {}
    for path in sorted(VALUES.glob("*.xml")):
        for match in re.finditer(r'<string name="([a-z0-9_]+)"[^>]*>(.*?)</string>',
                                 path.read_text(encoding="utf-8"), re.S):
            found[match.group(1)] = match.group(2)
    return found


class EveryDialogReadsTheValueTest(unittest.TestCase):
    def test_no_dialog_reaches_for_the_contract_constant(self):
        offenders = sorted(name for name in DIALOGS
                           if "EMAIL_EDIT_WARNING" in (VAULT / (name + ".kt")).read_text(encoding="utf-8"))
        self.assertEqual([], offenders)

    def test_each_dialog_renders_the_warning_member(self):
        for name in DIALOGS:
            text = (VAULT / (name + ".kt")).read_text(encoding="utf-8")
            self.assertIn("strings.warning", text, name)

    def test_no_shared_file_outside_a_value_reads_the_constant(self):
        """A `*Strings.kt` default may name it; a composable may not."""
        offenders = sorted(path.name for path in VAULT.glob("*.kt")
                           if not path.name.endswith("Strings.kt")
                           and "EMAIL_EDIT_WARNING" in path.read_text(encoding="utf-8"))
        self.assertEqual([], offenders)


class TheValuesCarryItTest(unittest.TestCase):
    def test_all_three_values_declare_it_with_the_constant_as_default(self):
        for name in VALUES_WITH_WARNING:
            text = (VAULT / (name + ".kt")).read_text(encoding="utf-8")
            self.assertIn("val warning: String = PortableInputBounds.EMAIL_EDIT_WARNING", text, name)

    def test_the_three_share_one_english_sentence(self):
        """No value owns a copy of the paragraph: all three delegate to the contract."""
        for name in VALUES_WITH_WARNING:
            text = (VAULT / (name + ".kt")).read_text(encoding="utf-8")
            self.assertNotIn("Warning: You should only make edits", text, name)


class AndroidMapsItOnceTest(unittest.TestCase):
    def test_all_three_mappers_read_the_same_resource(self):
        for name in MAPPERS:
            text = (APP / (name + ".kt")).read_text(encoding="utf-8")
            self.assertIn("warning = res.getString(R.string.%s)" % RESOURCE, text, name)

    def test_the_resource_exists_and_says_the_same_english(self):
        self.assertEqual(constant_text(), resources()[RESOURCE])

    def test_the_sentence_is_not_translated_by_copying(self):
        """One name, one paragraph: a second `compose_email_*_warning` would let the two drift."""
        self.assertEqual([RESOURCE],
                         sorted(name for name in resources() if name.startswith("compose_email_edit_warn")))

    def test_the_english_still_reads_the_way_it_did(self):
        """The paragraph is unusual on purpose (capital `If`, no full stop) — a copy edit is a separate change."""
        text = constant_text()
        self.assertTrue(text.startswith("Warning: You should only make edits"))
        self.assertIn("server, If you make a mistake in edits", text)
        self.assertTrue(text.endswith("edits are not recoverable"))


if __name__ == "__main__":
    unittest.main()
