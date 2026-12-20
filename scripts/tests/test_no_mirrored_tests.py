"""No test class exists in two modules at once.

The same policy used to be asserted twice — a JUnit copy in `:jvm-adapters` and a kotlin.test copy in
`:shared-domain` — and the two drifted: the common copy grew `presenceIsNonEmptyNeverTrimmed`
while the JUnit copy stayed put. The JUnit copy was deleted (the common one is a superset) and
this guard keeps the defect from returning under a new name.

Scope: every module's test source sets. A same-basename pair means the same class name in two
places, which is never legitimate while the shared modules own the policies. If a future pair is
genuinely warranted, add it to ALLOWED with the reason, in the same change that adds it.
"""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[2]
MODULE_TEST_ROOTS = [
    "jvm-adapters/src/test", "jvm-adapters/src/testFixtures", "shared-domain/src/commonTest",
    "shared-domain/src/desktopTest", "shared-domain/src/iosTest", "ui-contract/src/commonTest",
    "ui-foundation/src/commonTest", "ui-model/src/desktopTest", "ui/src", "desktop/src/test",
    "desktop-compose/src/test", "app/src/test", "app/src/androidTest",
]
# basename -> why a same-name pair is allowed. Empty on purpose.
ALLOWED: dict = {}


def display(path):
    try:
        return str(path.relative_to(ROOT))
    except ValueError:
        return str(path)


def test_files():
    for module in MODULE_TEST_ROOTS:
        root = ROOT / module
        if not root.exists():
            continue
        for path in root.rglob("*.kt"):
            if path.name.endswith("Test.kt") or "test" in path.name.lower():
                yield module, path


class NoMirroredTestsTest(unittest.TestCase):
    def test_no_same_basename_test_class_in_two_modules(self):
        seen = {}
        for module, path in test_files():
            seen.setdefault(path.name, []).append((module, path))
        pairs = {name: locs for name, locs in seen.items()
                 if len({module for module, _ in locs}) > 1 and name not in ALLOWED}
        detail = {name: sorted(f"{module}:{display(path)}" for module, path in locs)
                  for name, locs in sorted(pairs.items())}
        self.assertEqual({}, detail)

    def test_the_scan_covers_the_modules(self):
        # A guard that matched nothing would pass forever.
        self.assertGreater(len(list(test_files())), 100)


if __name__ == "__main__":
    unittest.main()
