"""String names nothing references: which are dormant translations, which are dead.

R1's third part is "the dead names deleted". Before deleting anything it matters which kind of dead name
it is, and the two kinds are very different:

* **dormant** - the name is translated into the locales (about thirty of them) but no source reads it.
  These are translations written for a screen that no longer reads them; the honest fix is to point a
  screen back at them, as the About slice did for `about_tab_*`, not to delete them;
* **dead** - the name exists only in the base catalogue and nothing reads it. These are the deletion
  candidates, and even those need a look, because the scan here is heuristic: a word-boundary match over
  Kotlin, Java, layouts, menus, Swift and the shared modules.

The tables are pinned so the census can only change deliberately: an unreferenced name that is not in a
table fails, and so does a pinned name that becomes referenced again without the table being edited.

The R7 slice took the deletion half of that: 41 dead names went, and `DEAD` is down to the eleven
generated `about_*` names the comment in it explains. `DORMANT` stays deliberately non-empty — those are
live translations for concepts a `compose_*` name now owns in English, so reviving one is a per-name text
match and deleting one discards ~30 locales of finished work.

What this does not prove: no Android build. The scan cannot see a name reached only through a resource
alias or through a `@string/` reference assembled by concatenation, and it does not glob every module, so
DEAD is a candidate list rather than a licence to delete in bulk.
"""
import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
RES = ROOT / "app/src/main/res"
SOURCES = (
    "app/src/main/**/*.kt",
    "app/src/main/**/*.java",
    "app/src/main/res/layout/*.xml",
    "app/src/main/res/menu/*.xml",
    "app/src/main/res/xml/*.xml",
    "ui/src/**/*.kt",
    "ui-foundation/src/**/*.kt",
    "ui-contract/src/**/*.kt",
    "desktop*/src/**/*.kt",
    "ios/**/*.swift",
)

# Translated into the locales, read by nothing.
DORMANT = {
    # The first-run wizard is password-only now (shared Compose credentials step), so the two
    # KeyStore-mode explanations it used to show are translated but unread. Existing KeyStore
    # vaults still exist, so the wording stays until a screen points at it again.
    "intro_slide2_desc_keystore",
    "intro_slide3_desc_keystore",
    "about_desc_support",
    "about_label_changelog",
    "about_label_contributors",
    "about_label_developer",
    "about_label_donate",
    "about_label_license",
    "about_label_main_developer",
    "about_label_source",
    "about_label_version",
    "about_title_support",
    "backup_desc_replace",
    "backup_title_replace",
    "button_card_copy_format",
    "button_card_options",
    "button_card_options_format",
    "label_hidden",
    "settings_desc_backup_location_set",
    "settings_lang_sys_default",
    # The native main shell is deleted, not hidden: its toolbar menu, tag drawer, empty-list label
    # and speed-dial add menu painted these. The shared Compose top bar, tag chips, empty state and
    # tools bar own those concepts now, under `compose_*` names or under the entry form's own
    # labels, so these are translated but unread. Removing them means editing every locale family
    # at once; that is a separate slice, and reviving one is a per-name decision.
    "button_close_menu",
    "button_enter_details",
    "button_no_tags",
    "empty_list_view_text",
    "drawer_close",
    "drawer_open",
    "menu_main_about",
    "menu_main_backup",
    "menu_main_search",
}

# Only in the base catalogue, read by nothing.
#
# Fifty-two names stood here until the R7 slice. Thirty-seven were deleted: the legacy email-form
# labels, the password-editor labels, the LinSCP export prompt, the three orphaned preference keys and the
# string-inventory names nothing had read since the shared screens replaced them. Four more turned out to
# be read by the Android device suite and moved to `DEVICE_SUITE_ONLY`.
#
# What is left is a different kind of name and needs a different fix: `strings_about.xml` is generated
# by `scripts/generate-about.py`, which emits every key in `shared/about/content.json['strings']`, and
# the shared About screen reads about nine of those keys. So these eleven are dead as *resources* while
# still being live *data* in the JSON, and deleting them means changing the generator and the ten
# dormant `about_*` locale families at the same time (a locale may not define a name the base catalogue
# no longer declares). That slice is tracked in the audit, not forced here.
DEAD = {
    # The native add menu and toolbar menu declared these in the base catalogue only: no locale
    # ever translated them, and the shared tools bar labels the same actions from `compose_*`.
    "button_add_secure_note",
    "button_add_ssh_key",
    "menu_main_card_display",
    "menu_main_hardware",
    "password_export_all",
    "password_import",
    "about_copyright",
    "about_label_faq",
    "about_label_faq_long",
    "about_label_license_name",
    "about_label_original_app",
    "about_label_original_author",
    "about_label_releases",
    "about_label_website",
    "about_name_author1",
    "about_name_author2",
    "about_name_author_original",
}

# Read by nothing in the production trees above, but read by the Android device suite.
#
# The census scans `app/src/main`, `ui*`, `desktop*` and `ios` — not `app/src/androidTest`, because a name
# a test reads is not a name the app shows. That blind spot bit once: `password_hidden` and `ssh_key_hidden`
# were deleted with the other dead names, and `EntryViewHolder.kt` in `androidTest` reads both, so the
# instrumented build would have stopped compiling. The four names that lived here — `email_hidden`,
# `password_file_hidden`, `password_hidden`, `ssh_key_hidden` — had one reader each: the stand-in card
# renderer. P6 deleted it, so they were deleted too and this table is empty on purpose. The check below
# stays: it now fails the moment a name is pinned here with no device-suite reader.
DEVICE_SUITE_ONLY = set()


def base_names():
    names = set()
    for path in sorted((RES / "values").glob("*.xml")):
        names.update(re.findall(r'<string name="([a-z0-9_]+)"', path.read_text(encoding="utf-8")))
    return names


def referenced_blob():
    paths = []
    for pattern in SOURCES:
        paths.extend(ROOT.glob(pattern))
    return "\n".join(path.read_text(encoding="utf-8", errors="ignore")
                      for path in paths if path.is_file())


def device_suite_blob():
    """Everything the census does not scan: androidTest, the flavors and the JVM unit tests."""
    paths = []
    for pattern in ("app/src/androidTest/**/*", "app/src/test/**/*", "app/src/fdroid/**/*",
                    "app/src/play/**/*"):
        paths.extend(ROOT.glob(pattern))
    return "\n".join(path.read_text(encoding="utf-8", errors="ignore")
                     for path in paths if path.is_file() and path.suffix in (".kt", ".java", ".xml"))


def unreferenced():
    blob = referenced_blob()
    return sorted(name for name in base_names()
                  if not re.search(r"\b" + re.escape(name) + r"\b", blob))


def has_translation(name):
    pattern = 'name="' + re.escape(name) + '"'
    for directory in RES.glob("values-*"):
        for path in directory.glob("*.xml"):
            if re.search(pattern, path.read_text(encoding="utf-8")):
                return True
    return False


class UnreferencedStringCensusTest(unittest.TestCase):
    def test_no_name_became_unreferenced(self):
        pinned = set(DORMANT) | set(DEAD) | set(DEVICE_SUITE_ONLY)
        self.assertEqual(sorted(set(unreferenced()) - pinned), [],
                         "a string name is read by nothing now; classify it and add it to a table")

    def test_no_pinned_name_came_back(self):
        pinned = set(DORMANT) | set(DEAD) | set(DEVICE_SUITE_ONLY)
        self.assertEqual(sorted(pinned - set(unreferenced())), [],
                         "a pinned name is referenced again; remove it from the table")

    def test_the_dormant_names_are_still_translated(self):
        self.assertEqual([], [name for name in DORMANT if not has_translation(name)],
                         "a dormant name lost its translations; it belongs in DEAD")

    def test_the_dead_names_have_no_translations(self):
        self.assertEqual([], [name for name in DEAD if has_translation(name)],
                         "a dead name has translations; it belongs in DORMANT")

    def test_no_dead_name_is_read_by_the_device_suite(self):
        # The census cannot see `androidTest`, so "dead" has to mean dead there too. This is the check
        # that was missing when `password_hidden` was deleted: the device suite still read it.
        blob = device_suite_blob()
        still_read = sorted(name for name in DEAD if re.search(r"\b" + re.escape(name) + r"\b", blob))
        self.assertEqual([], still_read,
                         "a dead name is read by the device suite; it belongs in DEVICE_SUITE_ONLY")

    def test_the_device_suite_names_are_still_read_there(self):
        blob = device_suite_blob()
        stale = sorted(name for name in DEVICE_SUITE_ONLY
                       if not re.search(r"\b" + re.escape(name) + r"\b", blob))
        self.assertEqual([], stale,
                         "the device suite no longer reads these; move them to DEAD (or delete them)")

    def test_the_census_is_a_real_subset_of_the_catalogue(self):
        self.assertGreater(len(DORMANT) + len(DEAD), 0)
        self.assertLess(len(DORMANT) + len(DEAD), len(base_names()))


if __name__ == "__main__":
    unittest.main()
