"""Every Android string is read by something.

The scan is a word match over Kotlin, layouts, menus, Swift and the shared modules, plus `@string/NAME`
references between resources: `settings_entries_lang` opens with `@string/settings_lang_sys_default`,
which the platform reads and Kotlin never names. It cannot see a name assembled by concatenation.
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

# Names only the Android device suite reads. The production scan cannot see `androidTest`, so a name
# pinned here must still have a reader there.
DEVICE_SUITE_ONLY = set()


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


class UnreferencedStringCensusTest(unittest.TestCase):
    def test_every_base_name_is_read(self):
        self.assertEqual([], sorted(set(unreferenced()) - DEVICE_SUITE_ONLY),
                         "a string name is read by nothing; delete it with its translations")

    def test_the_locales_define_no_name_the_base_catalogue_lacks(self):
        for path in sorted(RES.glob("values-*/*.xml")):
            names = set(re.findall(r'<string name="([a-z0-9_]+)"', path.read_text(encoding="utf-8")))
            self.assertEqual([], sorted(names - base_names()), str(path.relative_to(ROOT)))

    def test_the_device_suite_names_are_still_read_there(self):
        blob = device_suite_blob()
        self.assertEqual([], sorted(name for name in DEVICE_SUITE_ONLY
                                    if not re.search(r"\b" + re.escape(name) + r"\b", blob)))


if __name__ == "__main__":
    unittest.main()
