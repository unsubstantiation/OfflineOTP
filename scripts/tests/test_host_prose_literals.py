"""The JVM host adapters hold no user-visible English either.

`test_shared_prose_literals.py` guards `ui-foundation`, where the composables live. The layer between
them and the hosts — `ui-foundation/src/jvmHostMain` — was outside that census, and it had kept four sentences the
audit found by hand:

* `ManualEntryDialog.kt` built the artwork picker's two verbs itself ("Keep current artwork" /
  "Automatic from issuer"), so the manual-entry form was the one shared form whose picker could not be
  translated even though the value the adapter already receives carries both words;
* `VaultComponents.kt` hard-coded the two screen-reader descriptions on the tag-rule and clear-filters
  buttons ("How selected tags combine", "Clear the search and tag filters"), so a translated vault
  still read those controls aloud in English.

Both now come from values — `SharedThumbnailPickerStrings`, which Android maps, and two `VaultStrings`
fields mapped to `compose_tag_rule_description` / `compose_clear_filters_description`. This table is the
guard: it is empty, and an entry may only be added with a reason why the word cannot travel as a value.

What this does not prove: no Android build compiles `app/src/main`, and `ui-foundation/src/androidMain` is only
type-checked against stubs. The scan reads text, so a sentence assembled from fragments
(`"Keep " + verb`) would not be seen; the three-word rule is the same one the shared census uses.
"""
import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
HOST = ROOT / "ui-foundation/src/jvmHostMain/kotlin/com/fairuniversal/offlineotp/ui"

# file -> prose literals still allowed there, with the reason. Empty: both files were cleared.
HOST_PROSE = {}

STRING = re.compile(r'"((?:[^"\\]|\\.)*)"')


def prose_counts():
    counts = {}
    for path in sorted(HOST.rglob("*.kt")):
        text = path.read_text(encoding="utf-8")
        text = re.sub(r"/\*.*?\*/", "", text, flags=re.S)
        text = re.sub(r"//[^\n]*", "", text)
        found = 0
        for match in STRING.finditer(text):
            value = match.group(1)
            words = value.split()
            # The same rule as the shared census: three words, not a URL, not a format string.
            if len(words) >= 3 and " " in value and not value.startswith("http") and "${" not in value:
                found += 1
        if found:
            counts[str(path.relative_to(HOST))] = found
    return counts


class HostProseTest(unittest.TestCase):
    def test_the_adapters_hold_no_prose(self):
        unexpected = sorted(set(prose_counts()) - set(HOST_PROSE))
        self.assertEqual([], unexpected,
                         "a host adapter holds user-visible English; route it through a value")

    def test_no_listed_file_grew(self):
        for name, expected in sorted(HOST_PROSE.items()):
            self.assertLessEqual(prose_counts().get(name, 0), expected, name)

    def test_the_scan_sees_the_adapters(self):
        # A guard over a directory that stopped existing passes forever.
        self.assertGreater(len(list(HOST.rglob("*.kt"))), 10)


if __name__ == "__main__":
    unittest.main()
