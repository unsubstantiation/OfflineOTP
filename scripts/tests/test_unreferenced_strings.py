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
    "button_card_options_format",
    "settings_desc_backup_location_set",
    "settings_lang_sys_default",
}

# Only in the base catalogue, read by nothing.
DEAD = {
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
    "email_account_section",
    "email_address",
    "email_auth_type",
    "email_backup_password",
    "email_encryption_hint",
    "email_hidden",
    "email_host",
    "email_incoming_section",
    "email_invalid_fields",
    "email_name",
    "email_outgoing_section",
    "email_password",
    "email_port",
    "email_protocol_hint",
    "email_username",
    "hardware_choose",
    "hardware_expired",
    "linscp_export_info",
    "linscp_export_select",
    "password_edit_failed",
    "password_edit_password",
    "password_edit_saved",
    "password_edit_show",
    "password_edit_title",
    "password_edit_url",
    "password_edit_username",
    "password_export",
    "password_export_warning",
    "password_file_hidden",
    "password_hidden",
    "password_import_archive",
    "password_import_individual",
    "password_import_prompt",
    "preferences_export_without_secrets",
    "preferences_import_question",
    "settings_advanced_description",
    "settings_advanced_title",
    "settings_key_android21_deprecation_notice_shown",
    "settings_key_backup_directory",
    "settings_key_new_backup_format_dialog_shown",
    "ssh_key_hidden",
}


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
        pinned = set(DORMANT) | set(DEAD)
        self.assertEqual(sorted(set(unreferenced()) - pinned), [],
                         "a string name is read by nothing now; classify it and add it to a table")

    def test_no_pinned_name_came_back(self):
        pinned = set(DORMANT) | set(DEAD)
        self.assertEqual(sorted(pinned - set(unreferenced())), [],
                         "a pinned name is referenced again; remove it from the table")

    def test_the_dormant_names_are_still_translated(self):
        self.assertEqual([], [name for name in DORMANT if not has_translation(name)],
                         "a dormant name lost its translations; it belongs in DEAD")

    def test_the_dead_names_have_no_translations(self):
        self.assertEqual([], [name for name in DEAD if has_translation(name)],
                         "a dead name has translations; it belongs in DORMANT")

    def test_the_census_is_a_real_subset_of_the_catalogue(self):
        self.assertGreater(len(DORMANT) + len(DEAD), 0)
        self.assertLess(len(DORMANT) + len(DEAD), len(base_names()))


if __name__ == "__main__":
    unittest.main()
