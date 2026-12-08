"""A host may not type a sentence the shared layer already names.

The third pass counted the same failure worded per host: 89 distinct English sentences in Android's
host code, 210 in the desktop's, 173 on the iPhone, of which 36 were *byte-identical* to a sentence
`ui-contract` or `ui-foundation` already states. That is the first audit's finding 1 — a message
catalogue with keys and argument kinds — and this file is its cheap first step rather than the
catalogue: the value already exists, so the host has no reason to spell it again, and a guard can say
so today without deciding a single new sentence.

The rule (the same one the audit measured with): a quoted literal of at least three words that starts
with a capital letter, contains no format specifier and is not an identifier. Host trees are
`app/src/main/kotlin`, `desktop/src/main`, `desktop-compose/src/main` and `ios/App/Sources`; shared
trees are `ui-contract`'s and `ui-foundation`'s `commonMain`. A literal in both is a duplicate.

[REMAINING] is the list this pass did not move, and it may only shrink. Each entry is a sentence a
host still types that a shared `*Strings` value also states. They were left because the site needs a
decision rather than a substitution — a Swift file with no catalogue instance in hand, or a desktop
picker whose wording belongs to a surface that has not been given a value yet — and because every
Swift edit here is unverifiable without a macOS runner. The four the pass did move are asserted
below, so a fix cannot quietly come back.

What this does not prove: nothing about the near-misses. Sentences that differ by a word ("A vault
already exists here." against "…in this folder.") are not duplicates by this rule and are the part of
finding 2 that needs a decision per sentence.
"""
import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
HOST_TREES = ("app/src/main/kotlin", "desktop/src/main", "desktop-compose/src/main", "ios/App/Sources")
SHARED_TREES = ("ui-contract/src/commonMain/kotlin", "ui-foundation/src/commonMain/kotlin")
HOST_SUFFIXES = (".kt", ".java", ".swift")

LITERAL = re.compile(r'"((?:[^"\\]|\\.)*)"')
IDENTIFIER = re.compile(r"[A-Za-z0-9_]+")
COMMENT = re.compile(r"/\*.*?\*/|//[^\n]*", re.S)

# The sentences this pass left where they were, per host file. May only shrink; a new pair fails.
REMAINING = {
    "app/src/main/kotlin/com/fairuniversal/offlineotp/Utilities/BiometricKeyStore.kt": {
        "Enter the vault password to turn this on.": 1,
    },
    "desktop-compose/src/main/kotlin/com/fairuniversal/offlineotp/desktop/compose/ComposeMain.kt": {
        "A vault already exists here.": 1,
        "Build version unavailable": 1,
        "Choose which entry fields match when searching the vault.": 1,
        "Don't show this message again": 1,
        "Export Thunderbird CSV": 1,
        "Export browser passwords (plaintext)": 1,
        "Remove local record": 1,
        "The new vault passwords do not match.": 2,
    },
    "desktop/src/main/kotlin/com/fairuniversal/offlineotp/desktop/control/DesktopEntryActions.kt": {
        "Set HOTP counter": 1,
    },
    "ios/App/Sources/BiometricUnlock.swift": {
        "Enter the vault password to turn this on.": 1,
    },
    "ios/App/Sources/ComposeUnlockHost.swift": {
        "Build version unavailable": 1,
        "Open the backup again before restoring.": 1,
    },
    "ios/App/Sources/ComposeVaultHost.swift": {
        "That file is not an OfflineOTP preferences file this version can read.": 1,
        "The vault is locked or backgrounded. Close and try again.": 1,
    },
    "ios/App/Sources/VaultStore.swift": {
        "A vault already exists here.": 1,
        "Open and preview this backup again before restoring.": 1,
        "That file is not a valid Thunderbird CSV export.": 2,
        "The FairEmail backup could not be written.": 1,
        "The LinSCP vault could not be written.": 1,
        "The backup could not be written.": 1,
        "The backup password is empty or too long.": 5,
        "The two passwords do not match.": 1,
        "The vault password could not be updated.": 1,
        "Unknown brand logo name.": 1,
        "Vault password updated.": 3,
    },
}


def is_prose(text: str) -> bool:
    if len(text.split()) < 3 or not text[:1].isupper():
        return False
    if "%" in text:
        return False
    return IDENTIFIER.fullmatch(text) is None


def sentences(tree: str, suffixes) -> dict:
    """literal -> count, for one tree, comments removed so a doc example is not counted."""
    found = {}
    for path in sorted((ROOT / tree).rglob("*")):
        if path.suffix not in suffixes or not path.is_file():
            continue
        if "test" in path.as_posix().lower():
            continue
        text = COMMENT.sub("", path.read_text(encoding="utf-8"))
        for match in LITERAL.finditer(text):
            literal = match.group(1)
            if is_prose(literal):
                found[literal] = found.get(literal, 0) + 1
    return found


def shared_sentences() -> set:
    found = set()
    for tree in SHARED_TREES:
        found.update(sentences(tree, (".kt",)).keys())
    return found


def duplicates() -> dict:
    """host file -> {sentence: count} for every sentence a host types that the shared layer states."""
    shared = shared_sentences()
    found = {}
    for tree in HOST_TREES:
        for path in sorted((ROOT / tree).rglob("*")):
            if path.suffix not in HOST_SUFFIXES or not path.is_file():
                continue
            if "test" in path.as_posix().lower():
                continue
            text = COMMENT.sub("", path.read_text(encoding="utf-8"))
            counts = {}
            for match in LITERAL.finditer(text):
                literal = match.group(1)
                if literal in shared and is_prose(literal):
                    counts[literal] = counts.get(literal, 0) + 1
            if counts:
                found[path.relative_to(ROOT).as_posix()] = counts
    return found


class HostSentenceDuplicateTest(unittest.TestCase):
    def test_the_measurement_sees_both_halves(self):
        # A guard that quietly stopped scanning would pass everything.
        self.assertGreater(len(shared_sentences()), 100)
        self.assertGreater(sum(len(sentences(tree, HOST_SUFFIXES)) for tree in HOST_TREES), 300)

    def test_no_host_types_a_sentence_the_shared_layer_states(self):
        actual = duplicates()
        unexpected = {name: counts for name, counts in actual.items() if name not in REMAINING}
        self.assertEqual({}, unexpected,
                         "a host types a sentence a shared `*Strings` value already states; read the "
                         "value instead of spelling it again")

    def test_the_list_only_shrinks(self):
        actual = duplicates()
        for name, expected in sorted(REMAINING.items()):
            for sentence, count in sorted(expected.items()):
                self.assertLessEqual(actual.get(name, {}).get(sentence, 0), count,
                                     f"{name} spells {sentence!r} more often than this pass measured")
        for name, counts in sorted(actual.items()):
            for sentence in sorted(counts):
                self.assertIn(sentence, REMAINING[name], f"{name} gained {sentence!r}")

    def test_the_sites_this_pass_moved_read_the_catalogue(self):
        controller = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/View/AndroidVaultController.kt")
        text = controller.read_text(encoding="utf-8")
        for reference in ("messages.emailEntryInvalid", "messages.emailEntrySaveFailed",
                          "messages.emailSettingsSaveFailed", "messages.emailCredentialsRetained",
                          "operations.chooseFieldToCopy", "operations.choosePasswordToCopy"):
            self.assertIn(reference, text, f"the phone's controller spells {reference.split('.')[1]} again")
        activity = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/BackupActivity.kt")
        self.assertIn("AndroidBackupDialogStrings.of(this).restoreTitle", activity.read_text(encoding="utf-8"))


if __name__ == "__main__":
    unittest.main()
