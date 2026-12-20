"""The shared storage-location dialog takes its words from the host.

Three hosts answer "where does this vault live" very differently, and each answer is right for its platform:
a portable folder with `-Dofflineotp.home` on the desktop, private app storage plus "move with encrypted
backups" on Android, a sandbox container on iOS. So `title` and `guidance` stay host overrides, and the value
supplies the portable-folder default.

The two headings ("Current data directory…", "Managed filenames…") were hardcoded English with no Android
resource at all, which is why a localized phone showed translated guidance paragraphs under English headings.

Two resources are reused rather than created: the title maps to `compose_storage_location` — the same text the
tools menu uses — and the guidance maps to the phone's own existing pair. Both are already translated.

What this does not prove: no Android build, no device, no Xcode, no desktop window. The Android dialog title is
still the shorter "Storage location" (passed by the host) while the shared default is "Portable storage
location"; nothing here decides which is right, and nothing renders the three guidance paragraphs at a real
dialog height in any language.
"""
import re
import unittest
from pathlib import Path
from host_sources import read_main_activity

ROOT = Path(__file__).resolve().parents[2]
VAULT = ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault"
STRINGS = VAULT / "StorageLocationStrings.kt"
DIALOG = VAULT / "StorageLocationDialog.kt"
MAPPER = ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/ui/AndroidStorageLocationStrings.kt"
HOST_VIEWS = ROOT / "ui-foundation/src/androidMain/kotlin/com/fairuniversal/offlineotp/ui/host/ComposeDialogViews.kt"
MAIN = read_main_activity()
SETTINGS = ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/SettingsActivity.kt"
DESKTOP = ROOT / "desktop-compose/src/main/kotlin/com/fairuniversal/offlineotp/desktop/compose/ComposeMain.kt"
IOS = ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/SharedPortableSurface.kt"
VALUES = ROOT / "app/src/main/res/values"

VISIBLE = re.compile(r'(?:Text|ForestTextAction)\(\s*(?:text\s*=\s*)?"', re.S)
PROSE = re.compile(r'"[A-Z][^"]{4,}"')
EXEMPT = {"guidance"}  # a per-platform list of paragraphs, asserted by resource name below


def field_names():
    """The value's members; the guidance constant that now lives in the same file has no annotated type."""
    return {line.strip()[4:line.strip().index(":")]
            for line in STRINGS.read_text(encoding="utf-8").splitlines()
            if line.strip().startswith("val ") and ":" in line}


def mapped():
    return dict(re.findall(r'(\w+) = res\.getString\(R\.string\.(\w+)',
                           MAPPER.read_text(encoding="utf-8")))


def resources():
    found = {}
    for path in sorted(VALUES.glob("*.xml")):
        for match in re.finditer(r'<string name="([a-z0-9_]+)"[^>]*>(.*?)</string>',
                                 path.read_text(encoding="utf-8"), re.S):
            found[match.group(1)] = match.group(2)
    return found


class StorageLocationStringsParityTest(unittest.TestCase):
    def test_every_plain_field_is_mapped_on_android(self):
        self.assertEqual(sorted(field_names() - EXEMPT), sorted(mapped()))

    def test_every_mapped_resource_exists(self):
        res = resources()
        self.assertEqual([], sorted("R.string.%s" % n for n in mapped().values() if n not in res))

    def test_the_plain_english_agrees_with_the_default(self):
        res = resources()
        defaults = dict(re.findall(r'val (\w+): String = "([^"]*)"',
                                   STRINGS.read_text(encoding="utf-8")))
        self.assertEqual([], sorted(f for f, n in mapped().items()
                                    if f in defaults and f not in EXEMPT and defaults[f] != res[n]))

    def test_the_guidance_is_the_phones_own_translated_pair(self):
        text = MAPPER.read_text(encoding="utf-8")
        self.assertIn("R.string.storage_location_guidance_private", text)
        self.assertIn("R.string.storage_location_guidance_backup", text)
        res = resources()
        self.assertNotIn(res["storage_location_guidance_backup"],
                         STRINGS.read_text(encoding="utf-8"))

    def test_the_title_reuses_the_tools_menu_name(self):
        self.assertEqual("compose_storage_location", mapped()["title"])

    def test_the_close_verb_reuses_the_generic_resource(self):
        self.assertEqual("compose_close", mapped()["close"])


class StorageLocationDialogTest(unittest.TestCase):
    def test_the_dialog_has_no_visible_literal(self):
        text = DIALOG.read_text(encoding="utf-8")
        self.assertEqual([], VISIBLE.findall(text))

    def test_the_only_prose_left_is_the_shared_guidance_constant(self):
        """The three paragraphs are the value's default, so they live with the value, not the dialog."""
        text = DIALOG.read_text(encoding="utf-8")
        self.assertEqual(0, len(PROSE.findall(text)))
        self.assertNotIn("DEFAULT_STORAGE_LOCATION_GUIDANCE", text)
        self.assertIn("val DEFAULT_STORAGE_LOCATION_GUIDANCE", STRINGS.read_text(encoding="utf-8"))

    def test_every_field_is_referenced(self):
        text = DIALOG.read_text(encoding="utf-8")
        self.assertEqual([], sorted(f for f in field_names() if "strings." + f not in text))

    def test_the_host_overrides_are_nullable_fallbacks(self):
        text = DIALOG.read_text(encoding="utf-8")
        self.assertIn("title: String? = null", text)
        self.assertIn("guidance: List<String>? = null", text)
        self.assertIn("title ?: strings.title", text)
        self.assertIn("(guidance ?: strings.guidance)", text)

    def test_every_host_carries_a_value(self):
        self.assertIn("private val strings: StorageLocationStrings",
                      HOST_VIEWS.read_text(encoding="utf-8"))
        for opener in (MAIN, SETTINGS):
            opener_text = opener if isinstance(opener, str) else opener.read_text(encoding="utf-8")
            self.assertIn("strings = AndroidStorageLocationStrings.of(this)", opener_text)
        self.assertIn("strings = storageLocationStrings", DESKTOP.read_text(encoding="utf-8"))
        self.assertIn("strings = storageLocationStrings", IOS.read_text(encoding="utf-8"))

    def test_the_android_openers_stopped_repeating_the_guidance(self):
        """The face now supplies that exact pair from the same resources; two copies could drift."""
        for opener in (MAIN, SETTINGS):
            text = opener if isinstance(opener, str) else opener.read_text(encoding="utf-8")
            start = text.index("StorageLocationComposeView(")
            call = text[start:start + 700]
            self.assertNotIn("storage_location_guidance_private", call)
            self.assertIn("title = getString(R.string.settings_title_storage_location)", call)


if __name__ == "__main__":
    unittest.main()
