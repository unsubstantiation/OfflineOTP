"""The desktop's and the iPhone's preference catalogs state one vocabulary, so they must agree.

Both list the same `ui_*` keys, by hand, in two modules: `PreferencesExport.desktopCatalog` in `core`
and `IosPreferencesCodec.catalog` in `shared-domain`. A preference added to one and forgotten on the
other travels from one build and silently does nothing on the next, which reads as "the setting did
not restore".

The one difference is by fact, not by accident: the iPhone has no minimize-on-copy setting. It is
named here, so a second difference fails the guard instead of joining a list quietly.

These checks read text; they do not run Android, desktop or iOS.
"""
import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
CORE = ROOT / "jvm-adapters/src/main/kotlin/com/fairuniversal/offlineotp/Utilities/PreferencesExport.kt"
IOS = ROOT / "shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/IosPreferencesCodec.kt"

# Recorded differences: the iPhone stores none of these preferences, so it neither exports nor
# imports one. `ui_minimize_on_copy` predates the unified settings page; the rest arrived with it.
DESKTOP_ONLY = {
    "ui_minimize_on_copy",
    "ui_language",
    "ui_special_features",
    "ui_panic",
    "ui_backup_broadcasts",
    "ui_allow_screenshots",
    "ui_hide_in_app_switcher",
    "ui_block_accessibility",
    "ui_block_autofill",
    "ui_auto_unlock_after_autofill",
    "ui_backup_ask",
}

ENTRY = re.compile(r"Setting\(\s*([A-Z_0-9]+|\"[^\"]+\")\s*,\s*Kind\.(\w+)\)")
CONSTANT = re.compile(r'const val ([A-Z_0-9]+) = "([^"]+)"')
RULE = re.compile(r'PreferenceRule\("(ui_[a-z_]+)",\s*"(\w+)"\)')


def catalog_body(header):
    """The entries of the `listOf(...)` that follows [header], as (key, kind) pairs."""
    text = CORE.read_text(encoding="utf-8")
    constants = dict(CONSTANT.findall(text))
    body = text[text.index(header) + len(header):]
    body = body[:body.index("\n    )")]
    return [(constants.get(key, key.strip('"')), kind) for key, kind in ENTRY.findall(body)]


def desktop_catalog():
    return dict(catalog_body("val desktopCatalog: List<Setting> = listOf("))


def phone_catalog():
    return [key for key, _ in catalog_body("val catalog: List<Setting> = listOf(")]


def ios_catalog():
    return dict(RULE.findall(IOS.read_text(encoding="utf-8")))


class PreferenceCatalogTest(unittest.TestCase):
    def test_the_two_ui_catalogs_differ_only_where_recorded(self):
        desktop, ios = desktop_catalog(), ios_catalog()
        self.assertGreaterEqual(len(ios), 20, "the iPhone's catalog lost its keys")
        self.assertGreaterEqual(len(desktop), 20, "the desktop's catalog lost its keys")
        self.assertEqual(DESKTOP_ONLY, set(desktop) - set(ios),
                         "the desktop states a preference the iPhone's catalog does not")
        self.assertEqual(set(), set(ios) - set(desktop),
                         "the iPhone states a preference the desktop's catalog does not")

    def test_a_shared_key_keeps_one_kind(self):
        desktop, ios = desktop_catalog(), ios_catalog()
        for key in sorted(set(desktop) & set(ios)):
            self.assertEqual(desktop[key], ios[key],
                             f"{key} is {desktop[key]} on the desktop and {ios[key]} on the iPhone")

    def test_the_phone_declares_each_key_once(self):
        keys = phone_catalog()
        self.assertGreaterEqual(len(keys), 40, "the phone's catalog lost its keys")
        self.assertEqual([], sorted({key for key in keys if keys.count(key) > 1}),
                         "the phone's catalog declares a key twice")


if __name__ == "__main__":
    unittest.main()
