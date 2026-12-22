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

[REMAINING] is now empty, and that is the point of the file: it was 26 pairs after the first step
(the Kotlin half), and the second step closed the rest by giving a host with no resource mapping one
value to read — `VaultSentences` in `:ui-contract`, whose members are the five catalogues themselves.
The table stays as the ratchet: a new duplicate fails, and a host that goes back to spelling its own
copy fails on its own line. `scripts/tests/test_vault_sentences.py` is the companion guard — it
checks that every `VaultSentences` reference a host writes names a real member of the real
catalogue, which is the compile the desktop and the iPhone cannot get locally.

What this does not prove: nothing about the near-misses. Sentences that deliberately differ by a word
("A vault already exists here." against "A vault already exists in this folder.") are not duplicates
by this rule and were never in the table; they are the part of finding 2 that needs a wording
decision per sentence, not a substitution.

The other thing this does not prove is that the Swift compiles. The iPhone has no local compiler
here, while the iOS PR lane compiles the Swift call sites, so `VaultSentences.shared.<catalogue>().<member>` is checked for
the *shape* of the reference — object, function, member — and not for the ObjC export rules behind
it. That is what the `Analyze (swift)` job and a dispatched `ios.yml` run are for.
"""
import re
import tempfile
from unittest.mock import patch
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
HOST_TREES = ("app/src/main/kotlin", "desktop/src/main", "desktop-compose/src/main", "ios/App/Sources")
SHARED_TREES = ("ui-contract/src/commonMain/kotlin", "ui-foundation/src/commonMain/kotlin")
HOST_SUFFIXES = (".kt", ".java", ".swift")

LITERAL = re.compile(r'"((?:[^"\\]|\\.)*)"')
IDENTIFIER = re.compile(r"[A-Za-z0-9_]+")
COMMENT = re.compile(r"/\*.*?\*/|//[^\n]*", re.S)

# Every sentence a host typed, per host file, that a shared value also states. Empty since the second
# step; a new pair fails the test below, which is the whole point of keeping the table.
REMAINING: dict = {}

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
        # Moving the final host sentences is the goal, not a scanner failure. Check every tree
        # is reached, with deterministic extension/comment/test-exclusion fixtures below.
        for tree in HOST_TREES:
            self.assertTrue(sentences(tree, HOST_SUFFIXES), tree)

    def test_scanner_reads_each_host_language_and_excludes_comments_tests_and_other_files(self):
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            tree = root / 'fixture'
            tree.mkdir()
            for suffix in HOST_SUFFIXES:
                (tree / ('Host' + suffix)).write_text(
                    'val message = "Real host sentence for ' + suffix[1:] + '"\n'
                    '// "Ignored line comment sentence"\n'
                    '/* "Ignored block comment sentence" */')
            (tree / 'Ignored.txt').write_text('"Ignored text file sentence"')
            (tree / 'HostTest.kt').write_text('"Ignored test file sentence"')
            with patch.dict(sentences.__globals__, ROOT=root):
                actual = sentences('fixture', HOST_SUFFIXES)
            self.assertEqual({'Real host sentence for kt': 1, 'Real host sentence for java': 1,
                              'Real host sentence for swift': 1}, actual)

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
        # The controller still reads the shared catalogue values for the pickers it builds itself.
        for reference in ("operations.chooseFieldToCopy",):
            self.assertIn(reference, text, f"the phone's controller spells {reference.split('.')[1]} again")
        self.assertIn("private val messages: VaultControllerStrings = VaultSentences.controller", text)
        self.assertIn("private val operations: VaultOperationStrings = VaultSentences.operations", text)
        # The email submissions moved into the shared PortableVaultController in 0935655, so the
        # phone's controller reads those sentences through it rather than naming its own copies.
        shared = (ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/PortableVaultController.kt").read_text(encoding="utf-8")
        for member in ("emailEntryInvalid", "emailEntrySaveFailed", "emailSettingsSaveFailed",
                       "emailCredentialsRetained"):
            self.assertIn("strings.%s" % member, shared,
                          f"the shared controller lost strings.{member}")
            self.assertNotIn("messages.%s" % member, text)
        # The password-copy picker is a shared surface now (`VaultOperationSurfaces`), so the Android
        # controller opens it from the shared surface factory's `choosePasswordToCopy` title.
        surfaces = (ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/VaultOperationSurfaces.kt").read_text(encoding="utf-8")
        self.assertIn("text.choosePasswordToCopy", surfaces)
        operation_strings = (ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/VaultOperationStrings.kt").read_text(encoding="utf-8")
        self.assertIn("val choosePasswordToCopy: String =", operation_strings)
        # AndroidBackupDialogStrings carries the shared restore title; BackupActivity reads it
        # through the shared `BackupDialogStrings` value, which is the only spelling left.
        backup = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/ui/AndroidBackupDialogStrings.kt").read_text(encoding="utf-8")
        self.assertIn("restoreTitle = res.getString(R.string.compose_backup_restore_title)", backup)
        activity = (ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/BackupActivity.kt")
        activity_text = activity.read_text(encoding="utf-8")
        self.assertIn("AndroidBackupDialogStrings.of(this)", activity_text)
        self.assertNotIn("AndroidBackupDialogStrings.of(this).restoreTitle", activity_text)


if __name__ == "__main__":
    unittest.main()
