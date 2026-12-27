"""The language roster is stated in several places, and they mean the same thing.

A picker row, a stored value, a directory of translations and a catalogue entry are four different
things that must line up:

* every language the picker offers has a `values-*` directory behind it (English is the base
  `values/`, so it needs none) — a row without one would offer a language the build cannot speak;
* every directory is offered, so a translation cannot sit in the tree unreachable;
* the stored vocabulary (`ChoiceSettingsKind.LANGUAGE`) is the picker's list, in the picker's order,
  and the settings dialog's labels cover exactly those values;
* the Android arrays pair up index-for-index (their names are shown for their values).

The five locales retired and three added on 2026-12-27 (convergence plan C22) are the reason this
exists: each statement had to be edited in its own place, and nothing checked that the set was one
set rather than six.

What this does not prove: that a translation reads well, or that Android resolves `values-th` on a
device. It reads the tree and the Kotlin source.
"""
import re
import unittest
import xml.etree.ElementTree as ET
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
RES = ROOT / "app/src/main/res"
CONTRACT = ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable"

SYSTEM = "system"
# The one language the build carries without a directory: the base `values/` is its text.
BASE_LANGUAGE = "en"


def read(path: Path) -> str:
    return path.read_text(encoding="utf-8")


def choices() -> list:
    """(tag, label) rows from `PortableLocale.CHOICES`, in display order."""
    source = read(CONTRACT / "PortableLocale.kt")
    block = re.search(r"val CHOICES: List<Choice> = listOf\((.*?)\n    \)", source, re.S).group(1)
    rows = []
    for match in re.finditer(r'Choice\((?:SYSTEM|"([^"]+)"),\s*"([^"]*)"\)', block):
        rows.append((match.group(1) or SYSTEM, match.group(2)))
    return rows


def stored_values() -> list:
    source = read(CONTRACT / "ChoiceSettingsFlow.kt")
    match = re.search(r'\bLANGUAGE\("[^"]+",\s*listOf\(([^)]*)\)\)', source, re.S)
    return re.findall(r'"([^"]+)"', match.group(1))


def route_labels() -> dict:
    source = read(CONTRACT / "SettingsFlows.kt")
    block = re.search(r"private val LANGUAGES: Map<String, String> = mapOf\((.*?)\n    \)", source, re.S).group(1)
    return dict(re.findall(r'"([^"]+)" to "([^"]*)"', block))


def directory_tag(directory: str) -> str:
    """`values-pt-rBR` is the `pt_BR` the picker stores; every other name is the tag itself."""
    name = directory[len("values-"):]
    return name.replace("-r", "_")


def android_arrays() -> dict:
    root = ET.parse(RES / "values/settings.xml").getroot()
    return {
        array.get("name"): [item.text for item in array]
        for array in root.findall("string-array")
        if array.get("name") in ("settings_values_lang", "settings_entries_lang")
    }


class LanguageRosterTest(unittest.TestCase):
    def setUp(self):
        self.rows = choices()
        self.tags = [tag for tag, _ in self.rows]
        self.directories = sorted(
            d.name for d in RES.iterdir()
            if d.is_dir() and d.name.startswith("values-") and re.fullmatch(r"values-[a-z]{2,3}(-r[A-Z]{2})?", d.name)
        )

    def test_every_row_has_translations_and_every_translation_is_offered(self):
        offered = {tag for tag in self.tags if tag != SYSTEM} - {BASE_LANGUAGE}
        carried = {directory_tag(name) for name in self.directories}
        self.assertEqual(sorted(offered), sorted(carried),
                         "the picker and the locale directories disagree")
        # The base language is offered and is not a directory; the system row is not a language.
        self.assertIn(BASE_LANGUAGE, self.tags)
        self.assertNotIn(BASE_LANGUAGE, carried)
        self.assertEqual(SYSTEM, self.tags[0])

    def test_the_stored_vocabulary_is_the_picker_list_in_order(self):
        self.assertEqual(self.tags, stored_values())

    def test_the_settings_dialog_labels_cover_exactly_the_picker_rows(self):
        # The map carries the languages; `SettingsFlowWording.labels` adds the system row beside them
        # with the translated `System default` word (`settings_lang_sys_default`).
        self.assertEqual(set(self.tags), set(route_labels()) | {SYSTEM})
        self.assertIn('ChoiceSettingsKind.LANGUAGE -> LANGUAGES + ("system" to',
                      read(CONTRACT / "SettingsFlows.kt"))

    def test_the_android_arrays_pair_index_for_index(self):
        arrays = android_arrays()
        values = arrays["settings_values_lang"]
        entries = arrays["settings_entries_lang"]
        self.assertEqual(self.tags, values)
        self.assertEqual(len(values), len(entries), "an entry has no value, or a value no entry")
        # The system row borrows the translated word; every language is named in its own words.
        self.assertEqual("@string/settings_lang_sys_default", entries[0])
        for (tag, label), entry in zip(self.rows, entries):
            if tag == SYSTEM:
                continue
            self.assertEqual(label, entry, tag)
            self.assertTrue(label.strip(), "%s has no name" % tag)

    def test_a_retired_language_is_gone_from_every_statement(self):
        for retired in ("ast", "ca", "eu", "gl", "sk"):
            self.assertNotIn(retired, self.tags)
            self.assertNotIn(retired, [directory_tag(name) for name in self.directories])
            self.assertNotIn(retired, stored_values())
            self.assertNotIn(retired, route_labels())


if __name__ == "__main__":
    unittest.main()
