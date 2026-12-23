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

The wording slice moved Android's resource reads into the shared resolver (`:jvm-adapters`,
`SharedVaultStrings`), which names every mapped key — so `jvm-adapters` joined the scan, or the whole
roster would have been filed as unreferenced the day the mappers collapsed.

The R7 slice took the deletion half of that: 41 dead names went, and `DEAD` holds the eleven generated
`about_*` names the comment in it explains. `DORMANT` stays deliberately non-empty — those are live
translations for concepts a `compose_*` name now owns in English, so reviving one is a per-name text match
and deleting one discards ~30 locales of finished work.

The second pass added one reader the census had been blind to: **`@string/NAME`**. A name used only from
another resource is read by the platform, never by Kotlin — `settings_entries_lang` opens with
`@string/settings_lang_sys_default`, so that string had been filed as a dormant translation while the
language picker showed it in thirty locales. Resource references now count, `DORMANT` fell from 29 to 28,
and six dead names that only a deleted native menu had ever declared were removed from the base catalogue,
leaving `DEAD` at 11.

What this does not prove: no Android build. The scan still cannot see a name reached through an alias or
through a reference assembled by concatenation, and it does not glob every module, so DEAD is a candidate
list rather than a licence to delete in bulk.
"""
import functools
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
    "ui-foundation/src/**/*.kt",
    "ui-contract/src/**/*.kt",
    "jvm-adapters/src/**/*.kt",
    "desktop*/src/**/*.kt",
    "ios/**/*.swift",
)

# Translated into the locales, read by nothing.
DORMANT = {
    # The first-run wizard is password-only now (shared Compose credentials step), so the two
    # KeyStore-mode explanations it used to show are translated but unread. Existing KeyStore
    # vaults still exist, so the wording stays until a screen points at it again.
    # The dormant special-features screen (`preferences_special.xml`) was deleted in the sixth
    # pass; these were its row summaries. What they described is drawn elsewhere now (the tools
    # dialog's `specialFeatures` item with `about_dialog_special_features`, the screenshot policy
    # from the settings screen) — reviving these summaries or pruning their 31 locale families is a
    # separate slice either way.
    "settings_desc_special_features",
    "settings_desc_clear_keystore",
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
    # C4: the backups page labels its rows from the shared settings catalogue
    # (`compose_export_encrypted` / `compose_restore_encrypted`), so the native page's own
    # button words are translated but unread. Pruning the locale families is a separate slice.
    "backup_button_backup",
    "backup_button_restore",
    "button_card_copy_format",
    "button_card_options",
    "button_card_options_format",
    "label_hidden",
    "settings_desc_backup_location_set",
    # The native main shell is deleted, not hidden: its toolbar menu, tag drawer, empty-list label
    # and speed-dial add menu painted these. The shared Compose top bar, tag chips, empty state and
    # tools bar own those concepts now, under `compose_*` names or under the entry form's own
    # labels, so these are translated but unread. Removing them means editing every locale family
    # at once; that is a separate slice, and reviving one is a per-name decision.
    "button_close_menu",
    "empty_list_view_text",
    "menu_main_about",
    "menu_main_backup",
    "menu_main_search",
    # The retired native per-entry popup menu was the only reader of these two (the 2026-12-09
    # audit pass deleted it: nothing called `onMenuButtonClicked` once the Compose cards took
    # over). The actions live on as AndroidCardCommand arms now; like the other unread
    # translation sets, the locale families stay until a screen points at them again.
    "menu_popup_remove",
    "menu_send_keystrokes",
    # The Android settings notice titles (`showSettingsNotice`) now come from the shared
    # `EntryDetailsComposeView` call sites, so this title is translated into every locale but
    # unread; the notice messages it used to pair with are still mapped by the Android faces.
    "settings_dialog_title_error",
}

# Only in the base catalogue, read by nothing.
#
# Fifty-two names stood here until the R7 slice. Thirty-seven were deleted: the legacy email-form
# labels, the password-editor labels, the SSHBoss export prompt, the three orphaned preference keys and the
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
    # Read only by the dormant special-features screen; the sixth pass deleted the screen and
    # nothing reads this name now. The title and dialog messages the screen showed
    # (`settings_title_*`, `about_*_special_features`) are live elsewhere.
    "settings_key_clear_keystore",
    # The dormant screen's third row summary; present only in the base catalogue, never
    # translated — unlike its siblings, it has no locale families to keep.
    "settings_desc_enable_screenshot",
    # The pre-shared SSHBoss import asked for an inline Base64 `sessions.key`; the shared
    # `SshBossImportStrings` flow selects the key file and words its own prompt, so this base
    # name is read by nothing but the Kotlin sandbox stub.
    "sshboss_master_key_prompt",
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

# Read only by the native entry dialog, which is deleted.
#
# They stay in the base catalogue because several are *also* the word the shared form reuses
# (`label_counter`, `label_period`, the hints and the errors): the mapping from a shared field to
# an Android resource still names them, so deleting them from `values/` would fail the translation
# agreement test. Pruning them means changing that mapping and the 33 locale files together, which
# is its own slice.
ENTRY_DIALOG_WORDS = {
    "button_import_otp_uri",
    "error_invalid_entry",
    "error_invalid_otp_uri",
    "error_invalid_secret",
    "error_invalid_ssh_port",
    "hint_hidden_label",
    "hint_otp_uri",
    "hint_secure_note",
    "hint_ssh_host",
    "hint_ssh_password",
    "hint_ssh_port",
    "hint_ssh_private",
    "hint_ssh_public",
    "hint_ssh_username",
    "label_advanced",
    "label_algorithm",
    "label_counter",
    "label_digits",
    "label_hidden_label",
    "label_hidden_note",
    "label_period",
    "label_secret",
    "label_ssh_host",
    "label_ssh_password",
    "label_ssh_port",
    "label_ssh_public",
    "label_ssh_username",
    "label_type",
}


@functools.lru_cache(maxsize=None)
def base_names():
    names = set()
    for path in sorted((RES / "values").glob("*.xml")):
        names.update(re.findall(r'<string name="([a-z0-9_]+)"', path.read_text(encoding="utf-8")))
    return names


@functools.lru_cache(maxsize=None)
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


@functools.lru_cache(maxsize=None)
def resource_references():
    """`@string/NAME` mentions anywhere under `res`: arrays, layouts, menus, xml.

    This was the census's blind spot. A name used only from another resource — the first entry of
    `settings_entries_lang` is `@string/settings_lang_sys_default` — is read by the platform, never by
    Kotlin, so the scan called it dormant while a screen was already showing it in thirty locales.
    """
    names = set()
    for path in RES.rglob("*.xml"):
        names |= set(re.findall(r"@string/([a-z0-9_]+)",
                                path.read_text(encoding="utf-8", errors="ignore")))
    return names


@functools.lru_cache(maxsize=None)
def referenced_words():
    """Every identifier-shaped token the sources and the resources mention.

    A name counts as read when the token appears, which is what the word-boundary search asked before —
    as a set lookup this is the same answer without walking a multi-megabyte blob once per name. The
    `@string/` names are added as tokens; the resource files themselves are not scanned for identifiers,
    because a definition would then count as a reader of its own name.
    """
    blob = referenced_blob()
    return set(re.findall(r"[A-Za-z0-9_]+", blob)) | resource_references()


@functools.lru_cache(maxsize=None)
def unreferenced():
    words = referenced_words()
    return sorted(name for name in base_names() if name not in words)


@functools.lru_cache(maxsize=None)
def has_translation(name):
    pattern = 'name="' + re.escape(name) + '"'
    for directory in RES.glob("values-*"):
        for path in directory.glob("*.xml"):
            if re.search(pattern, path.read_text(encoding="utf-8")):
                return True
    return False


class UnreferencedStringCensusTest(unittest.TestCase):
    def test_no_name_became_unreferenced(self):
        pinned = set(DORMANT) | set(DEAD) | set(DEVICE_SUITE_ONLY) | ENTRY_DIALOG_WORDS
        self.assertEqual(sorted(set(unreferenced()) - pinned), [],
                         "a string name is read by nothing now; classify it and add it to a table")

    def test_no_pinned_name_came_back(self):
        pinned = set(DORMANT) | set(DEAD) | set(DEVICE_SUITE_ONLY) | ENTRY_DIALOG_WORDS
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
