"""The Android face of the shared wording catalogue: what it names, and what it does not.

`strings_compose.xml` is the only string catalogue in `app/src/main/res` with no translations: 32 locale
directories exist, `strings_settings` and `strings_backup` are translated in 30 of them, and the Compose
catalogue is translated in none. Android falls back to English silently, which is why the gap survived —
the screen still works, it just never changes language.

Translation itself is not this guard's business; the infrastructure around it is. So it checks the three
things a scan can decide today:

* every key in the catalogue is read by Kotlin (a key nothing reads is a sentence nobody can reach —
  the shared resolver and the page chrome name the same keys, so they count as readers);
* every `R.string.compose_*` the code reads exists exactly once across the base catalogues (Compose's
  words are split between `strings_compose.xml` and `strings_main.xml`, and a name in neither would be a
  compile error the sandbox cannot see because it has no resources);
* a locale file says one of exactly two honest things: it translates most of the catalogue, or it holds
  only the words that locale already says elsewhere — so a partially-translated file cannot masquerade as
  a localised screen, and a reuse-only file is not mistaken for one either.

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
KOTLIN_ROOTS = (ROOT / "app/src/main", ROOT / "ui", ROOT / "ui-foundation", ROOT / "desktop-compose",
                 ROOT / "jvm-adapters/src", ROOT / "ui-contract/src")

# A locale that translates the Compose catalogue translates at least this share of it. A locale below the
# floor is only accepted as the reuse file: the handful of words this tree already says in that language.
MIN_LOCALE_COVERAGE = 0.9


def string_names(path):
    """Every `<string name=...>` element, with comments removed so the header's example does not count."""
    text = re.sub(r"<!--.*?-->", "", path.read_text(encoding="utf-8"), flags=re.S)
    return re.findall(r'<string name="([^"]+)"', text)


def string_values(path):
    """Every `<string name=...>` element's text, comments removed."""
    text = re.sub(r"<!--.*?-->", "", path.read_text(encoding="utf-8"), flags=re.S)
    return {m.group(1): m.group(2) for m in re.finditer(r'<string name="([^"]+)"[^>]*>(.*?)</string>', text, re.S)}


def normalise(text):
    return re.sub(r"\s+", " ", text.replace("\\'", "'").replace('\\"', '"')).strip()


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


# The generated ComposeLocales catalogue names every key it carries, so it must not count as a
# reader of its own keys.
GENERATED = ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/ComposeLocales.kt"


def kotlin_key_mentions():
    """Every `R.string.x` read, plus every lowercase token quoted in the shared sources.

    The shared resolver and the page chrome read the same keys by name (`t(locale, "key")`,
    `format(locale, "key", …)`), so a key moved from an `R.string.x` call site into the shared
    layer still counts as read. The heuristic is the same word-boundary match the census uses;
    the generated catalogue is excluded so it cannot vouch for its own keys.
    """
    names = set(kotlin_references())
    for root in KOTLIN_ROOTS:
        for path in root.rglob("*.kt"):
            if path == GENERATED:
                continue
            names |= set(re.findall(r'"([a-z][a-z0-9_]{2,})"', path.read_text(encoding="utf-8", errors="replace")))
    return names


class ComposeCatalogueTest(unittest.TestCase):
    def test_every_key_is_read_by_kotlin(self):
        referenced = kotlin_key_mentions()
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

    def test_a_locale_file_is_a_translation_or_only_the_words_it_already_says(self):
        base = set(string_names(COMPOSE))
        english = {}
        for path in sorted(VALUES.glob("strings_*.xml")):
            for name, text in string_values(path).items():
                english.setdefault(name, text)
        other_english = {}
        for name, text in english.items():
            if not name.startswith("compose_"):
                other_english.setdefault(normalise(text), []).append(name)
        for path in sorted(RES.glob("values-*/strings_compose.xml")):
            translated = set(string_names(path))
            invented = sorted(translated - base)
            self.assertEqual([], invented, f"{path.parent.name} defines a key the base catalogue lacks")
            share = len(translated) / len(base)
            if share >= MIN_LOCALE_COVERAGE:
                continue
            # Below the floor the file may only reuse: each entry is what this locale already says for a
            # resource whose English matches the catalogue's. Provenance in detail is
            # `test_compose_translations.py`'s job; this test refuses the file being called a translation.
            locale_values = {}
            for source in sorted(path.parent.glob("*.xml")):
                if source.name != path.name:
                    locale_values.update(string_values(source))
            reused = []
            localised = string_values(path)
            for name in sorted(translated):
                candidates = other_english.get(normalise(english[name]), [])
                self.assertTrue(
                    candidates,
                    f"{path.parent.name} has no existing word for {english[name]!r}",
                )
                carried = [locale_values[other] for other in candidates if other in locale_values]
                self.assertIn(
                    localised[name],
                    carried,
                    f"{path.parent.name}'s {name} is not a value it already carries",
                )
                reused.append(name)
            self.assertTrue(reused, f"{path.parent.name} has an empty Compose catalogue")

    def test_the_header_still_tells_a_translator_where_to_add_one(self):
        header = COMPOSE.read_text(encoding="utf-8")
        self.assertIn("values-<lang>/strings_compose.xml", header)


if __name__ == "__main__":
    unittest.main()
