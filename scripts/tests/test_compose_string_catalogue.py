"""The Android face of the shared wording catalogue: what it names, and what it does not.

`strings_compose.xml` is the only string catalogue in `app/src/main/res` with no translations: 32 locale
directories exist, `strings_settings` and `strings_backup` are translated in 30 of them, and the Compose
catalogue is translated in none. Android falls back to English silently, which is why the gap survived —
the screen still works, it just never changes language.

Translation itself is not this guard's business; the infrastructure around it is. So it checks the three
things a scan can decide today:

* every key in the catalogue is read by Kotlin (a key nothing reads is a sentence nobody can reach);
* every `R.string.compose_*` the code reads exists exactly once across the base catalogues (Compose's
  words are split between `strings_compose.xml` and `strings_main.xml`, and a name in neither would be a
  compile error the sandbox cannot see because it has no resources);
* a locale that translates the catalogue at all translates most of it, so a partially-translated file
  cannot masquerade as a localised screen.

What this does not prove: that the resources compile, that a locale renders, or that the translations are
correct. It reads XML and Kotlin as text.
"""
import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
RES = ROOT / "app/src/main/res"
VALUES = RES / "values"
COMPOSE = VALUES / "strings_compose.xml"
KOTLIN_ROOTS = (ROOT / "app/src/main", ROOT / "ui", ROOT / "ui-foundation", ROOT / "desktop-compose")

# A locale that translates the Compose catalogue translates at least this share of it. Vacuous today —
# no locale has the file — and the point of writing it down before the first translation lands.
MIN_LOCALE_COVERAGE = 0.9


def string_names(path):
    """Every `<string name=...>` element, with comments removed so the header's example does not count."""
    text = re.sub(r"<!--.*?-->", "", path.read_text(encoding="utf-8"), flags=re.S)
    return re.findall(r'<string name="([^"]+)"', text)


def base_keys():
    keys = {}
    for path in sorted(VALUES.glob("strings_*.xml")):
        for name in string_names(path):
            keys.setdefault(name, []).append(path.name)
    return keys


def kotlin_references():
    names = set()
    for root in KOTLIN_ROOTS:
        for path in root.rglob("*.kt"):
            names |= set(re.findall(r"R\.string\.(\w+)", path.read_text(encoding="utf-8", errors="replace")))
    return names


class ComposeCatalogueTest(unittest.TestCase):
    def test_every_key_is_read_by_kotlin(self):
        referenced = kotlin_references()
        dead = [name for name in string_names(COMPOSE) if name not in referenced]
        self.assertEqual([], dead, "a catalogue entry nothing reads is a sentence no one can reach")

    def test_every_key_the_code_reads_exists_once(self):
        base = base_keys()
        missing = sorted(name for name in kotlin_references()
                         if name.startswith("compose_") and name not in base)
        self.assertEqual([], missing, "the code reads a string no catalogue defines")
        duplicated = sorted(name for name, files in base.items()
                            if name.startswith("compose_") and len(files) > 1)
        self.assertEqual([], duplicated, "the same key is defined in two base catalogues")

    def test_the_compose_catalogue_is_not_empty(self):
        # 347 keys when this was written; the floor keeps a rename from quietly emptying it.
        self.assertGreaterEqual(len(string_names(COMPOSE)), 300)

    def test_a_locale_translates_most_of_it_or_does_not_have_the_file(self):
        base = set(string_names(COMPOSE))
        for path in sorted(RES.glob("values-*/strings_compose.xml")):
            translated = set(string_names(path))
            invented = sorted(translated - base)
            self.assertEqual([], invented, f"{path.parent.name} defines a key the base catalogue lacks")
            share = len(translated) / len(base)
            self.assertGreaterEqual(
                share, MIN_LOCALE_COVERAGE,
                f"{path.parent.name} translates {share:.0%} of the Compose catalogue; Android would fall "
                f"back to English for the rest without saying so")

    def test_the_header_still_tells_a_translator_where_to_add_one(self):
        header = COMPOSE.read_text(encoding="utf-8")
        self.assertIn("values-<lang>/strings_compose.xml", header)


if __name__ == "__main__":
    unittest.main()
