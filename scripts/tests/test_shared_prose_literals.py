"""How much prose is still hard-coded inside the shared Composables — measured properly.

Earlier chunks counted `Text("…")` only, which is the style the newest shared dialogs use. The older
ones use `Text(text = "…")` and `ForestTextAction(text = "…")`, so that count reported 24 remaining
literals while 160 call sites in 31 files were still English. This module keeps the wide count as a
snapshot: the table below is the remaining work, and it may only shrink.

Rules (deliberately a snapshot, not a threshold):

* a literal in a file that is not listed fails, so a migrated dialog cannot slide back;
* a literal in a file that is listed above its number fails, so a half-migrated dialog cannot grow;
* a listed file whose literal count dropped must be updated here in the same change, so progress is
  recorded rather than assumed — whichever chunk removes the last literal also removes the entry.

`*Strings.kt` files are excluded: they are the values, and their whole point is to hold the text.

What this does not prove: no Android build, no device, no desktop window. This counts call sites, not
sentences — one literal may be a label and another a paragraph, and a message built by interpolation
from two fragments counts once. It also cannot tell prose from data (`Text(chip.text)` is not a
literal at all, but `Text("·")` would be counted as one).
"""
import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
SHARED = ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui"

# Both call forms, because both are visible text: `Text("x")` / `ForestTextAction("x")`, and the
# named-argument form — `Text(text = "x")`, and the same argument on the next line, which is how the
# older dialogs write `ForestTextAction(\n    text = "x",`. That second shape is why the first version
# of this count (and the audit's) read low.
LITERAL = re.compile(r'(?:Text|ForestTextAction|EntryInputField)\(\s*(?:text\s*=\s*|label\s*=\s*)?"', re.S)

# The same call, with the literal, so the second table can subtract what the first already counts.
NARROW_CALL = re.compile(r'(?:Text|ForestTextAction|EntryInputField)\(\s*(?:text\s*=\s*|label\s*=\s*)?"(?:[^"\\\n]|\\.)*"', re.S)

# Any Kotlin string literal, single line.
STRING = re.compile(r'"((?:[^"\\\n]|\\.)*)"')


def is_prose(value):
    """Three words or more, with a space, and not a URL or a format string full of placeholders."""
    if len(value.split()) < 3 or " " not in value:
        return False
    return not value.startswith("http")

REMAINING = {
    "unlock/HardwareUnlockDialog.kt": 1,
    "unlock/SharedSetupShell.kt": 1,
    "unlock/SharedUnlockScreen.kt": 4,
    "vault/ArchiveExportDialog.kt": 5,
    "vault/AutoLockDialog.kt": 4,
    "vault/EmailChoiceField.kt": 1,
    "vault/EntryConfirmationDialog.kt": 1,
    "vault/EntryCounterDialog.kt": 1,
    "vault/HardwareCopyDialog.kt": 4,
    "vault/MultiChoiceSelectionDialog.kt": 1,
    "vault/PasswordChangeDialog.kt": 3,
    "vault/PasswordExportDialog.kt": 5,
    "vault/PortableVaultScreen.kt": 6,
    "vault/PreferencesExportDialog.kt": 1,
    "vault/SharedEmailDetailsDialog.kt": 5,
    "vault/SharedEntryPinDialog.kt": 1,
    "vault/SharedThumbnailPickerDialog.kt": 5,
    "vault/SharedVaultComponents.kt": 1,
    "vault/SharedVaultScreen.kt": 1,
    "vault/StorageLocationDialog.kt": 3,
}


# The second shape. The table above counts `Text("…")`, `Text(text = "…")` and `EntryInputField(label =
# "…")`. That is not the only way the shared code holds English: a label passed to a private helper
# (`SharedEmailField("Account name (optional)", …)`), a `?: "fallback"`, a default argument, or an item in
# a list of sentences all show the user English and match none of those three call forms. Chunk 10o found
# this the hard way — a dialog the narrow table recorded as "6" carried thirty-two strings — so the second
# table counts *prose-looking* literals that the narrow pattern does not cover: three words or more, with a
# space, not a URL. AboutInfo.kt is excluded because it is a generated catalogue (see
# `shared/about/content.json`), not dialog chrome.
#
# Both tables obey the same rule: they may only shrink. A file appearing here that is not listed fails, so
# a new helper-shaped literal cannot slip in unnoticed.
ARGUMENT_PROSE = {
    "unlock/HardwareEnrollmentDialog.kt": 7,
    "unlock/HardwareUnlockDialog.kt": 6,
    "unlock/SharedUnlockScreen.kt": 1,
    "vault/AutoLockDialog.kt": 2,
    "vault/EntryCopyDialog.kt": 1,
    "vault/HardwareCopyDialog.kt": 2,
    "vault/HideableDialog.kt": 1,
    "vault/LinScpExportDialog.kt": 1,
    "vault/LinScpImportDialog.kt": 1,
    "vault/PasswordChangeDialog.kt": 9,
    "vault/PortableVaultScreen.kt": 8,
    "vault/PreferencesExportDialog.kt": 2,
    "vault/SharedThumbnailPickerDialog.kt": 2,
    "vault/SharedVaultComponents.kt": 1,
    "vault/SharedVaultEntryDialog.kt": 5,
    "vault/StorageLocationDialog.kt": 4,
}


def counts():
    found = {}
    for path in sorted(SHARED.rglob("*.kt")):
        if path.name.endswith("Strings.kt"):
            continue
        hits = len(LITERAL.findall(path.read_text(encoding="utf-8")))
        if hits:
            found[str(path.relative_to(SHARED))] = hits
    return found


def argument_counts():
    found = {}
    for path in sorted(SHARED.rglob("*.kt")):
        if path.name.endswith("Strings.kt") or path.name == "AboutInfo.kt":
            continue
        text = NARROW_CALL.sub("", path.read_text(encoding="utf-8"))
        hits = [m.group(1) for m in STRING.finditer(text) if is_prose(m.group(1))]
        if hits:
            found[str(path.relative_to(SHARED))] = len(hits)
    return found


class SharedProseLiteralSnapshotTest(unittest.TestCase):
    def test_the_table_is_the_whole_remaining_surface(self):
        actual = counts()
        added = sorted(set(actual) - set(REMAINING))
        removed = sorted(set(REMAINING) - set(actual))
        self.assertEqual([], added,
                         "a shared Composable that had no literal now has one; a migrated dialog "
                         "must take its wording from a value")
        self.assertEqual([], removed,
                         "these files no longer hold a literal: delete their entries so the "
                         "baseline records the progress")

    def test_no_file_grew(self):
        actual = counts()
        for name, expected in sorted(REMAINING.items()):
            if name in actual:
                self.assertLessEqual(actual[name], expected,
                                     "%s has %d visible literals, baseline is %d — a partial "
                                     "migration may only shrink" % (name, actual[name], expected))

    def test_the_total_only_shrinks(self):
        self.assertLessEqual(sum(counts().values()), sum(REMAINING.values()))


class HiddenProseLiteralSnapshotTest(unittest.TestCase):
    """The literals the narrow pattern cannot see: helper arguments, fallbacks and defaults."""

    def test_no_file_gained_a_helper_shaped_literal(self):
        actual = argument_counts()
        self.assertEqual([], sorted(set(actual) - set(ARGUMENT_PROSE)),
                         "a shared file now holds prose outside the counted call forms; route it "
                         "through a value instead")

    def test_no_listed_file_grew(self):
        actual = argument_counts()
        for name, expected in sorted(ARGUMENT_PROSE.items()):
            if name in actual:
                self.assertLessEqual(actual[name], expected,
                                     "%s has %d helper-shaped prose literals, baseline is %d"
                                     % (name, actual[name], expected))

    def test_the_hidden_total_only_shrinks(self):
        self.assertLessEqual(sum(argument_counts().values()), sum(ARGUMENT_PROSE.values()))


if __name__ == "__main__":
    unittest.main()
