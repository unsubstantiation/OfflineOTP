"""Every settings row only the phone states, with the measured reason another build does not.

`VaultSurfaceCatalogue` declares two dozen SETTINGS rows for `SurfaceHost.ANDROID` alone. The first
reading of that was "the desktop and the iPhone lack these features"; `docs/settings-feature-parity-2026-11-20.md`
measures it instead and finds that most of them are capabilities another build draws inside a shared
dialog (card display, the tag filter's rule, automatic backup), while the rest are Android surfaces no
other build can have.

This guard keeps that table honest in both directions: every Android-only SETTINGS row is in it, the
table states no row the inventory does not, every verdict is one of the four the document defines, and
every file, line and anchor the table cites still supports the claim — each citation names the
identifier the cited line must contain, and a citation that rots fails here rather than reading as
evidence. A row added to the catalogue without a stated reason fails too.

These checks read text; they do not run Android, iOS or desktop.
"""
import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
CATALOGUE = ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/VaultSurfaceCatalogue.kt"
PARITY = ROOT / "docs/settings-feature-parity-2026-11-20.md"

ROW = re.compile(r'row\("([^"]+)",\s*SurfacePage\.(\w+),\s*([A-Z_]+),\s*(.+?)\)\s*,?$', re.M)
TABLE = re.compile(r"^\|\s*`([a-zA-Z0-9]+)`\s*\|\s*`([a-z-]+)`\s*\|(.*)\|\s*$", re.M)
# A citation names the file, the line and the identifier that line must contain
# (`Path.kt:123#Identifier`). The anchor is what makes a rotted citation fail: a line number that
# still points at *a* line is not evidence that the line still supports the claim.
CITATION = re.compile(r"`([^`\s]+\.(?:kt|swift|java)):(\d+)#([A-Za-z_][A-Za-z0-9_]*)`")

VERDICTS = {
    "presented-elsewhere",   # another build has the setting, in a shared dialog rather than a row
    "same-feature-two-keys", # one feature the inventory states under two keys
    "platform-surface",      # a platform capability no other build can have
    "needs-decision",        # the setting exists on both sides, the flows are not the same thing
}

NAVIGATION = {"SETTINGS", "BACKUPS"}


def android_only_settings_keys():
    """The catalogue's SETTINGS rows that only the phone draws, in inventory order."""
    text = CATALOGUE.read_text(encoding="utf-8")
    keys = []
    for match in ROW.finditer(text):
        key, page, _, hosts = match.groups()
        if page != "SETTINGS" or key in NAVIGATION:
            continue
        named = set(re.findall(r"SurfaceHost\.(\w+)", hosts))
        if "ALL" in hosts or "MOBILE" in hosts or "JVM" in hosts:
            continue
        if named == {"ANDROID"}:
            keys.append(key)
    return keys


def parity_table():
    """The document's table as (key, verdict, evidence) in document order."""
    text = PARITY.read_text(encoding="utf-8")
    return [(match.group(1), match.group(2), match.group(3).strip())
            for match in TABLE.finditer(text)]


class SettingsFeatureParityTest(unittest.TestCase):
    def test_every_android_only_row_has_a_stated_reason(self):
        recorded = [key for key, _, _ in parity_table()]
        self.assertGreaterEqual(len(recorded), 20, "the parity table lost its rows")
        self.assertEqual([], sorted(set(android_only_settings_keys()) - set(recorded)),
                         "an Android-only settings row has no stated reason in the parity document")
        self.assertEqual([], sorted(set(recorded) - set(android_only_settings_keys())),
                         "the parity document names a row the inventory does not declare Android-only")

    def test_every_row_states_one_of_the_four_verdicts(self):
        for key, verdict, _ in parity_table():
            self.assertIn(verdict, VERDICTS, f"{key} states an unknown verdict {verdict}")

    def test_a_row_reachable_on_another_build_cites_where(self):
        for key, verdict, evidence in parity_table():
            if verdict == "presented-elsewhere":
                self.assertTrue(CITATION.search(evidence),
                                f"{key} claims another build draws the setting without naming the file and line")

    def test_every_cited_line_still_exists_and_names_its_anchor(self):
        for key, _, evidence in parity_table():
            for path, line, anchor in CITATION.findall(evidence):
                cited = ROOT / path
                self.assertTrue(cited.is_file(), f"{key} cites {path}, which does not exist")
                source = cited.read_text(encoding="utf-8").splitlines()
                number = int(line)
                self.assertLessEqual(number, len(source), f"{key} cites {path}:{line}, past the end of the file")
                cited_line = source[number - 1]
                self.assertTrue(cited_line.strip(),
                                f"{key} cites {path}:{line}, which is blank")
                self.assertIn(anchor.lower(), cited_line.lower(),
                              f"{key} cites {path}:{line} but the line does not name `{anchor}`; "
                              "the citation no longer supports the claim — re-check it")


if __name__ == "__main__":
    unittest.main()
