"""The shared FairEmail connection-details dialog takes its words from the host.

The interesting part is the secrets toggle. The old code chose between two English literals inline:

    text = if (secretsVisible) "Hide passwords" else "Show passwords"

Those are two sentences, so the value carries two members. Nothing here glues a shared prefix onto a noun.

The dialog also had a second English coupling outside the file: the iOS host decided whether secrets were
visible by comparing a host-supplied row title against the literal "Hide passwords". The common projection
now carries explicit checked metadata, independent of translated or even identical toggle labels.

What this does not prove: no Android build, no device, no Xcode, no desktop window. The warning above the rows is
`warning` in this value now — defaulting to `PortableInputBounds.EMAIL_EDIT_WARNING`, mapped to the shared
`compose_email_edit_warning` — so the paragraph moved with the chrome; `test_email_edit_warning.py` owns it.
"""
import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
VAULT = ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault"
STRINGS = VAULT / "SharedEmailDetailsStrings.kt"
DIALOG = VAULT / "SharedEmailDetailsDialog.kt"
MAPPER = ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/ui/AndroidEmailDetailsStrings.kt"
IOS = ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/SharedPortableSurface.kt"
ADAPTER = ROOT / "ui-foundation/src/jvmHostMain/kotlin/com/fairuniversal/offlineotp/ui/vault/EmailDetailsDialog.kt"
HOST_VIEWS = ROOT / "ui-foundation/src/androidMain/kotlin/com/fairuniversal/offlineotp/ui/host/ComposeDialogViews.kt"
CONTROLLER = ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/View/AndroidVaultController.kt"
DESKTOP = ROOT / "desktop-compose/src/main/kotlin/com/fairuniversal/offlineotp/desktop/compose/ComposeMain.kt"
VALUES = ROOT / "app/src/main/res/values"

VISIBLE = re.compile(r'(?:Text|ForestTextAction)\(\s*(?:text\s*=\s*)?"', re.S)
PROSE = re.compile(r'"[A-Z][^"]{4,}"')


def field_names():
    return {line.strip()[4:line.strip().index(":")]
            for line in STRINGS.read_text(encoding="utf-8").splitlines()
            if line.strip().startswith("val ")}


def mapped():
    return dict(re.findall(r'(\w+) = res\.getString\(R\.string\.(\w+)',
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


class EmailDetailsStringsParityTest(unittest.TestCase):
    def test_every_field_is_mapped_on_android(self):
        self.assertEqual(sorted(field_names()), sorted(mapped()))

    def test_every_mapped_resource_exists(self):
        res = resources()
        self.assertEqual([], sorted("R.string.%s" % n for n in mapped().values() if n not in res))

    def test_the_plain_english_agrees_with_the_default(self):
        res = resources()
        defaults = dict(re.findall(r'val (\w+): String = "([^"]*)"',
                                   STRINGS.read_text(encoding="utf-8")))
        defaults.update({field: constant_text(name) for field, name in
                         re.findall(r'val (\w+): String = PortableInputBounds\.(\w+)',
                                    STRINGS.read_text(encoding="utf-8"))})
        self.assertEqual([], sorted(f for f, n in mapped().items()
                                    if f in defaults and defaults[f] != res[n]))

    def test_show_and_hide_are_two_messages(self):
        res = resources()
        self.assertNotEqual(res[mapped()["showSecrets"]], res[mapped()["hideSecrets"]])
        self.assertNotIn(" ", mapped()["showSecrets"] + mapped()["hideSecrets"],
                         "a toggle resource name is a whole message, not a prefix")

    def test_the_close_verb_is_shared_not_copied(self):
        self.assertEqual("compose_close", mapped()["close"])
        self.assertEqual(1, sorted(resources()).count("compose_close"))


class EmailDetailsDialogTest(unittest.TestCase):
    def test_the_prompt_has_no_visible_literal(self):
        text = DIALOG.read_text(encoding="utf-8")
        self.assertEqual([], VISIBLE.findall(text))
        self.assertEqual([], PROSE.findall(text))

    def test_every_field_is_referenced(self):
        text = DIALOG.read_text(encoding="utf-8")
        self.assertEqual([], sorted(f for f in field_names() if "strings." + f not in text))

    def test_the_secrets_toggle_picks_between_two_members(self):
        text = DIALOG.read_text(encoding="utf-8")
        self.assertIn("text = if (secretsVisible) strings.hideSecrets else strings.showSecrets", text)

    def test_the_portable_toggle_uses_explicit_state_not_translated_words(self):
        ios = IOS.read_text(encoding="utf-8")
        self.assertNotIn('"Hide passwords"', ios)
        self.assertNotIn("toggleRow?.title ==", ios)
        self.assertIn("secretsVisible = toggleRow?.checked == true", ios)
        self.assertIn("EmailEditorSurfaceContent(EmailEditorSurface.Details(", ios)
        self.assertIn("strings = emailDetailsStrings", ios)

    def test_every_host_carries_a_value(self):
        self.assertIn("private val strings: SharedEmailDetailsStrings",
                      HOST_VIEWS.read_text(encoding="utf-8"))
        self.assertIn("strings = AndroidEmailDetailsStrings.of(activity)",
                      CONTROLLER.read_text(encoding="utf-8"))
        self.assertIn("strings = emailDetailsStrings", DESKTOP.read_text(encoding="utf-8"))
        self.assertIn("strings: SharedEmailDetailsStrings = SharedEmailDetailsWording.of()",
                      ADAPTER.read_text(encoding="utf-8"))

    def test_no_host_writes_the_messages_by_hand(self):
        moved = [line.split('"')[1] for line in STRINGS.read_text(encoding="utf-8").splitlines()
                 if line.strip().startswith("val ") and '"' in line]
        self.assertEqual(7, len(moved))
        # "Close" is a single common word; other screens legitimately say it. The six sentences are distinctive.
        moved = [m for m in moved if len(m) > 12]
        hosts = list((ROOT / "app/src/main/kotlin").rglob("*.kt")) + [ADAPTER, DESKTOP, IOS]
        for path in hosts:
            if path.name == "AndroidEmailDetailsStrings.kt":
                continue
            text = path.read_text(encoding="utf-8")
            for message in moved:
                self.assertNotIn(message, text, "%s still writes %r" % (path.name, message))


if __name__ == "__main__":
    unittest.main()
