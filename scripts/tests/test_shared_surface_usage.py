"""Every shared composable a build can reach is drawn by somebody.

`RestoreModeDialog` was a shared dialog with no caller in Android, the desktop, iOS or `:ui-foundation`
itself; `EntryPinDialog` was a `:ui` adapter with the same problem — and the one thing it did carry was
wrong, `InputPolicy.MAX_TAG_CHARS` passed as a PIN length. Both were invisible because three guards
read their *text*, which proves the wording and not that anyone sees the dialog.

This guard asks the other question: every `@Composable` declared in a shared module has at least one
call site outside its own declaration. A composable drawn only by its own file counts (the banner and
the row renderer are composed where they live); a composable nobody calls does not.

These checks read text; they do not run Android, desktop or iOS.
"""
import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]

# Modules whose composables a host may draw: the shared UI and the adapters around it.
DECLARING_MODULES = [
    "ui-foundation/src/commonMain",
    "ui-foundation/src/iosMain",
    "ui-foundation/src/jvmHostMain",
    "ui-foundation/src/androidMain",
    "jvm-adapters/src/main",
]

DECLARATION = re.compile(r"@Composable\s+(?:public |internal |private )?fun (?:Modifier\.)?([A-Za-z_][A-Za-z0-9_]*)")
# A call site is a name followed by its arguments or by a trailing lambda; a test is not a call site.
CALL = r"(?<![A-Za-z0-9_]){}\s*(?:\(|\{{)"

SKIP = ("build/", "/scripts/", "src/test", "src/commonTest", "src/desktopTest", "src/androidTest", "src/iosTest")


def production_corpus():
    texts = []
    for path in list(ROOT.glob("**/*.kt")) + list(ROOT.glob("**/*.swift")):
        text = str(path)
        if any(part in text for part in SKIP) or "Test" in path.name:
            continue
        texts.append(path.read_text(encoding="utf-8", errors="ignore"))
    return "\n".join(texts)


def declared_composables():
    for module in DECLARING_MODULES:
        for path in (ROOT / module).rglob("*.kt"):
            for match in DECLARATION.finditer(path.read_text(encoding="utf-8", errors="ignore")):
                yield match.group(1), path


class SharedSurfaceUsageTest(unittest.TestCase):
    def test_every_shared_composable_has_a_call_site(self):
        corpus = production_corpus()
        uncalled = []
        for name, path in sorted(declared_composables()):
            if len(re.findall(CALL.format(re.escape(name)), corpus)) <= 1:
                uncalled.append(f"{name} ({path.relative_to(ROOT)})")
        self.assertEqual([], uncalled,
                         "a shared composable is declared and drawn by nobody: " + ", ".join(uncalled))


if __name__ == "__main__":
    unittest.main()
