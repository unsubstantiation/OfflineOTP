"""Guards for the words a shared page's sections are headed with, on every JVM host.

The sections a page draws are the contract's decision (`VaultPageBody`); the heading over each one is
the shared chrome's (`PortablePageChrome.sectionTitle`), which every host reads: the Android pages
pass the activity's locale, the desktop its stored override, and an untranslated key falls back to
the English default exactly as an Android locale without the resource does on the phone. Android
used to keep that `when` inside `SettingsActivity` and had none at all for the backups page, which
drew one hard-coded group with no heading; then both read an Android-only `AndroidSectionTitles`
helper. This guard holds the shared chrome to the sections the bodies actually draw:

* every section any Android body draws has a branch there, and reads a resource or a shared default;
* every key it reads exists in the base catalogue or in the shared English defaults (a typo renders
  the English default, never a blank heading);
* no section heading is invented as a literal in Java/Kotlin source — the words come from the roster;
* the two Android activities read the shared `when`, not their own copy;
* the backups page's own three headings are the ones the shared page uses in English.

Reading text; it does not compile Android.
"""

import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
TITLES = ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/PortablePageChrome.kt"
SETTINGS_ACTIVITY = ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/SettingsActivity.kt"
BACKUP_ACTIVITY = ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/BackupActivity.kt"
CONTRACT = ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/VaultPageBody.kt"
SETTINGS_STRINGS = ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/VaultSettingsStrings.kt"
RES = ROOT / "app/src/main/res"

# A body states its sections as a `listOf(VaultSurfaceCatalogue.X, ...)`; every build draws the same
# bodies, so the census no longer filters by a host.
BODY = re.compile(r"listOf\(\s*((?:VaultSurfaceCatalogue\.[A-Z_]+,?\s*)+)\)", re.S)

# The three headings the shared page gives the backups sections, in the order it gives them, and the
# Android resource each one reads. The first (`BACKUP`) reuses the settings page's own category word.
SHARED_HEADINGS = {
    "TRANSFER": ("otherFormatsSection", "backups_section_other_formats"),
    "EMAIL_CLIENTS": ("emailClientsSection", "backups_section_email_clients"),
    "LINKS": ("linksSection", "backups_section_links"),
}


def android_sections():
    """Every section constant a shared body draws."""
    text = CONTRACT.read_text(encoding="utf-8")
    drawn = set()
    for match in BODY.finditer(text):
        drawn.update(re.findall(r"VaultSurfaceCatalogue\.([A-Z_]+)", match.group(1)))
    drawn.discard("NAVIGATION")
    return drawn


def titles_text():
    return TITLES.read_text(encoding="utf-8")


def base_strings():
    """Every string name declared in the base (values/) catalogue, array items indexed as the
    shared chrome addresses them (`settings_entries_theme_0` is item 0 of the array)."""
    names = set()
    for path in RES.glob("values/*.xml"):
        text = path.read_text(encoding="utf-8")
        names.update(re.findall(r'<string name="([\w.]+)"', text))
        for array, body in re.findall(r'<string-array name="([\w.]+)"[^>]*>(.*?)</string-array>', text, re.S):
            names.update(f"{array}_{index}" for index in range(len(re.findall(r"<item", body))))
    return names


class SectionTitlesTest(unittest.TestCase):
    def test_every_drawn_section_has_a_heading(self):
        drawn = android_sections()
        self.assertGreaterEqual(len(drawn), 8, "the body census found no sections; the scan is blind")
        text = titles_text()
        for section in sorted(drawn):
            self.assertIn(
                "VaultSurfaceCatalogue.%s ->" % section, text,
                "no shared heading for the %s section" % section,
            )

    def test_every_heading_reads_a_declared_key(self):
        text = titles_text()
        names = base_strings()
        referenced = set(re.findall(r't\(locale, "([a-z0-9_]+)"\)', text))
        self.assertGreaterEqual(len(referenced), 8, "the headings name no keys")
        for name in sorted(referenced):
            self.assertIn(name, names, "the heading reads an undeclared key %s" % name)

    def test_no_section_heading_is_invented_in_source(self):
        # A literal here would be a heading no other language can translate and no guard can find.
        text = titles_text()
        self.assertNotRegex(
            text, r'VaultSurfaceCatalogue\.\w+\s*->\s*"',
            "a section heading is a literal instead of the shared roster",
        )

    def test_both_pages_read_the_one_when(self):
        for path, owner in ((SETTINGS_ACTIVITY, "SettingsOverviewProjection"),
                            (BACKUP_ACTIVITY, "BackupOverviewProjection")):
            text = path.read_text(encoding="utf-8")
            self.assertIn(owner + ".groups(", text)
            projection = (ROOT / ("ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/" + owner + ".kt")).read_text()
            self.assertIn("PortablePageChrome.sectionTitle(it, locale)", projection)
            self.assertIn("sharedPageGroups(", projection)
            self.assertNotIn("settings_category_title_security", text)

    def test_the_backups_headings_are_the_shared_pages_words(self):
        strings = SETTINGS_STRINGS.read_text(encoding="utf-8")
        base = (RES / "values/strings_settings.xml").read_text(encoding="utf-8")
        titles = titles_text()
        for section, (shared_field, resource) in SHARED_HEADINGS.items():
            self.assertIn("val %s: String = " % shared_field, strings,
                          "the shared page no longer states %s" % shared_field)
            self.assertIn('name="%s"' % resource, base,
                          "Android declares no word for the %s heading" % section)
            self.assertIn('"%s"' % resource, titles,
                          "the %s heading does not read %s" % (section, resource))
            english = re.search(r'<string name="%s">(.*?)</string>' % resource, base).group(1)
            shared = re.search(r'val %s: String = "(.*?)"' % shared_field, strings).group(1)
            self.assertEqual(shared, english,
                             "the two pages head the %s section with different words" % section)


if __name__ == "__main__":
    unittest.main()
