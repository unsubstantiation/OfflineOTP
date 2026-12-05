"""The contract layer must not be where a language is decided.

R10 of the shared-Compose audit: `ui-contract` renders no `Text("…")`, which is why the prose census —
scoped to `ui-foundation` — never looked at it. It builds sentences instead, and hands them to hosts
already finished. That is the reason a translated iPhone cannot exist: the only thing a translation could
be given is the English string.

Two tables, because there are two shapes and they are counted differently:

* `SURFACE_PROSE` counts the sentences handed to a row, section or surface — the text a screen shows.
  It is empty now, and that is the result rather than an omission: all five surfaces took a value
  (`PortableAutomaticBackupStrings`, `VaultLinScpStrings`, `VaultPreferenceStrings`,
  `VaultSettingsStrings`, `VaultOperationStrings`) and a `strings` property, so a host can translate
  them without a Kotlin change. A surface that builds its own sentence again fails below.
* `FILE_PROSE` counts every three-word literal in the module outside a `*Strings.kt` file, which is how
  the controller-shaped messages were found: `PortableVaultController.kt` alone held 135 of them
  ("Auto-lock settings updated.", "Quick unlock could not be enabled."). They were user-facing status text,
  not diagnostics, and they were invisible to the audit's first measurement because it only looked at
  constructor arguments. That file is at zero now — it reads `strings.<member>` from
  `VaultControllerStrings` — and it keeps its row so it cannot drift back. The catalogue itself is the
  one place in the module allowed to hold sentences, which is why `file_counts` skips `*Strings.kt`;
  `ControllerStringsTest` below keeps that file from becoming an empty gesture.

Both tables may only shrink, and a file that gains a literal fails: a new sentence in this module has to
arrive as a value, or the next audit has to argue for it here.

What this does not prove: no Android or Xcode build. The tables read text, so a sentence assembled by
concatenation or returned from a helper in another file is not counted.
"""
import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
CONTRACT = ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable"

STRING = re.compile(r'"((?:[^"\\]|\\.)*)"')
CONSTRUCTORS = ("PortableRow", "PortableSection", "PortableSurfaceState", "PortableField",
                "PortablePrompt", "PortableOption")
KEY_FIRST = {"PortableRow", "PortableSurfaceState"}

# Sentences handed to a row/section/surface, per file. Empty: every surface's wording lives in a
# `*Strings.kt` value now, and a literal reappearing there fails the file-level table.
SURFACE_PROSE = {}

# Every three-word literal in the module outside a `*Strings.kt` file, per file. This is the ledger that
# keeps the controller messages from growing while their migration is still ahead of us.
FILE_PROSE = {
    "AutoLockOptions.kt": 1,
    "PortableCardDetail.kt": 1,
    "PortableCardPresentation.kt": 4,
    "PortableCardText.kt": 1,
    "PortableCodeFormat.kt": 2,
    "PortableFileArrivalController.kt": 5,
    "PortableInputBounds.kt": 3,
    "PortableNewVaultRestoreController.kt": 10,
    "PortablePayloadImportController.kt": 8,
    "PortablePresentation.kt": 27,
    "PortableRekeyInput.kt": 7,
    "PortableVaultController.kt": 0,
    "PortableVectorDocument.kt": 4,
    "VaultDeletePrompt.kt": 1,
}


def strip_comments(text):
    text = re.sub(r"/\*.*?\*/", "", text, flags=re.S)
    return re.sub(r"//[^\n]*", "", text)


def is_prose(value):
    return len(value.split()) >= 3 and " " in value and not value.startswith("http")


def surface_counts():
    """file -> prose literals inside a Portable* constructor's argument list."""
    counts = {}
    for path in sorted(CONTRACT.glob("*.kt")):
        text = strip_comments(path.read_text(encoding="utf-8"))
        offsets = set()
        for match in re.finditer(r"\b(" + "|".join(CONSTRUCTORS) + r")\(", text):
            name = match.group(1)
            index = match.end()
            depth = 1
            while index < len(text) and depth:
                if text[index] == "(":
                    depth += 1
                elif text[index] == ")":
                    depth -= 1
                index += 1
            literals = [(match.end() + m.start(), m.group(1))
                        for m in string_matches(text[match.end():index - 1])]
            if name in KEY_FIRST and literals:
                literals = literals[1:]   # PortableRow's first argument is its key, not its text
            offsets.update(offset for offset, value in literals if is_prose(value))
        if offsets:
            counts[path.name] = len(offsets)
    return counts


def string_matches(text):
    for match in STRING.finditer(text):
        yield match


def file_counts():
    """file -> every prose literal in it, whatever position it sits in."""
    counts = {}
    for path in sorted(CONTRACT.glob("*.kt")):
        if path.name.endswith("Strings.kt"):
            continue
        text = strip_comments(path.read_text(encoding="utf-8"))
        found = sum(1 for match in STRING.finditer(text) if is_prose(match.group(1)))
        if found:
            counts[path.name] = found
    return counts


class SurfaceProseTest(unittest.TestCase):
    def test_no_surface_writes_its_own_sentences(self):
        unexpected = sorted(set(surface_counts()) - set(SURFACE_PROSE))
        self.assertEqual([], unexpected,
                         "a contract surface builds its own English; give it a value and a strings property")

    def test_no_surface_grew(self):
        actual = surface_counts()
        for name, expected in sorted(SURFACE_PROSE.items()):
            self.assertLessEqual(actual.get(name, 0), expected, name)

    def test_a_cleared_surface_stays_clear(self):
        # A migrated surface must not drift back into literals just because it left the table.
        actual = file_counts()
        for name in ("PortableAutomaticBackupSettings.kt", "VaultLinScpSurfaces.kt",
                     "VaultPreferenceSurfaces.kt", "VaultSettingsSurfaces.kt",
                     "VaultOperationSurfaces.kt"):
            self.assertEqual(0, actual.get(name, 0), name)


class FileProseTest(unittest.TestCase):
    def test_no_file_gained_a_literal(self):
        unexpected = sorted(set(file_counts()) - set(FILE_PROSE))
        self.assertEqual([], unexpected,
                         "the contract layer gained an English sentence; route it through a value")

    def test_no_file_grew(self):
        actual = file_counts()
        for name, expected in sorted(FILE_PROSE.items()):
            self.assertLessEqual(actual.get(name, 0), expected, name)

    def test_the_total_only_shrinks(self):
        self.assertLessEqual(sum(file_counts().values()), sum(FILE_PROSE.values()))

    def test_the_scan_sees_the_module(self):
        self.assertGreater(len(list(CONTRACT.glob("*.kt"))), 20)


CATALOGUE = CONTRACT / "VaultControllerStrings.kt"
CONTROLLER = CONTRACT / "PortableVaultController.kt"
MEMBER = re.compile(r"^    val (\w+)(?:: String|: \(Long\) -> String)? = ", re.M)
MESSAGE = re.compile(r'^    val (\w+): String = "((?:[^"\\]|\\.)*)"', re.M)
COUNTED = re.compile(r"^    val (\w+): \(Long\) -> String = \{ count ->", re.M)


def catalogue_members():
    return MEMBER.findall(strip_comments(CATALOGUE.read_text(encoding="utf-8")))


class ControllerStringsTest(unittest.TestCase):
    """The controller messages live in one value, and that value is a real one.

    A file at zero in `FILE_PROSE` proves only that the sentences left `PortableVaultController.kt`.
    These tests are the other half: that they arrived somewhere a host can replace, that the catalogue
    is a `data class` so a host can `copy` a translated one, and that no member is a placeholder that
    would silently render as nothing.
    """

    def test_the_controller_takes_its_messages_as_one_value(self):
        text = strip_comments(CONTROLLER.read_text(encoding="utf-8"))
        self.assertIn("var strings: VaultControllerStrings = VaultControllerStrings()", text)
        self.assertIn("strings.progressSaving", text)

    def test_the_catalogue_is_a_data_class(self):
        text = strip_comments(CATALOGUE.read_text(encoding="utf-8"))
        self.assertIn("data class VaultControllerStrings(", text)

    def test_every_message_the_controller_showed_is_named(self):
        members = catalogue_members()
        self.assertGreaterEqual(len(members), 116)
        self.assertEqual(len(members), len(set(members)), "two members share a name")

    def test_no_member_renders_as_nothing(self):
        text = CATALOGUE.read_text(encoding="utf-8")
        for member, value in MESSAGE.findall(text):
            self.assertTrue(value.strip(), member)
            self.assertNotIn(value.strip().upper(), {"TODO", "TBD", "FIXME"}, member)

    def test_the_counted_messages_are_functions(self):
        text = CATALOGUE.read_text(encoding="utf-8")
        self.assertEqual(sorted(["settingsImported", "mergedEntries", "restoredEntries"]),
                         sorted(COUNTED.findall(text)))


if __name__ == "__main__":
    unittest.main()
