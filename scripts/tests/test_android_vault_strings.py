"""The shared wording resolves the same code on every JVM host, against the app's translations.

`VaultStrings` (`:jvm-adapters`) carries English defaults so previews, tests and hosts without resources
render complete sentences — its own documentation said *"hosts therefore pass this value in (Android
from its string resources…)"*. That was never true: `MainActivity` hand-copied sixteen fields with
`.copy(...)` and the other seventy fell back to the English defaults, so every string the shared vault
screen shows was English while the app shipped thirty-two `values-*` translations that nothing read.
`AndroidVaultStrings.of(context)` exists now and maps every field onto the resources.

Since the settings/backups wording pass, the mapping lives in one place — `SharedVaultStrings`
(`:jvm-adapters`, jvmHostMain) — which every JVM host reads: Android through
`AndroidVaultStrings.of(context)` (a delegate that folds the activity's locale in) and the desktop
through the same resolver with the stored per-app override. The translated faces travel in
`ui-contract`'s `ComposeLocales.kt`, generated from the Android resources, so the words each host
renders are byte-for-byte the app's own translations. These guards keep it that way: a catalogue
field added without a resource fails here instead of silently reverting to English, a mapped
resource whose English text drifts from the default fails (that is how a translation starts meaning
something else), and no Android source may build the catalogue by hand again.

What this does not prove: the mapping is Kotlin for the Android host, which no gate in this sandbox
compiles, and nothing here renders a translated screen. The resource names, their English text and the
call sites are checked; the layout is not.
"""
import re
import unittest
from pathlib import Path
from host_sources import read_main_activity

ROOT = Path(__file__).resolve().parents[2]
CATALOGUE = ROOT / "jvm-adapters/src/main/kotlin/com/fairuniversal/offlineotp/ui/vault/VaultStrings.kt"
CARD_TEXT = ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/PortableCardText.kt"
CARD_STRINGS = ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/PortableCardStrings.kt"
VAULT_WORDING = ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/PortableVaultWording.kt"
MAPPER = ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/ui/AndroidVaultStrings.kt"
RESOLVER = ROOT / "jvm-adapters/src/main/kotlin/com/fairuniversal/offlineotp/ui/vault/SharedVaultStrings.kt"
COMPOSE_STRINGS = ROOT / "app/src/main/res/values/strings_compose.xml"
VALUES = ROOT / "app/src/main/res/values"
ANDROID_MAIN = ROOT / "app/src/main/kotlin"
IOS_HOST = ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/SharedPortableSurface.kt"

TABS = {
    "categoryOtp": "tab_otp", "categoryNotes": "tab_notes", "categoryKeys": "tab_ssh_keys",
    "categoryPasswords": "tab_passwords", "categoryEmail": "tab_email",
}


def catalogue_defaults():
    """field -> English text, resolving the shared constants the catalogue reuses."""
    # The words moved to `PortableCardStrings`; `PortableCardText.PIN_REQUIRED` and its two siblings are
    # getters onto it, so the constants still resolve to exactly the text the resource must match.
    words = dict(re.findall(r'val (\w+): String = "([^"]*)"', CARD_STRINGS.read_text(encoding="utf-8")))
    card = {"PIN_REQUIRED": words["pinRequired"], "COUNTER": words["counter"], "NO_CODE": words["noCode"]}
    # The page's words — the tag rule, the untagged chip — are stated once in `PortableVaultWording`
    # and the catalogue reads them there, so the resource has to match that statement.
    vault = dict(re.findall(r'const val (\w+): String = "([^"]*)"', VAULT_WORDING.read_text(encoding="utf-8")))
    defaults = {}
    text = CATALOGUE.read_text(encoding="utf-8")
    for match in re.finditer(
            r'val (\w+): String = (?:PortableCardText\.(\w+)|PortableVaultWording\.(\w+)|"([^"]*)")', text):
        field, const, shared, literal = match.groups()
        defaults[field] = card[const] if const else vault[shared] if shared else literal
    return defaults


def resources():
    """name -> (English text, defining file)."""
    found = {}
    for path in sorted(VALUES.glob("*.xml")):
        for match in re.finditer(r'<string name="([^"]+)"[^>]*>(.*?)</string>',
                                 path.read_text(encoding="utf-8"), re.S):
            found[match.group(1)] = (match.group(2), path.name)
    return found


def mapped_fields():
    text = RESOLVER.read_text(encoding="utf-8")
    return dict(re.findall(r'(\w+) = t\(locale, "([a-z0-9_]+)"\)', text))


class AndroidCatalogueIsCompleteTest(unittest.TestCase):
    def setUp(self):
        self.defaults = catalogue_defaults()
        self.mapped = mapped_fields()
        self.res = resources()

    def test_the_catalogue_has_fields_to_map(self):
        # Five sort names left the catalogue with the sort menu they named.
        # The tools-menu/settings words moved to VaultSettingsStrings (DV-08/C4); what remains
        # here is the vault screen's own catalogue, still completeness-checked against resources.
        self.assertGreater(len(self.defaults), 40, "the catalogue parser found too few fields")

    def test_every_catalogue_field_has_a_resource(self):
        self.assertEqual(sorted(self.defaults), sorted(self.mapped),
                         "a field was added to VaultStrings without a resource in AndroidVaultStrings")

    def test_every_mapped_resource_exists(self):
        for field, name in sorted(self.mapped.items()):
            self.assertIn(name, self.res, "%s maps to R.string.%s, which no values file defines" % (field, name))

    def test_the_english_text_agrees_with_the_catalogue(self):
        # A resource whose English drifts from the default is a translation that means something else.
        for field, name in sorted(self.mapped.items()):
            self.assertEqual(self.defaults[field], self.res[name][0], field)

    def test_the_period_format_is_translatable(self):
        self.assertIn('customPeriod = { seconds -> format(locale, "format_custom_period", seconds) ?: "$seconds s" }',
                      RESOLVER.read_text(encoding="utf-8"))
        self.assertEqual("%d s", self.res["format_custom_period"][0])

    def test_the_resolver_maps_every_format_sentence(self):
        resolver = RESOLVER.read_text(encoding="utf-8")
        for key in ("compose_code_description", "compose_code_previous_description", "compose_code_seconds"):
            self.assertIn(key, resolver)

    def test_the_android_face_delegates_to_the_shared_resolver(self):
        mapper = MAPPER.read_text(encoding="utf-8")
        self.assertIn("SharedVaultStrings.of(AndroidLocale.of(context))", mapper)
        self.assertNotIn("R.string.", mapper)
        locale = ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/ui/AndroidLocale.kt"
        self.assertIn("configuration.locales?.get(0)?.toLanguageTag()", locale.read_text(encoding="utf-8"))

    def test_the_tab_labels_come_from_resources_too(self):
        # The list has no order to name: the user moves rows by hand, so a `sortTitle` field would be
        # a control with nothing behind it. Only the tabs reach the mapper.
        for field, name in sorted(TABS.items()):
            self.assertEqual(name, self.mapped.get(field), field)
            self.assertEqual(self.defaults[field], self.res[name][0], field)


class TheHostsUseTheMapperTest(unittest.TestCase):
    def test_the_mapper_is_the_only_place_the_catalogue_is_built(self):
        for path in sorted(ANDROID_MAIN.rglob("*.kt")):
            if path == MAPPER:
                continue  # the mapper is where the catalogue is built
            text = path.read_text(encoding="utf-8")
            self.assertNotIn("VaultStrings()", text, path)
            self.assertNotIn("VaultStrings.English", text, path)
            self.assertNotIn("VaultStrings(\n", text, path)

    def test_the_vault_screen_and_the_tools_menu_ask_the_mapper(self):
        activity = read_main_activity()
        self.assertIn("val strings = AndroidVaultStrings.of(this)", activity)
        # One mapper call feeds the frame and the tools bar it draws; the old tools dialog that
        # copied the bundle is gone, so there is no second, hand-edited copy to drift.
        self.assertEqual(1, activity.count("AndroidVaultStrings.of(this)"))
        self.assertNotIn("AndroidVaultStrings.of(this).copy(", activity)
        # The hand-copied sixteen-field list is gone.
        self.assertNotIn("copyContent = getString(R.string.compose_copy_content)", activity)
        self.assertNotIn('"Timestamp backup filenames: On"', activity)

    def test_the_backup_timestamp_label_is_a_resource(self):
        mapper = MAPPER.read_text(encoding="utf-8")
        self.assertIn("SharedVaultStrings.backupTimestamp(AndroidLocale.of(context), enabled)", mapper)
        resolver = RESOLVER.read_text(encoding="utf-8")
        self.assertIn("fun backupTimestamp(locale: String?, enabled: Boolean): String", resolver)
        self.assertIn("compose_backup_timestamp_on", resolver)
        self.assertIn("compose_backup_timestamp_off", resolver)
        compose = COMPOSE_STRINGS.read_text(encoding="utf-8")
        self.assertIn('<string name="compose_backup_timestamp_on">Timestamp backup filenames: On</string>',
                      compose)
        self.assertIn('<string name="compose_backup_timestamp_off">Timestamp backup filenames: Off</string>',
                      compose)


class TheSharedStringsFileTest(unittest.TestCase):
    def test_it_declares_no_name_twice(self):
        names = re.findall(r'<string name="([a-z0-9_]+)"', COMPOSE_STRINGS.read_text(encoding="utf-8"))
        self.assertEqual(sorted(names), sorted(set(names)))

    def test_every_new_name_is_prefixed_or_an_existing_shared_one(self):
        # `compose_*` names belong to the shared layer; the rest were already Android's own.
        names = [name for name in re.findall(r'<string name="([^"]+)"', COMPOSE_STRINGS.read_text(encoding="utf-8"))
                 if re.fullmatch(r"[a-z0-9_]+", name)]
        self.assertGreater(len(names), 40)
        for name in names:
            self.assertTrue(name.startswith("compose_"), name)

    def test_the_file_is_translatable(self):
        self.assertTrue(COMPOSE_STRINGS.name.endswith(".xml"))
        self.assertIn("values-<lang>/strings_compose.xml", COMPOSE_STRINGS.read_text(encoding="utf-8"))
        # Android only picks values-<lang>/strings_compose.xml up; the English file must stay in values/.
        self.assertEqual("values", COMPOSE_STRINGS.parent.name)


class HostsWithoutResourcesSaySoTest(unittest.TestCase):
    """The iPhone renders portable state; the JVM hosts read the shared catalogue."""

    def test_the_catalogue_keeps_english_defaults(self):
        catalogue = CATALOGUE.read_text(encoding="utf-8")
        self.assertIn("val English: VaultStrings = VaultStrings()", catalogue)
        self.assertIn("Hosts therefore pass this value in", catalogue)

    def test_ios_renders_portable_state_not_the_catalogue(self):
        # The iPhone's strings arrive inside the portable state the Swift host builds, so localising
        # them is part of the iOS cutover, not of this mapper.
        self.assertNotIn("VaultStrings", IOS_HOST.read_text(encoding="utf-8"))


if __name__ == "__main__":
    unittest.main()
