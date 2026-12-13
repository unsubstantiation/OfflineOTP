"""Guards for the Compose catalogue's Android translations.

`values/strings_compose.xml` names every word the shared Compose vault screen shows on Android, and until
now it was translated in **0 of 30 locales**: the settings and backup pages are translated in 30, and the
screen that replaced them on Android showed English in all of them.

What can be done without a translator is the reuse: a handful of the catalogue's words already say the
same English in a resource this tree translates, so `values-<lang>/strings_compose.xml` may carry that
value verbatim. This guard holds that line.

* **Nothing is invented.** Every value in a locale's compose file must be byte-for-byte a value that the
  same locale already carries for a resource with the same English text. A value nobody translated fails.
* **Nothing reusable is left behind.** Every (resource, locale) pair that could be reused is present, so a
  future translation of a matching word does not silently stop at the Compose catalogue.
* **Nothing is renamed.** A locale file may only define a word the catalogue defines, and the catalogue's
  own name for it is the one that is defined.
* **Placeholders survive.** A translated value must keep exactly the format handles its English has.

The 348 words this cannot reach are recorded in
`docs/incomplete-feature-audit-2026-11-20-second-pass.md`; they need a translator, not a copy.
"""

import functools
import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
RES = ROOT / "app/src/main/res"
BASE = RES / "values/strings_compose.xml"

# Every entry in a locale compose file, and the resource it was copied from. The pin is the point: a new
# exact match means a new word can be reused, and this list is where that decision is recorded.
REUSED = {
    "compose_counter_label": "label_counter",
    "compose_email_password_field": "auth_hint_password",
    "compose_backup_mode_title": "backup_button_restore",
    "compose_backup_confirm_password_field": "settings_hint_password_confirm",
    "compose_sshboss_confirm_field": "settings_hint_password_confirm",
    "compose_cancel": "button_cancel",
    "compose_auto_lock_save": "button_save",
}

LOCALE = re.compile(r"values-[a-z]{2,3}(-r[A-Z]{2})?$")
STRING = re.compile(r'<string name="([^"]+)"([^>]*)>(.*?)</string>', re.S)
COMMENT = re.compile(r"<!--.*?-->", re.S)
FORMAT = re.compile(r"%(\d+\$)?[a-zA-Z]")


def strings(path: Path) -> dict:
    text = COMMENT.sub("", path.read_text(encoding="utf-8"))
    return {m.group(1): m.group(3) for m in STRING.finditer(text)}


@functools.lru_cache(maxsize=None)
def base_values() -> dict:
    values = {}
    for path in sorted((RES / "values").glob("strings_*.xml")):
        for name, value in strings(path).items():
            values.setdefault(name, value)
    return values


def locale_dirs() -> list:
    return sorted(d for d in RES.iterdir() if d.is_dir() and LOCALE.match(d.name))


@functools.lru_cache(maxsize=None)
def locale_values(directory: Path) -> dict:
    values = {}
    for path in sorted(directory.glob("*.xml")):
        for name, value in strings(path).items():
            values.setdefault(name, value)
    return values


def normalise(value: str) -> str:
    return re.sub(r"\s+", " ", value.replace("\\'", "'").replace('\\"', '"')).strip()


@functools.lru_cache(maxsize=None)
def by_english() -> dict:
    """English text -> the non-Compose resources of the whole tree that say it."""
    index = {}
    for name, text in base_values().items():
        if name.startswith("compose_"):
            continue
        index.setdefault(normalise(text), []).append(name)
    return index


def same_in_english(name: str, value: str, base: dict) -> list:
    """The non-Compose resources of `base` whose English is exactly `value`."""
    return by_english().get(normalise(value), [])


class ComposeTranslationsTest(unittest.TestCase):
    def setUp(self):
        self.base = base_values()
        self.catalogue = strings(BASE)
        self.compose = {name: text for name, text in self.base.items() if name.startswith("compose_")}

    def test_the_reused_words_are_the_ones_the_catalogue_still_names(self):
        for name, source in REUSED.items():
            self.assertIn(name, self.compose, "%s is no longer in the catalogue" % name)
            self.assertIn(source, self.base, "%s was renamed away" % source)
            self.assertEqual(
                normalise(self.compose[name]),
                normalise(self.base[source]),
                "%s no longer says the same English as %s" % (name, source),
            )

    def test_every_locale_value_is_one_this_locale_already_carried(self):
        for directory in locale_dirs():
            values = locale_values(directory)
            translated = strings(directory / "strings_compose.xml")
            self.assertTrue(translated, "%s has an empty compose catalogue" % directory.name)
            for name, text in translated.items():
                self.assertIn(name, self.compose, "%s invents %s" % (directory.name, name))
                if name not in REUSED:
                    self.fail("%s carries %s, which has no recorded source" % (directory.name, name))
                sources = [REUSED[name]] + [
                    other
                    for other in same_in_english(name, self.compose[name], self.base)
                    if other != REUSED[name]
                ]
                carried = [values[source] for source in sources if source in values]
                self.assertIn(
                    text,
                    carried,
                    "%s's %s is not a value this locale already carries" % (directory.name, name),
                )

    def test_a_locale_never_falls_behind_a_translation_it_already_has(self):
        for directory in locale_dirs():
            values = locale_values(directory)
            translated = strings(directory / "strings_compose.xml")
            for name, text in self.compose.items():
                reusable = any(
                    other in values
                    for other in same_in_english(name, text, self.base)
                )
                if not reusable:
                    continue
                self.assertIn(
                    name,
                    translated,
                    "%s already words %r another way but the Compose catalogue does not use it"
                    % (directory.name, normalise(text)),
                )

    def test_a_locale_file_defines_nothing_the_catalogue_does_not(self):
        catalogue_names = set(self.compose)
        for directory in locale_dirs():
            path = directory / "strings_compose.xml"
            names = list(strings(path))
            self.assertEqual(
                len(names),
                len(set(names)),
                "%s defines a word twice" % directory.name,
            )
            for name in names:
                self.assertIn(name, catalogue_names, "%s defines unknown %s" % (directory.name, name))

    def test_a_translation_keeps_the_format_handles_of_its_english(self):
        for directory in locale_dirs():
            path = directory / "strings_compose.xml"
            for name, text in strings(path).items():
                self.assertEqual(
                    set(FORMAT.findall(self.compose[name])),
                    set(FORMAT.findall(text)),
                    "%s's %s changes the format handles" % (directory.name, name),
                )
                self.assertNotEqual("", text.strip(), "%s's %s is empty" % (directory.name, name))

    def test_the_remainder_is_the_work_a_translator_has_to_do(self):
        # Seven words are the whole of what this tree can say in every one of its 30 locales without a
        # translator. Everything else is untranslated, and this test exists so that number is visible
        # rather than inferred from the file names.
        translated = {
            name
            for directory in locale_dirs()
            for name in strings(directory / "strings_compose.xml")
        }
        self.assertEqual(set(REUSED), translated)
        self.assertGreater(len(self.compose) - len(translated), 300)

    def test_the_base_catalogue_stays_the_one_english_place(self):
        # A locale file is an addition, never a second English page.
        base_text = BASE.read_text(encoding="utf-8")
        self.assertIn('<string name="compose_cancel">Cancel</string>', base_text)
        for directory in locale_dirs():
            path = directory / "strings_compose.xml"
            self.assertIn(
                "<resources>",
                path.read_text(encoding="utf-8"),
                "%s is not a resources file" % path,
            )


if __name__ == "__main__":
    unittest.main()
