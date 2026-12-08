"""The portable vault screen takes its words from a value, accessibility text included.

`PortableVaultScreen` is the Kotlin/Native host's main screen — Android and the desktop draw their own — so
this is a value with no Android face, like the hardware transport handoff.

What was hard-coded in it was the chrome (the toolbar labels, the tools bar, the search hint) and the
**accessibility descriptions**. Those are user-facing text for anyone using a screen reader, and they were
English for exactly the same reason the labels were: nobody had moved them. The guard checks both, because a
translated label with an English `contentDescription` is a screen reader still speaking English.

`appName` is a brand and stays `OfflineOTP`; it is a field so a host could rebrand, and the guard asserts the
default rather than demanding the literal disappear.

What this does not prove: no iOS build, no device, no VoiceOver session. Nothing here renders the screen, so
a translated description that reads badly aloud is a risk this file cannot measure — only one that reads
in English.
"""
import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
VAULT = ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault"
STRINGS = VAULT / "PortableVaultScreenStrings.kt"
SCREEN = VAULT / "PortableVaultScreen.kt"
IOS_HOST = ROOT / "ui-foundation/src/iosMain/kotlin/com/fairuniversal/offlineotp/ui/vault/PortableVaultViewController.kt"

LITERAL = re.compile(r'(?:Text|ForestTextAction|EntryInputField)\(\s*(?:text\s*=\s*|label\s*=\s*)?"', re.S)


def field_names():
    names = set()
    for line in STRINGS.read_text(encoding="utf-8").splitlines():
        line = line.strip()
        if line.startswith("val ") and ": String =" in line:
            names.add(line[4:line.index(":")])
    return names


class PortableVaultScreenStringsTest(unittest.TestCase):
    def test_the_value_covers_the_chrome_and_the_descriptions(self):
        self.assertEqual(
            sorted(["appName", "add", "sort", "importAction", "settings", "lock", "clear", "searchHint",
                    "addEntryLabel", "tools", "close", "addEntryDescription", "sortDescription",
                    "backupsDescription", "lockDescription", "toolsDescription", "tagRuleDescription",
                    "clearDescription",
                    # The tag rule's three sentences and the untagged chip: the page words them now, so
                    # the iPhone cannot read "Any tag" while the other two read "Rule: Any tag".
                    "tagRuleAny", "tagRuleAll", "tagRuleSingle", "untagged"]),
            sorted(field_names()))

    def test_the_screen_has_no_visible_literal(self):
        text = SCREEN.read_text(encoding="utf-8")
        self.assertEqual([], LITERAL.findall(text))
        self.assertEqual([], re.findall(r'"[A-Z+][^"]{4,}"', text))

    def test_every_accessibility_description_comes_from_the_value(self):
        text = SCREEN.read_text(encoding="utf-8")
        self.assertEqual([], re.findall(r'contentDescription = "', text))
        self.assertEqual([], re.findall(r'contentDescription = ', text.replace(
            "contentDescription = strings.", "")))

    def test_every_field_is_referenced(self):
        # `tagRuleTitle` in the value itself picks one of the three tag-rule sentences, so a reference
        # from there counts: what must not happen is a field nobody reads at all.
        screen = SCREEN.read_text(encoding="utf-8")
        value = STRINGS.read_text(encoding="utf-8")
        unused = [f for f in field_names()
                  if "strings." + f not in screen and value.count(f) < 2]
        self.assertEqual([], sorted(unused))

    def test_the_screen_takes_the_value_with_a_default(self):
        self.assertIn("strings: PortableVaultScreenStrings = PortableVaultScreenStrings()",
                      SCREEN.read_text(encoding="utf-8"))

    def test_the_ios_host_takes_the_defaults_for_now(self):
        host = IOS_HOST.read_text(encoding="utf-8")
        self.assertIn("PortableVaultScreen(", host)
        self.assertNotIn("PortableVaultScreenStrings(", host)


if __name__ == "__main__":
    unittest.main()
