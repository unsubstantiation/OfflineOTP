"""Guards for the one answer to "what does this stored preference token mean?".

Android trims a stored token and ignores case; the desktop read four display settings with
`Enum.valueOf`, which accepts only the exact spelling. An Android preferences document stores
`default`, `truncate`, `or` and `unsorted` — the lower-case values its list preferences and its
first-run defaults use — so importing one into the desktop reported those keys as *applied* and then
read the fallback. The card layout, label display, tag rule and sort order the user exported did not
move, and nothing said so.

`core` `PreferenceTokens` is the rule now, and both hosts call it: `Settings` for the six display
tokens (and, through `parseOrNull`, for the stored search-field list) and `VaultController` for its
four. The three Android reads that must not fall back silently — the encryption type, the auto-backup
mode and the default backup type — keep their own validated read on purpose, because answering
"password" for a corrupt encryption token would be a downgrade, not a default.

A guard failure means a host started parsing a stored token itself again, the shared rule started
depending on the default locale (the Turkish `single` → `SİNGLE` crash), or a reader that must stay
strict was loosened.
"""

import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
PARSER = ROOT / "core/src/main/kotlin/com/fairuniversal/offlineotp/Utilities/PreferenceTokens.kt"
SETTINGS = ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Utilities/Settings.kt"
CONTROLLER = ROOT / "desktop/src/main/kotlin/com/fairuniversal/offlineotp/desktop/control/VaultController.kt"
DESKTOP_TEST = (ROOT / "desktop/src/test/kotlin/com/fairuniversal/offlineotp/desktop/control"
                / "DesktopPreferenceTokenTest.kt")
RUN = ROOT / "scripts/kotlin-sandbox/run.sh"


class PreferenceTokenGuardTest(unittest.TestCase):
    def setUp(self):
        self.parser = PARSER.read_text()
        self.settings = SETTINGS.read_text()
        self.controller = CONTROLLER.read_text()

    def test_the_rule_is_one_shared_comparison_without_a_default_locale(self):
        self.assertIn("object PreferenceTokens", self.parser)
        self.assertIn("fun <T : Enum<T>> parse(values: Array<T>, raw: String?, fallback: T): T", self.parser)
        self.assertIn("fun <T : Enum<T>> parseOrNull(values: Array<T>, raw: String?): T?", self.parser)
        self.assertIn("value.name.equals(token, ignoreCase = true)", self.parser)
        self.assertIn("raw?.trim()", self.parser)
        # No uppercasing: that is what turned "single" into "SİNGLE" under a Turkish locale.
        self.assertNotIn("uppercase", self.parser)
        self.assertNotIn("Locale", self.parser)

    def test_android_reads_every_display_token_through_the_shared_rule(self):
        for getter, token in (("getSortMode", "Constants.SortMode.values()"),
                              ("getCardLayout", "Constants.CardLayouts.values()"),
                              ("getTagFunctionality", "Constants.TagFunctionality.values()"),
                              ("getLabelDisplay", "Constants.LabelDisplay.values()"),
                              ("getTapSingle", "Constants.TapMode.values()"),
                              ("getTapDouble", "Constants.TapMode.values()")):
            block = " ".join(self.settings.split("open fun %s(" % getter, 1)[1]
                             .split("open fun ", 1)[0].split())
            self.assertIn("PreferenceTokens.parse(%s" % token, block,
                          "%s does not use the shared parse" % getter)
            self.assertNotIn(".values().firstOrNull { it.name.equals(", block,
                             "%s parses the token itself" % getter)

    def test_the_stored_search_field_list_drops_unknown_tokens_through_the_shared_rule(self):
        self.assertIn("PreferenceTokens.parseOrNull(Constants.SearchIncludes.values(), value)", self.settings)

    def test_the_desktop_reads_its_four_settings_the_same_way(self):
        self.assertNotIn("valueOf(", self.controller,
                         "the desktop parses a stored token itself again")
        for reader, token in (("savedSortMode", "Constants.SortMode.values()"),
                              ("savedCardLayout", "Constants.CardLayouts.values()"),
                              ("savedTagFunctionality", "Constants.TagFunctionality.values()"),
                              ("savedLabelDisplay", "Constants.LabelDisplay.values()")):
            block = " ".join(self.controller.split("fun %s(" % reader, 1)[1]
                             .split("fun ", 1)[0].split())
            self.assertIn("PreferenceTokens.parse(", block,
                          "%s does not use the shared parse" % reader)
            self.assertIn(token, block, "%s must parse its own token type" % reader)

    def test_reads_that_must_not_fall_back_silently_stay_strict(self):
        # A corrupt encryption or backup-mode token must not become a permissive default.
        for getter in ("getEncryption", "getAutoBackupEncryptedSetting", "getDefaultBackupType"):
            block = self.settings.split("fun %s(" % getter, 1)[1].split("open fun ", 1)[0]
            self.assertIn("valueOf(", block,
                          "%s lost its strict read; an unreadable token must not become a default" % getter)

    def test_the_pinned_test_proves_the_import_case_and_the_cross_locale_case(self):
        test = DESKTOP_TEST.read_text()
        self.assertIn('putString(PreferencesExport.UI_CARD_LAYOUT, "full")', test)
        self.assertIn('putString(PreferencesExport.UI_SORT_MODE, "issuer")', test)
        self.assertIn('Locale("tr", "TR")', test)
        self.assertIn("PreferenceTokens.parseOrNull(Constants.SearchIncludes.values(), \"future\")", test)

    def test_the_sandbox_compiles_the_shared_rule(self):
        self.assertIn('"$KOTLIN_CORE/Utilities/PreferenceTokens.kt"', RUN.read_text())


if __name__ == "__main__":
    unittest.main()
