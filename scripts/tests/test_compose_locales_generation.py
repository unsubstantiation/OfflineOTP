"""Guards for the shared Compose locales catalogue.

`ui-contract/.../portable/ComposeLocales.kt` is generated from the Android `values*/strings_compose.xml`
face by `scripts/generate-shared-compose-locales.py`, so every Compose host (desktop, iPhone, the
Android Compose previews) renders the same words in the same languages instead of English defaults.

This guard holds two lines:

* **The file is in step with the Android resources.** Re-running the generator produces exactly the
  committed bytes; a hand edit, or a `values-*` change that was not re-generated, fails here.
* **The file is structurally what a host can resolve.** Every locale block parses, every key it
  carries is either a `compose_*` word from the catalogue face or one of the base keys the faces
  reuse (`button_cancel`, `button_save`, `toast_copied_to_clipboard`), and every locale directory
  the generator read is named in `LANGUAGES`.

What it does not check: whether the *values* are right. That is `test_compose_translations.py`'s job
for the Android faces, and the generator's copy discipline is what carries them here.
"""

import importlib.util
import re
import subprocess
import sys
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
RES = ROOT / "app/src/main/res"
GENERATOR = ROOT / "scripts/generate-shared-compose-locales.py"
OUT = ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/ComposeLocales.kt"

# The base keys the faces reuse, copied under their own names by the generator.
# The base keys the faces reuse, parsed from the generator so this pin cannot drift from it.
_generator = GENERATOR.read_text(encoding="utf-8")
EXTRA_KEYS = set(re.findall(r'"([a-z0-9_]+)",?', re.search(r"EXTRA_KEYS = \((.*?)\n\)", _generator, re.S).group(1)))



def wording_keys() -> set:
    """The resources the generated wording resolvers and the shared settings dialogs read,
    and the array items they index."""
    generator = load_generator()
    wording = generator.wording_generator()
    words, word_arrays = generator.settings_words()
    arrays = sorted({*wording.arrays(), *word_arrays})
    indexed = set()
    for name in arrays:
        for resource in (RES / "values").glob("strings*.xml"):
            found = re.search(rf'<string-array name="{name}"[^>]*>(.*?)</string-array>',
                              resource.read_text(encoding="utf-8"), re.S)
            if found:
                indexed |= {f"{name}_{index}"
                            for index in range(len(re.findall(r"<item", found.group(1))))}
                break
    return set(wording.keys()) | set(words) | indexed


BLOCK = re.compile(r'^        "([a-z][a-zA-Z0-9-]*)" to mapOf\(\n(.*?)^        \),$', re.M | re.S)
ENTRY = re.compile(r'^            "([a-z0-9_]+)" to "(.*)",$', re.M)
LANGUAGES = re.compile(r"    val LANGUAGES: Set<String> = setOf\(([^)]*)\)")


# Sources whose string literals name catalogue keys: everything that reads `ComposeLocales`, directly
# or through `DesktopStrings.t`.
WORDING_ROOTS = (
    "ui-contract/src/commonMain", "ui-foundation/src/commonMain", "ui-foundation/src/jvmHostMain",
    "ui-foundation/src/iosMain", "jvm-adapters/src/main", "desktop-compose/src/main",
)


def load_generator():
    spec = importlib.util.spec_from_file_location("compose_locales_generator", GENERATOR)
    module = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(module)
    return module


def android_translated_keys() -> set:
    keys = set()
    for directory in RES.glob("values-*"):
        for resource in directory.glob("strings*.xml"):
            keys.update(re.findall(r'<string name="([a-z0-9_]+)">', resource.read_text(encoding="utf-8")))
    return keys


def locale_dirs() -> list:
    directory = re.compile(r"values-[a-z]{2,3}(-r[A-Za-z0-9]+)?")
    return sorted(d.name for d in RES.iterdir() if d.is_dir() and directory.fullmatch(d.name))


def normalise_directory(name: str) -> str:
    legacy = {"iw": "he", "in": "id", "ji": "yi"}
    body = name[len("values-"):]
    parts = body.split("-r")
    language = legacy.get(parts[0], parts[0])
    if len(parts) == 2:
        return f"{language}-{parts[1].upper()}"
    return language


class ComposeLocalesGenerationTest(unittest.TestCase):
    def setUp(self):
        self.generated = OUT.read_text(encoding="utf-8")
        self.blocks = BLOCK.findall(self.generated)

    def test_the_committed_file_is_what_the_generator_writes(self):
        result = subprocess.run(
            [sys.executable, str(GENERATOR), "--check"],
            capture_output=True, text=True, cwd=ROOT
        )
        self.assertEqual(0, result.returncode, result.stderr)

    def test_every_locale_block_parses_and_carries_known_keys(self):
        self.assertTrue(self.blocks, "no locale blocks found in %s" % OUT)
        known = EXTRA_KEYS | wording_keys()
        for tag, body in self.blocks:
            entries = ENTRY.findall(body)
            self.assertTrue(entries, "%s has an empty key map" % tag)
            for key, value in entries:
                self.assertTrue(
                    key.startswith("compose_") or key in known,
                    "%s carries the unknown key %s" % (tag, key),
                )
                self.assertNotEqual("", value.strip(), "%s's %s is empty" % (tag, key))

    def test_every_locale_directory_the_generator_reads_is_named(self):
        # The generator reads values-*/ directories and the blocks it writes; both lists are pinned
        # here so a locale added to the resources cannot ship without its block.
        match = LANGUAGES.search(self.generated)
        self.assertIsNotNone(match, "LANGUAGES declaration missing")
        named = {tag.strip().strip('"') for tag in match.group(1).split(",")} if match.group(1).strip() else set()
        blocks = {tag for tag, _ in self.blocks}
        self.assertEqual(blocks, named, "LANGUAGES and the locale blocks disagree")
        for directory in locale_dirs():
            tag = normalise_directory(directory)
            compose = RES / directory / "strings_compose.xml"
            if compose.exists():
                self.assertIn(tag, named, "%s was not generated" % directory)

    def test_a_key_the_phone_translates_reaches_every_host(self):
        # A key named in shared or desktop wording code but left out of EXTRA_KEYS renders English
        # there while the phone renders its translation — seventeen settings words did.
        translated = android_translated_keys()
        carried = {key for _, body in self.blocks for key, _ in ENTRY.findall(body)}
        missing = {}
        for root in WORDING_ROOTS:
            for source in (ROOT / root).rglob("*.kt"):
                if source.name == OUT.name:
                    continue
                text = source.read_text(encoding="utf-8")
                if not re.search(r"ComposeLocales|DesktopStrings\.t\b", text):
                    continue
                code = re.sub(r"//[^\n]*", "", re.sub(r"/\*.*?\*/", "", text, flags=re.S))
                for key in re.findall(r'"([a-z0-9]+(?:_[a-z0-9]+)+)"', code):
                    if key in translated and key not in carried:
                        missing.setdefault(key, set()).add(source.name)
        self.assertEqual({}, missing)

    def test_android_string_rules_are_applied_as_the_phone_applies_them(self):
        generator = load_generator()
        cases = {
            r"Cacher l\'émetteur": "Cacher l'émetteur",
            r'%d\"': '%d"',
            "  two\n      lines  ": "two lines",
            r"a\nb": "a\nb",
            '" kept  spaces "': " kept  spaces ",
            "A &amp;amp; B &lt;x&gt;": "A &amp; B <x>",
            "do\u00a0schránky": "do\u00a0schránky",
            r"\u2026 \@home \\": "\u2026 @home \\",
        }
        for body, expected in cases.items():
            self.assertEqual(expected, generator.android_string(body), body)
        self.assertEqual(r"\$5 \"x\"", generator.kotlin_escape('$5 "x"'))
        # No shipped value keeps a backslash in front of a quote: that is an Android escape shown raw.
        for tag, body in self.blocks:
            for key, value in ENTRY.findall(body):
                self.assertNotRegex(value, r"""\\\\\\?['"]""", "%s %s" % (tag, key))

    def test_the_fallback_function_is_the_one_the_hosts_call(self):
        # Text-pinned, because there is no Kotlin compile here: `of` must exist, normalize
        # separators/legacy tags, and try the bare language last, or every hosted word degrades.
        for fragment in (
            "fun of(locale: String?, key: String): String? {",
            "PortableLocale.normalize(locale)",
            "TRANSLATIONS[language]?.get(key)",
        ):
            self.assertIn(fragment, self.generated)


if __name__ == "__main__":
    unittest.main()
