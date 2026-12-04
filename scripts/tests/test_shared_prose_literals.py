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

# Both call forms, because both are visible text: `Text("x")` / `ForestTextAction("x")` and the
# named-argument form the older dialogs use.
LITERAL = re.compile(r'(Text\(text = "|Text\("|ForestTextAction\(text = "|ForestTextAction\(")')

REMAINING = {
    "unlock/HardwareTransportDialog.kt": 7,
    "unlock/HardwareUnlockDialog.kt": 1,
    "unlock/SharedSetupShell.kt": 1,
    "unlock/SharedUnlockScreen.kt": 4,
    "vault/AboutDialog.kt": 10,
    "vault/ArchiveExportDialog.kt": 5,
    "vault/AutoLockDialog.kt": 3,
    "vault/CameraCaptureDialog.kt": 6,
    "vault/EmailChoiceField.kt": 1,
    "vault/EmailImportDialog.kt": 6,
    "vault/EntryConfirmationDialog.kt": 1,
    "vault/EntryCounterDialog.kt": 1,
    "vault/HardwareCopyDialog.kt": 4,
    "vault/LinScpImportDialog.kt": 7,
    "vault/MultiChoiceSelectionDialog.kt": 1,
    "vault/PasswordChangeDialog.kt": 3,
    "vault/PasswordExportDialog.kt": 5,
    "vault/PortableVaultScreen.kt": 6,
    "vault/PreferencesExportDialog.kt": 1,
    "vault/PreferencesImportDialog.kt": 6,
    "vault/SharedCardLayoutDialog.kt": 13,
    "vault/SharedEmailAccountDialog.kt": 6,
    "vault/SharedEmailDetailsDialog.kt": 5,
    "vault/SharedEntryPinDialog.kt": 1,
    "vault/SharedManualEntryDialog.kt": 12,
    "vault/SharedPasswordEntryDialog.kt": 19,
    "vault/SharedPasswordImportDialog.kt": 6,
    "vault/SharedThumbnailPickerDialog.kt": 5,
    "vault/SharedVaultScreen.kt": 1,
    "vault/StorageLocationDialog.kt": 3,
    "vault/UriImportDialog.kt": 10,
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


if __name__ == "__main__":
    unittest.main()
