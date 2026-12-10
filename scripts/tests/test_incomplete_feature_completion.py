"""Guards for three half-finished surfaces closed on 2026-11-06.

Each one was code that existed but did not reach the user as documented:

* **Android's removal prompt erased the entry's name when the label was blank.** The dialog asked
  *Are you sure you want to remove the account "%1$s"?* with `entry.getLabel()`, so an entry whose
  identity is its issuer — the normal case for a scanned account — asked to remove the account "".
  The desktop and iOS ask the shared question (`VaultDeletePrompt.question`), which
  falls back to the issuer; Android's now shares `Entry.privacyTitle()`, so all three name the entry
  the same way. The Apple store's own copy of the rule named no prompt and is gone.

* **iOS kept per-tag counts that no view showed.** `VaultStore.tagCounts(for:)` existed (and is
  used for `tags(for:)` ordering), but `TagStrip` rendered a bare `TagChip(title: tag)`, so the
  third client was the only one without the *tag (n)* decoration Android's drawer and the desktop
  filter panel have. The chip text is now built from the same counts.

* **Android's biometric wording was hard-coded strings, and two of them were dead resources.** The
  sentences lived as `BiometricWording` constants (untranslatable), while `biometric_prompt_title`,
  `biometric_prompt_subtitle` and `settings_toast_biometric_stale` sat unused in `res/values`. The
  wording now resolves through resources with the constants as the no-`Context` fallback, and the
  sentences that had no resource at all (wrong password, cancelled, locked out, the enable prompt)
  were added, so nothing a user reads is untranslatable any more.

The Android paths need a device (a live session, a shown dialog, a biometric prompt), so their shape
is pinned here; the iOS chip text and the Android fallback rule are also covered by the sandbox
check *the removal prompt names an entry the way every client does*.
"""
import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
ADAPTER = ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/View/AndroidVaultController.kt"
ENTRY = ROOT / "core/src/main/kotlin/com/fairuniversal/offlineotp/Database/Entry.kt"
BIOMETRIC = ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Utilities/BiometricKeyStore.kt"
AUTH = ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/AuthenticateActivity.kt"
SETTINGS_ACTIVITY = (
    ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/SettingsActivity.kt"
)
STRINGS_SETTINGS = ROOT / "app/src/main/res/values/strings_settings.xml"
STRINGS_AUTH = ROOT / "app/src/main/res/values/strings_auth.xml"
IOS_LIST = ROOT / "ios/App/Sources/ComposeVaultHost.swift"


def function_body(text, signature):
    """The body of a member function, ending at the next member-level closing brace."""
    start = text.index(signature)
    end = text.index("\n    }\n", start)
    return text[start:end]


class AndroidRemovalPromptNamesTheEntryTest(unittest.TestCase):
    def setUp(self):
        self.body = function_body(ADAPTER.read_text(encoding="utf-8"), "fun removeItem(")

    def test_the_prompt_uses_the_shared_identity_rule(self):
        self.assertIn("dialogs.delete(entry.privacyTitle(),", self.body)

    def test_a_blank_label_no_longer_prints_empty_quotes(self):
        # getLabel() is the raw field: blank for an entry identified by its issuer.
        self.assertNotRegex(self.body, re.compile(r"dialogs\.delete\(\s*entry\.getLabel\(\)"))

    def test_the_shared_rule_prefers_the_label_and_falls_back_to_the_issuer(self):
        entry = ENTRY.read_text(encoding="utf-8")
        self.assertIn("fun privacyTitle(): String = label.ifBlank { issuer }", entry)

    def test_the_other_clients_fall_back_to_the_issuer_too(self):
        surfaces = (ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/VaultOperationSurfaces.kt").read_text(encoding="utf-8")
        self.assertIn("val name = label.ifBlank { issuer }", surfaces)
        dialogs = (ROOT / "ui-model/src/jvmHostMain/kotlin/com/fairuniversal/offlineotp/ui/vault/VaultDialogs.kt").read_text(encoding="utf-8")
        self.assertIn("VaultDeletePrompt.question(name)", dialogs)


class IosDeletePromptHasNoCopyOfTheRuleTest(unittest.TestCase):
    """The Apple client's delete prompt is the shared surface, so its Swift copy named nothing.

    `VaultStore.displayName(_:)` documented itself as *the name a confirmation asks about*, but no
    confirmation called it: iOS shows the shared vault and deletes through the shared surface. It was
    kept alive only by its own store test, so the rule existed in four places while three were read —
    and the guards that compared them treated the dead copy as the iPhone's live behaviour.
    """

    def test_the_apple_store_no_longer_names_entries(self):
        store = (ROOT / "ios/App/Sources/VaultStore.swift").read_text(encoding="utf-8")
        self.assertNotIn("displayName(_ entry: Entry)", store)

    def test_no_swift_file_names_an_entry_for_a_prompt(self):
        for path in sorted((ROOT / "ios").rglob("*.swift")):
            text = path.read_text(encoding="utf-8")
            self.assertNotIn("VaultStore.displayName", text, path)
            self.assertNotIn("Are you sure you want to remove the account", text, path)

    def test_the_store_test_no_longer_calls_it(self):
        tests = (ROOT / "ios/App/Tests/VaultStoreTests.swift").read_text(encoding="utf-8")
        self.assertNotIn("displayName", tests)

    def test_the_host_deletes_through_the_shared_surface(self):
        # The iPhone's dialog is the shared one, and its text is the surface's own sentence.
        host = (ROOT / "ui-foundation/src/iosMain/kotlin/com/fairuniversal/offlineotp/ui/vault/PortableVaultViewController.kt").read_text(encoding="utf-8")
        self.assertIn('"delete" -> SharedVaultEntryDialog(', host)
        self.assertIn('deleteMessage = row("info")?.title ?: dialog.message,', host)
        self.assertNotIn("Are you sure you want to remove the account", host)


class SharedDeletePromptNamesTheEntryTheSameWayTest(unittest.TestCase):
    """The Compose delete surface had the opposite precedence to the phone's own prompt.

    `VaultOperationSurfaces.deleteEntry` named an entry by its issuer and fell back to the label, so
    the shared vault — the one all three hosts now render — asked to remove "GitHub" for an entry the
    phone's own dialog, `Entry.privacyTitle` and the Apple `displayName` call "alice". The label names
    the entry; a blank label falls back to the issuer.

    `:ui-contract` declares no dependencies, so the surface cannot import the entry module and has to
    spell the rule; this guard is what keeps the spellings in step.
    """

    def test_the_shared_surface_prefers_the_label(self):
        surfaces = (ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/VaultOperationSurfaces.kt").read_text(encoding="utf-8")
        self.assertIn("val name = label.ifBlank { issuer }", surfaces)
        self.assertNotIn("val name = issuer.ifEmpty { label }", surfaces)

    def test_the_phone_and_the_shared_surface_agree(self):
        self.assertIn("fun privacyTitle(): String = label.ifBlank { issuer }",
                      ENTRY.read_text(encoding="utf-8"))
        surfaces = (ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/VaultOperationSurfaces.kt").read_text(encoding="utf-8")
        self.assertLess(surfaces.index("val name = label.ifBlank { issuer }"),
                        surfaces.index('text.deleteQuestion(name)'))

    def test_the_surface_test_pins_the_order(self):
        pinned = (ROOT / "ui-model/src/desktopTest/kotlin/com/fairuniversal/offlineotp/ui/vault/VaultOperationSurfacesTest.kt").read_text(encoding="utf-8")
        self.assertIn("deleteConfirmationDoesNotInventAMissingEntryAndNamesItByTheLabel", pinned)
        self.assertIn('prompt("Issuer", "Account")', pinned)
        self.assertNotIn('UsesIssuerThenLabel', pinned)


class IosTagChipsShowCountsTest(unittest.TestCase):
    def setUp(self):
        self.list_view = IOS_LIST.read_text(encoding="utf-8")
        self.store = (ROOT / "ios/App/Sources/VaultStore.swift").read_text(encoding="utf-8")

    def test_the_chip_title_comes_from_the_shared_counts(self):
        self.assertIn("store.tags(for: store.category)", self.list_view)
        self.assertIn("store.tagCounts(for: store.category)[tag]", self.list_view)
        # The page decorates the chip from the shared count format now, so the phone's own
        # `if (count) "$tag ($count)" else tag` and the iPhone's read the same rule.
        self.assertIn("strings.countText(tag.label, tag.count)",
                      (ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/PortableVaultScreen.kt").read_text())

    def test_the_counts_count_each_entry_once_per_tag(self):
        self.assertIn("public func tagCounts(for category: EntryCategory) -> [String: Int]", self.store)
        self.assertIn("SharedEntryListAdapter.tagCounts(entries, category: category)", self.store)
        policy = (ROOT / "shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/EntryListPolicy.kt").read_text()
        self.assertIn("for (tag in unique(row.metadata.tags))", policy)
        self.assertIn("counts[key] = (counts[key] ?: 0) + 1", policy)

    def test_the_decoration_matches_the_other_clients(self):
        # The native CheckedTextView row is retired; the counts decoration lives in the shared
        # tags dialog now, which draws it for every Compose client.
        dialog = (ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/TagsDialog.kt")\
            .read_text(encoding="utf-8")
        self.assertIn('val label = if (count != null) "$tag ($count)" else tag', dialog)


class AndroidBiometricWordingIsTranslatableTest(unittest.TestCase):
    def setUp(self):
        self.biometric = BIOMETRIC.read_text(encoding="utf-8")
        self.strings = STRINGS_SETTINGS.read_text(encoding="utf-8")
        self.auth_strings = STRINGS_AUTH.read_text(encoding="utf-8")

    def test_every_sentence_has_a_resource(self):
        for name in ("settings_toast_biometric_wrong_password",
                     "settings_toast_biometric_cancelled",
                     "settings_toast_biometric_locked_out",
                     "settings_dialog_biometric_enable"):
            with self.subTest(resource=name):
                self.assertIn(f'<string name="{name}">', self.strings)

    def test_the_previously_unused_resources_now_resolve_through_the_wording(self):
        for resource in ("biometric_prompt_title", "biometric_prompt_subtitle",
                         "biometric_prompt_enable_subtitle"):
            with self.subTest(resource=resource):
                self.assertIn(f'<string name="{resource}">', self.auth_strings)
                self.assertIn(f"R.string.{resource}", self.biometric)
        self.assertIn("R.string.settings_toast_biometric_stale", self.biometric)

    def test_the_description_matches_the_constant_a_second_account_cannot_use_it(self):
        # The settings summary is what a user reads; the constant is the fallback copy of it.
        # `enableQuestion` is no longer a `const val`: it is the shared catalogue's sentence, so the
        # boundary the regex looks for is a plain `val`.
        constant = re.search(r"const val switchDetail =\s*(.*?)\n\s*(?:const )?val enableQuestion", self.biometric,
                             re.S).group(1)
        # The pieces carry their own spacing, exactly as the Kotlin concatenation does.
        expected = "".join(re.findall(r'"([^"]*)"', constant))
        resource = re.search(r'<string name="settings_desc_biometric">(.*?)</string>', self.strings, re.S)\
            .group(1)
        self.assertEqual(expected, resource)

    def test_prompts_are_built_from_the_localized_helper(self):
        localized = self.biometric.count("BiometricWording.localized(")
        self.assertGreaterEqual(localized, 5, "titles, subtitles and the cancel button are localized")
        self.assertIn("fun localized(context: Context, text: String): String", self.biometric)
        # No prompt left with a bare constant title.
        self.assertNotRegex(self.biometric, re.compile(r"\.setTitle\(BiometricWording\.(switchTitle|unlockTitle)\)"))

    def test_the_unlock_screen_and_settings_show_resources(self):
        auth = AUTH.read_text(encoding="utf-8")
        settings = SETTINGS_ACTIVITY.read_text(encoding="utf-8")
        self.assertIn("error.message(this)", auth)
        self.assertIn("R.string.settings_dialog_biometric_enable", settings)
        self.assertIn("R.string.settings_toast_biometric_wrong_password", settings)
        self.assertIn("R.string.settings_toast_biometric_locked_out", settings)
        self.assertIn("R.string.settings_toast_biometric_cancelled", settings)


if __name__ == "__main__":
    unittest.main()
