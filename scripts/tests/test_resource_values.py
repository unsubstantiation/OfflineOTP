"""The values catalogue aapt2 can compile: escapes, duplicates, structure.

The resource link is the one gate that only runs in CI, and it stops *before* Kotlin compiles, so a
single unescaped apostrophe hides every error behind it and the build log — an artifact this
repository's sandboxes cannot download — shows only "Can not extract resource from
com.android.aaptcompiler.ParsedResource". That happened: `Don't split` in `strings_settings.xml` failed
`mergeFdroidDebugResources` on every push from the commit that added it.

These are the rules aapt2 applies to a values file, checked here so they fail in a second rather than in
CI. Each one has a real aapt2 message behind it:

* `'` outside a style context must be escaped as `\\'` — "Apostrophe not preceded by \\".
  It is *only* an error in a string with no formatting, but the rule is cheap to keep everywhere.
  `&apos;` is *not* a valid escape: the XML reader decodes it to a raw apostrophe before aapt2's
  string parser sees it, which is why `don&apos;t` failed the same gate while this guard was green.
  XML entities that decode to an apostrophe are checked the same way.
* a `"` inside a value is *not* markup — it is text, and 117 locales use it that way; only an
  unescaped `'` is an error.
* a value starting with `@` or `?` is a reference, not text — point it at something or escape it.
* two resources with the same name in the same directory is a duplicate, and which one wins is the
  merge order.
* the file must be XML, with a `name` on every string, plural and array.
"""

import re
import unittest
import html
import xml.etree.ElementTree as ET
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
RES = ROOT / "app/src/main/res"

VALUE_TAG = re.compile(r"<(string|string-array|plurals)\b([^>]*)>(.*?)</\1>", re.S)


def value_directories():
    return sorted(path for path in RES.glob("values*") if path.is_dir())


def values(directory):
    """Every (file, kind, name, body) a directory declares."""
    for path in sorted(directory.glob("*.xml")):
        text = path.read_text(encoding="utf-8")
        for match in VALUE_TAG.finditer(text):
            name = re.search(r'name="([^"]*)"', match.group(2))
            yield path, match.group(1), (name.group(1) if name else ""), match.group(3)


class ValuesCatalogueTest(unittest.TestCase):
    def test_every_values_file_is_xml(self):
        for directory in value_directories():
            for path in sorted(directory.glob("*.xml")):
                with self.subTest(path=str(path.relative_to(ROOT))):
                    try:
                        ET.parse(path)
                    except ET.ParseError as error:
                        self.fail("%s is not well-formed XML: %s" % (path.name, error))

    def test_every_value_has_a_name(self):
        for directory in value_directories():
            for path, kind, name, _body in values(directory):
                with self.subTest(path="%s/%s" % (directory.name, path.name)):
                    self.assertTrue(name, "a <%s> in %s has no name" % (kind, path.name))
                    self.assertRegex(name, r"^[\w.]+$",
                                     "%s/%s names a resource %r that is not an identifier"
                                     % (directory.name, path.name, name))

    def test_no_apostrophe_is_left_unescaped(self):
        for directory in value_directories():
            for path, _kind, name, body in values(directory):
                # XML entities (&apos;, &#39;, &#x27;, …) decode to a raw apostrophe before
                # aapt2's string parser sees it, so scan the decoded body as well.
                unescaped = re.search(r"(?<!\\)'", body) or re.search(r"(?<!\\)'", html.unescape(body))
                with self.subTest(path="%s/%s:%s" % (directory.name, path.name, name)):
                    self.assertIsNone(
                        unescaped,
                        "%s/%s: %r has an unescaped apostrophe — aapt2 fails the resource link with "
                        "\"Apostrophe not preceded by \\\\\"; write \\\\' instead"
                        % (directory.name, path.name, name))

    def test_no_value_starts_with_a_reference(self):
        for directory in value_directories():
            for path, kind, name, body in values(directory):
                if kind != "string":
                    continue
                text = body.strip()
                with self.subTest(path="%s/%s:%s" % (directory.name, path.name, name)):
                    self.assertFalse(
                        text.startswith(("@", "?")),
                        "%s/%s: %s starts with %r, which aapt2 reads as a reference"
                        % (directory.name, path.name, name, text[:1]))

    def test_a_name_is_declared_once_per_directory(self):
        for directory in value_directories():
            seen = {}
            for path, _kind, name, _body in values(directory):
                with self.subTest(path="%s/%s" % (directory.name, path.name)):
                    self.assertNotIn(
                        name, seen,
                        "%s is declared in both %s and %s, and which one wins is the merge order"
                        % (name, seen.get(name), path.name))
                    seen[name] = path.name


if __name__ == "__main__":
    unittest.main()
