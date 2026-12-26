"""Every catalogue key a shared screen looks up is a resource the phone actually has.

`ComposeLocales.of(locale, key)` returns null for a key no locale carries, and every caller answers
that null with `?: english` — by design, because that is what an untranslated Android key falls back
to. The fallback is also what hides a mistake: a key spelled `compose_export_passwords_` instead of
`compose_export_passwords` resolves to nothing in all 30 locales, so the shared screens show the
English default in every language, and no test notices. The phone is not affected (it asks
`R.string.<key>`, which would not compile), so the divergence is invisible on the build the
translations live in.

So this guard checks the other half of the catalogue contract, which
`test_compose_locales_generation.py` cannot see: it starts from the *lookups* in the shared and
host sources and requires each literal key to exist in the Android base resources — as a `<string>`,
or as an indexed item of a `<string-array>` (the generator copies array item N of `name` as
`name_N`, and the shared faces look the three appearance words up that way).

A dynamic key (`t(locale, key)`, a value from a table) cannot be checked here and is skipped: this
is a text guard, not a Kotlin compiler, and it deliberately holds only the literal half.
"""

import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
RES = ROOT / "app/src/main/res"
BASE = RES / "values"

# Every source tree whose code resolves shared words from the catalogue.
SOURCES = [
    ROOT / "ui-contract/src/commonMain",
    ROOT / "ui-foundation/src/commonMain",
    ROOT / "ui-foundation/src/jvmHostMain",
    ROOT / "ui-foundation/src/androidMain",
    ROOT / "ui-foundation/src/iosMain",
    ROOT / "jvm-adapters/src/main",
    ROOT / "desktop-compose/src/main",
    ROOT / "app/src/main/kotlin",
]

STRING = re.compile(r'<string name="([^"]+)"')
ARRAY = re.compile(r"<string-array name=\"([^\"]+)\"[^>]*>(.*?)</string-array>", re.S)
ITEM = re.compile(r"<item[^>]*>")

# The two catalogue APIs and the two local helper shapes the faces use.
LOOKUPS = [
    # ComposeLocales.of(locale, "key") / ComposeLocales.format(locale, "key", …)
    re.compile(r"ComposeLocales\.(?:of|format)\(\s*[^,()]+,\s*\"([a-z0-9_]+)\""),
    # t(locale, "key") — the per-file helpers in PortablePageChrome/SharedVaultStrings.
    re.compile(r"\bt\(\s*[A-Za-z_][\w.]*,\s*\"([a-z0-9_]+)\""),
    # t("key", fallback) — the per-file helpers in the wording resolvers.
    re.compile(r"\bt\(\s*\"([a-z0-9_]+)\"\s*,"),
]


def resource_names() -> set:
    """Every name the phone can answer: strings, plus each array's indexed items."""
    names = set()
    for path in sorted(BASE.glob("strings_*.xml")):
        text = path.read_text(encoding="utf-8")
        names |= set(STRING.findall(text))
        for name, body in ARRAY.findall(text):
            count = len(ITEM.findall(body))
            names |= {f"{name}_{index}" for index in range(count)}
    return names


def lookups():
    """(key, path, line) for every literal catalogue lookup in the checked sources."""
    for root in SOURCES:
        for path in sorted(root.rglob("*.kt")):
            text = path.read_text(encoding="utf-8")
            for pattern in LOOKUPS:
                for match in pattern.finditer(text):
                    yield match.group(1), path, text[:match.start()].count("\n") + 1


class CatalogueKeysTest(unittest.TestCase):
    def test_every_literal_lookup_is_a_resource_the_phone_has(self):
        names = resource_names()
        self.assertGreater(len(names), 600, "the base resources were not read")
        checked = 0
        for key, path, line in lookups():
            # A key built from a table (`t(locale, key)`) is not literal and never reaches here; a
            # template (`compose_card_command_description`) is a case the resources carry or not.
            checked += 1
            self.assertIn(
                key,
                names,
                "%s:%d looks up %r, which no base resource defines: every locale falls back to the "
                "English default and the shared screens agree on English" % (path.relative_to(ROOT), line, key),
            )
        # A floor, not a target: it is the number of literal lookups the faces carry today (175).
        # If a refactor moves the words behind a table this number drops and the guard says so
        # rather than passing because it scanned nothing.
        self.assertGreater(checked, 120, "the lookup scan found almost nothing; the patterns drifted")

    def test_an_array_word_is_checked_by_its_indexed_name(self):
        # The appearance words are looked up as `settings_entries_theme_0..2` while the resource is
        # one `string-array`; the derived names are what the generator copies and what this guard
        # must accept.
        names = resource_names()
        for index in range(3):
            self.assertIn(f"settings_entries_theme_{index}", names)

    def test_the_guard_sees_a_missing_key(self):
        # A guard nobody has watched fail is a guess. This pins the failure shape without editing
        # any file: the same lookup, spelled with a trailing underscore, is not a resource.
        self.assertNotIn("compose_export_passwords_", resource_names())


if __name__ == "__main__":
    unittest.main()
