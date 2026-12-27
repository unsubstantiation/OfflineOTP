"""Guards that keep the locale directories interchangeable.

`app/src/main/res/values-*/` holds one directory per offered language. A screen that looks up
`intro_slide2_desc_password` gets that locale's word, and English only when the locale has no such
key — so a locale that quietly lacks a key speaks English in the middle of its own screen while
every sibling says the line. These tests pin the four properties that keep that from happening:

* **One key set everywhere.** Every locale defines exactly the keys its peers define.
* **Nothing invented.** A locale only defines keys the English catalogue defines.
* **Placeholders survive.** A translated value keeps exactly the format handles its English has.
* **Apostrophes are escaped.** Android reads a bare `'` as a quote mark and drops the character,
  so a locale writes `\\'`.
"""

import functools
import re
import unittest
import xml.etree.ElementTree as ElementTree
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
RES = ROOT / "app/src/main/res"

LOCALE = re.compile(r"values-[a-z]{2,3}(-r[A-Z]{2})?$")
STRING = re.compile(r'<string name="([^"]+)"([^>]*)>(.*?)</string>', re.S)
COMMENT = re.compile(r"<!--.*?-->", re.S)
FORMAT = re.compile(r"%(\d+\$)?[a-zA-Z]")
BARE_APOSTROPHE = re.compile(r"(?<!\\)'")


def strings(path: Path) -> dict:
    text = COMMENT.sub("", path.read_text(encoding="utf-8"))
    return {m.group(1): m.group(3) for m in STRING.finditer(text)}


def locale_dirs() -> list:
    return sorted(d for d in RES.iterdir() if d.is_dir() and LOCALE.match(d.name))


@functools.lru_cache(maxsize=None)
def locale_values(directory: Path) -> dict:
    values = {}
    for path in sorted(directory.glob("*.xml")):
        for name, value in strings(path).items():
            assert name not in values, "%s defines %s twice" % (directory.name, name)
            values[name] = value
    return values


@functools.lru_cache(maxsize=None)
def base_values() -> dict:
    values = {}
    for path in sorted((RES / "values").glob("strings_*.xml")):
        for name, value in strings(path).items():
            values.setdefault(name, value)
    return values


class LocaleKeyParityTest(unittest.TestCase):
    def test_every_locale_defines_the_same_keys(self):
        reference = locale_dirs()[0]
        expected = set(locale_values(reference))
        self.assertGreater(len(expected), 100, "%s defines suspiciously few keys" % reference.name)
        problems = []
        for directory in locale_dirs():
            missing = expected - set(locale_values(directory))
            extra = set(locale_values(directory)) - expected
            if missing:
                problems.append("%s is missing %s" % (directory.name, ", ".join(sorted(missing))))
            if extra:
                problems.append("%s adds %s" % (directory.name, ", ".join(sorted(extra))))
        self.assertEqual([], problems, "locales disagree on their key set:\n" + "\n".join(problems))

    def test_every_locale_key_exists_in_the_base_catalogue(self):
        base = base_values()
        problems = []
        for directory in locale_dirs():
            for name in sorted(set(locale_values(directory)) - set(base)):
                problems.append("%s defines %s, which values/ does not" % (directory.name, name))
        self.assertEqual([], problems, "\n".join(problems))

    def test_translated_values_keep_the_format_handles(self):
        base = base_values()
        problems = []
        for directory in locale_dirs():
            for name, value in sorted(locale_values(directory).items()):
                if name not in base:
                    continue
                english = sorted(FORMAT.findall(base[name]))
                translated = sorted(FORMAT.findall(value))
                if english != translated:
                    problems.append(
                        "%s/%s has %s, English has %s" % (directory.name, name, translated, english)
                    )
        self.assertEqual([], problems, "\n".join(problems))

    def test_apostrophes_are_escaped(self):
        problems = []
        for directory in locale_dirs():
            for name, value in sorted(locale_values(directory).items()):
                if BARE_APOSTROPHE.search(value):
                    problems.append("%s/%s carries a bare apostrophe" % (directory.name, name))
        self.assertEqual([], problems, "\n".join(problems))

    def test_every_locale_file_parses(self):
        problems = []
        for directory in locale_dirs():
            for path in sorted(directory.glob("*.xml")):
                try:
                    ElementTree.parse(path)
                except ElementTree.ParseError as error:
                    problems.append("%s: %s" % (path.relative_to(ROOT), error))
        self.assertEqual([], problems, "\n".join(problems))


if __name__ == "__main__":
    unittest.main()
