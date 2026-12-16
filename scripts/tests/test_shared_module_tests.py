"""Keep common UI module tests platform-neutral and runnable on all targets."""

import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]

MODULES = {
    "ui-contract": ROOT / "ui-contract",
    "ui-foundation": ROOT / "ui-foundation",
}

# Composition-free is a `ui-foundation` rule; platform-neutral is a `ui-contract` rule.
FORBIDDEN_IMPORTS = {
    "ui-contract": ("androidx.", "android.content.", "java.", "javax.", "platform."),
    "ui-foundation": ("androidx.compose.", "android.content.", "java.", "javax.", "platform."),
}


def sources(module: str) -> list[Path]:
    return sorted((MODULES[module] / "src/commonTest").rglob("*.kt"))


class SharedModuleTestSourceSetTest(unittest.TestCase):
    def test_both_modules_declare_a_common_test_with_kotlin_test(self):
        for module in MODULES:
            build = (MODULES[module] / "build.gradle").read_text()
            self.assertIn("commonTest.dependencies", build, "%s has no test dependency" % module)
            self.assertRegex(
                build,
                r"commonTest\.dependencies \{ implementation 'org\.jetbrains\.kotlin:kotlin-test:\d+\.\d+\.\d+' \}",
                "%s's kotlin-test dependency is not pinned" % module,
            )

    def test_each_module_actually_holds_tests(self):
        for module in MODULES:
            paths = sources(module)
            self.assertTrue(paths, "%s/src/commonTest holds no test" % module)
            text = "\n".join(path.read_text(encoding="utf-8") for path in paths)
            self.assertGreaterEqual(
                len(re.findall(r"@Test fun ", text)),
                5,
                "%s's tests are thinner than the rules it states" % module,
            )

    def test_a_contract_test_imports_no_platform(self):
        for module, forbidden in FORBIDDEN_IMPORTS.items():
            for path in sources(module):
                text = path.read_text(encoding="utf-8")
                for line in text.splitlines():
                    stripped = line.strip()
                    if not stripped.startswith("import "):
                        continue
                    name = stripped[len("import "):]
                    for prefix in forbidden:
                        self.assertFalse(
                            name.startswith(prefix),
                            "%s imports %s; its tests must run on every target" % (path.name, name),
                        )

    def test_the_contract_tests_use_the_multiplatform_assertions(self):
        for path in sources("ui-contract"):
            text = path.read_text(encoding="utf-8")
            self.assertRegex(text, re.compile(r"^import kotlin\.test\.", re.M), "%s does not use kotlin.test" % path.name)
            self.assertNotIn("org.junit", text, "%s is JVM-only" % path.name)


if __name__ == "__main__":
    unittest.main()
