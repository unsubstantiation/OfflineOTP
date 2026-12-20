"""Every client defaults to all offered search fields: labels and issuers.

Removed tag fields must not return through a platform resource or fallback catalog.
"""

import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
CONSTANTS = ROOT / "jvm-adapters/src/main/kotlin/com/fairuniversal/offlineotp/Utilities/Constants.kt"
SETTINGS = ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Utilities/Settings.kt"
APP_PREFERENCES = ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Utilities/AppPreferences.kt"
SETTINGS_XML = ROOT / "app/src/main/res/values/settings.xml"
PREFERENCES_XML = ROOT / "app/src/main/res/xml/preferences.xml"
VAULT_STATE = ROOT / "ui-model/src/jvmHostMain/kotlin/com/fairuniversal/offlineotp/ui/vault/VaultUiState.kt"
DESKTOP_CONTROLLER = ROOT / "desktop/src/main/kotlin/com/fairuniversal/offlineotp/desktop/control/VaultController.kt"
APPLE_STORE = ROOT / "ios/App/Sources/VaultStore.swift"
SANDBOX = ROOT / "scripts/kotlin-sandbox/Checks.kt"


def array(name: str, text: str) -> list[str]:
    """The items of the `<string-array name=...>` block, in document order."""
    block = re.search(
        r'<string-array name="%s"[^>]*>(.*?)</string-array>' % re.escape(name), text, re.S)
    assert block, "missing string-array %s" % name
    return re.findall(r"<item>([^<]*)</item>", block.group(1))


class SearchFieldDefaultsTest(unittest.TestCase):
    def setUp(self):
        self.constants = CONSTANTS.read_text()
        self.settings = SETTINGS.read_text()
        self.app_preferences = APP_PREFERENCES.read_text()
        self.resources = SETTINGS_XML.read_text()

    def catalog(self) -> list[str]:
        """The field catalog the rest of the code is allowed to trust."""
        block = re.search(r"enum class SearchIncludes\s*\{(.*?)\}", self.constants, re.S)
        self.assertIsNotNone(block, "Constants.SearchIncludes is gone")
        names = [name.strip() for name in block.group(1).replace("\n", " ").split(",")]
        return [name for name in names if name]

    def test_the_catalog_is_the_lower_case_tokens_the_preferences_store(self):
        # Both hosts store the enum's own name and parse it case-insensitively; the Android
        # multi-select's entry values are the lower-case spelling of the same tokens.
        self.assertEqual(["LABEL", "ISSUER"], self.catalog())
        self.assertEqual([name.lower() for name in self.catalog()],
                         array("settings_values_search_includes", self.resources))

    def test_a_fresh_vault_searches_every_field_the_settings_screen_offers(self):
        defaults = array("settings_defaults_search_includes", self.resources)
        self.assertEqual(array("settings_values_search_includes", self.resources), defaults,
                         "the first-run search must cover every field the screen offers")
        self.assertEqual([name.lower() for name in self.catalog()], defaults,
                         "the first-run search must cover the whole catalog")

    def test_the_preference_screen_takes_that_array_as_its_default(self):
        self.assertIn('android:defaultValue="@array/settings_defaults_search_includes"',
                      PREFERENCES_XML.read_text())

    def test_the_reader_derives_the_default_from_the_catalog(self):
        # The reading default is the catalog, not a resource copy of it: this is what answers when
        # the key is absent, and it was the shorter list that made a fresh phone miss tag searches.
        self.assertNotIn("R.array.settings_defaults_search_includes", self.settings,
                         "Settings.getSearchValues reads a resource copy again")
        self.assertIn("Constants.SearchIncludes.values().map { it.name.lowercase() }", self.settings)

    def test_first_run_seeding_writes_the_array_that_is_pinned_to_the_catalog(self):
        # AppPreferences writes preferences.xml's own default, so the screen and the stored value
        # cannot disagree; test_a_fresh_vault_searches_every_field_the_settings_screen_offers and
        # test_the_catalog_is_the_lower_case_tokens_the_preferences_store pin that array to the
        # catalog, which is what keeps the two spellings equivalent.
        self.assertIn(
            "putStringSet(R.string.settings_key_search_includes, "
            "context.resources.getStringArray(R.array.settings_defaults_search_includes).toSet())",
            self.app_preferences)

    def test_an_unreadable_or_empty_stored_selection_still_covers_every_field(self):
        self.assertIn("return values.ifEmpty { Constants.SearchIncludes.values().toList() }",
                      self.settings)

    def test_the_shared_filter_and_the_desktop_fallback_cover_every_field(self):
        state = VAULT_STATE.read_text()
        self.assertIn(
            "val DEFAULT_SEARCH_INCLUDES: List<Constants.SearchIncludes> = "
            "Constants.SearchIncludes.values().toList()", state,
            "the shared default filter must be the catalog, not a shorter list")
        controller = DESKTOP_CONTROLLER.read_text()
        self.assertIn("Constants.SearchIncludes.values().toList()", controller,
                      "the desktop fallback must stay every field")

    def test_the_apple_host_falls_back_to_every_field(self):
        store = APPLE_STORE.read_text()
        self.assertIn("private static func storedSearchIncludes", store)
        self.assertIn("VaultPreferenceSurfaces().storedSearchFields(raw: raw)", store)
        rules = (ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/VaultPreferenceSurfaces.kt").read_text()
        self.assertIn(".ifEmpty { SEARCH_FIELDS.toList() }", rules)

    def test_the_sandbox_sees_the_same_array_it_used_to_disagree_with(self):
        sandbox = SANDBOX.read_text()
        self.assertIn(
            'R.array.settings_defaults_search_includes -> arrayOf("label", "issuer")', sandbox,
            "the sandbox resource stub must mirror the shipped array")
        self.assertIn("a fresh vault must search every field the settings screen offers", sandbox)


if __name__ == "__main__":
    unittest.main()
