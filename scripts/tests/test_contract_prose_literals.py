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
from collections import Counter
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

# Literals that are allowed to stay, with the reason, per file. Each entry is (how many, why). A literal
# that is not named here fails: the point of the table is that every remaining English word in this module
# has been looked at and argued for, rather than counted.
JUSTIFIED = {
    "PortablePresentation.kt": {
        "PortableCard(index=$index, revealed=$revealed, hasCode=$hasCode, pinRequired=$pinRequired)": (
            1, "a debug `toString` diagnostic; no host renders it"),
        "PortableVaultState(tabs=${tabs.size}, cards=${cards.size}, hasQuery=${query.isNotEmpty()})": (
            1, "a debug `toString` diagnostic; no host renders it"),
        "Kotlin Standard Library & kotlinx-coroutines": (1, "a dependency name in the About library table"),
        "JetBrains Compose Multiplatform & AndroidX Compose": (1, "a dependency name in the About library table"),
        "ZXing (Zebra Crossing)": (1, "a dependency name in the About library table"),
        "Yubico YubiKit Swift 1.5.0": (1, "a dependency name in the About library table"),
        "Apple SwiftLog 1.17.2": (1, "a dependency name in the About library table"),
        "Apache License 2.0": (6, "a licence name; every host prints the licences as published"),
        "Android, Desktop, iOS": (2, "a platform list, the same in every language"),
        "Android, Desktop, iOS (QR matrix encoding & decoding)": (1, "a platform list with the component's scope"),
        "Android, Desktop (OATH & FIDO2 hardware keys)": (1, "a platform list with the component's scope"),
        "iOS (native NFC / USB-C OATH and WebAuthn PRF)": (1, "a platform list with the component's scope"),
        "iOS (YubiKit logging interface; SDK log output disabled)": (1, "a platform list with the component's scope"),
    },
    "VaultCountLabel.kt": {
        # The vault's count sentence. It holds no English word: two numbers and the noun the host
        # passes in, which is why it can live in this module at all — and why the iPhone, whose
        # framework exports this module and not `ui-model`, can stop building a second copy of it.
        # `"$shown $entries"` needs no entry: two words is not prose by this census's own rule.
        "$shown / $total $entries": (1, "the filtered count: two numbers and the host's own noun"),
    },
    "PortableInputBounds.kt": {
        "Warning: You should only make edits if you know what you are doing and that it will work. ": (
            1, "the SSH editor warning; already the default of three `*Strings` values a host overrides"),
        "No changes you make here will be reflected on your server, If you make a mistake in edits ": (
            1, "the same warning, second fragment of one concatenated paragraph"),
        "you may disable your ability to connect, there is no edit history, edits are not recoverable": (
            1, "the same warning, third fragment of one concatenated paragraph"),
    },
}

# Unnamed literals still allowed per file. Empty: every literal left in the module is in `JUSTIFIED`.
FILE_PROSE = {}


def strip_comments(text):
    """Remove comments, char literals and raw strings, none of which is a sentence a host renders.

    The char literals are the ones that mattered. `PortableVectorDocument` decides whether an attribute
    value is quoted with `quote != '"'`, and a scan that only knows about double quotes reads that `"`
    as the start of a literal and swallows forty lines of code as one "sentence" — which is where the
    four `PortableVectorDocument` hits in the previous audit came from. That was the census's error, not
    the file's; a char literal holds exactly one character, so `'...'` is removed before the scan.
    """
    text = re.sub(r'""".*?"""', '""', text, flags=re.S)
    text = re.sub(r"'(?:[^'\\\n]|\\.)'", "''", text)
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


# The module's word catalogues: files whose whole job is to hold the sentences a host reads, so a
# literal in one is the point rather than a leak. `*Strings.kt` is the general case; the page's own
# three tag-rule sentences, the untagged chip and the two card stand-ins are rules as well as words
# (`PortableVaultWording.tagRule`, `counted`, `cardTitle`), which is why they sit beside them.
CATALOGUE_FILES = {"PortableVaultWording.kt"}


def literals_by_file():
    """file -> Counter of every prose literal in it, whatever position it sits in."""
    found = {}
    for path in sorted(CONTRACT.glob("*.kt")):
        if path.name.endswith("Strings.kt") or path.name in CATALOGUE_FILES:
            continue
        text = strip_comments(path.read_text(encoding="utf-8"))
        counted = Counter(match.group(1) for match in STRING.finditer(text) if is_prose(match.group(1)))
        if counted:
            found[path.name] = counted
    return found


def all_counts():
    """file -> every prose literal, named or not."""
    return {name: sum(counted.values()) for name, counted in literals_by_file().items()}


def file_counts():
    """file -> prose literals with no entry in `JUSTIFIED`, i.e. the ones nothing has argued for."""
    unnamed = {}
    for name, counted in literals_by_file().items():
        justified = Counter({text: count for text, (count, _) in JUSTIFIED.get(name, {}).items()})
        left = counted - justified
        if left:
            unnamed[name] = sum(left.values())
    return unnamed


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
                     "VaultOperationSurfaces.kt", "PortableCardText.kt", "PortableCardDetail.kt",
                     "PortableCardPresentation.kt", "PortableCodeFormat.kt", "VaultDeletePrompt.kt"):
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
        # 24 = the literals `JUSTIFIED` argues for. Add a sentence, and this fails before the table can
        # grow to accommodate it. The last two are `VaultCountLabel`'s: numbers and the host's noun,
        # no English word, which is what makes the rule shareable with a host that cannot reach
        # `ui-model`.
        self.assertLessEqual(sum(all_counts().values()), 24)

    def test_every_remaining_literal_is_named(self):
        # Both directions: a new literal is unnamed, and an entry whose literal is gone is a stale
        # justification that would otherwise hide the next one.
        for name, counted in sorted(literals_by_file().items()):
            justified = Counter({text: count for text, (count, _) in JUSTIFIED.get(name, {}).items()})
            self.assertEqual({}, dict(counted - justified), f"{name} has a literal no one argued for")
            self.assertEqual({}, dict(justified - counted), f"{name} justifies a literal that is gone")

    def test_every_justification_says_why(self):
        for name, entries in sorted(JUSTIFIED.items()):
            for text, (count, reason) in sorted(entries.items()):
                self.assertGreaterEqual(count, 1, text)
                self.assertGreaterEqual(len(reason.split()), 4,
                                        f"{name}: {text!r} is justified in fewer than four words")

    def test_the_scan_sees_the_module(self):
        self.assertGreater(len(list(CONTRACT.glob("*.kt"))), 20)


CATALOGUE = CONTRACT / "VaultControllerStrings.kt"
CONTROLLER = CONTRACT / "PortableVaultController.kt"
MEMBER = re.compile(r"^    val (\w+)", re.M)
MESSAGE = re.compile(r'^    val (\w+): String = "((?:[^"\\]|\\.)*)"', re.M)
COUNTED = re.compile(r"^    val (\w+): \([^)]*\) -> String = \{", re.M)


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
        self.assertGreaterEqual(len(members), 139)
        self.assertEqual(len(members), len(set(members)), "two members share a name")

    def test_no_member_renders_as_nothing(self):
        text = CATALOGUE.read_text(encoding="utf-8")
        for member, value in MESSAGE.findall(text):
            self.assertTrue(value.strip(), member)
            self.assertNotIn(value.strip().upper(), {"TODO", "TBD", "FIXME"}, member)

    def test_the_counted_messages_are_functions(self):
        text = CATALOGUE.read_text(encoding="utf-8")
        self.assertEqual(sorted(["mergedEntries", "newVaultPasswordRange", "passwordTooLong",
                                 "passwordTooShort", "restoredEntries", "settingsImported"]),
                         sorted(COUNTED.findall(text)))


if __name__ == "__main__":
    unittest.main()
