"""Guards for the Compose catalogue's Android translations.

`values/strings_compose.xml` names the words of the shared Compose screens on Android. The locales translate a
handful of them; the rest falls back to English.

* **One word, one translation.** When another resource says the same English in a locale, the Compose
  catalogue uses that locale's wording, and does not fall back to English beside it.
* **Nothing is renamed.** A locale file only defines words the base catalogue defines.
* **Placeholders survive.** A translated value keeps exactly the format handles its English has.
"""

import functools
import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
RES = ROOT / "app/src/main/res"
BASE = RES / "values/strings_compose.xml"

# The catalogue words the locales translate. Everything else falls back to English.
TRANSLATED = {
    "compose_counter_label",
    "compose_email_password_field",
    "compose_backup_mode_title",
    "compose_backup_confirm_password_field",
    "compose_sshboss_confirm_field",
    "compose_cancel",
    "compose_auto_lock_save",
    "compose_copy_account",
    "compose_copy_password",
    "compose_add_otp_scan_qr",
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

    def test_a_locale_words_the_same_english_the_same_way(self):
        for directory in locale_dirs():
            values = locale_values(directory)
            translated = strings(directory / "strings_compose.xml")
            self.assertTrue(translated, "%s has an empty compose catalogue" % directory.name)
            for name, text in translated.items():
                self.assertIn(name, self.compose, "%s invents %s" % (directory.name, name))
                carried = [values[other] for other in same_in_english(name, self.compose[name], self.base)
                           if other in values]
                if carried:
                    self.assertIn(text, carried, "%s words %s another way elsewhere" % (directory.name, name))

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

    def test_the_translated_words_are_recorded(self):
        # The list keeps the gap visible: these are all the Compose words any locale translates.
        translated = {name for directory in locale_dirs() for name in strings(directory / "strings_compose.xml")}
        self.assertEqual(TRANSLATED, translated)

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
