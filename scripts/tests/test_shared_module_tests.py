"""Guards for the test source sets the shared UI modules did not have.

`ui-contract` (the catalogues, the inventory, the controller) and `ui-foundation` (the shared Compose
bodies) are the most-shared code in the tree and had `commonMain` and nothing else: every test lived in
`ui-model`, so a rule the contract states was only ever proved through the JVM adapter that consumes it,
and the Apple path had no test at all.

What is pinned here:

* both modules declare a `commonTest` and depend on `kotlin-test`, so a test placed in the right source
  set actually runs for every target instead of quietly not existing;
* the directories exist and contain tests — an empty source set satisfies Gradle and proves nothing;
* `ui-contract`'s tests stay platform-neutral (no `androidx`, no Android, no JVM, no `platform.*`), which
  is the same boundary its `commonMain` carries;
* `ui-foundation`'s tests stay composition-free (no `androidx.compose`), because this module's composables
  need a build, a preview or a device — not because they are untested;
* the CI gates that run `:ui-model:desktopTest` run these two as well, so a green CI means the new tests
  ran rather than merely existing.

A failure means a module lost its test source set, a test was written against a platform API, or a
workflow stopped running it.
"""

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

CI_WORKFLOWS = (
    ".github/workflows/compose-desktop-validation.yml",
    ".github/workflows/ios.yml",
    ".github/workflows/kotlin-native-ios-validation.yml",
)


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
            self.assertIn("import kotlin.test.*", text, "%s does not use kotlin.test" % path.name)
            self.assertNotIn("org.junit", text, "%s is JVM-only" % path.name)

    def test_every_ci_gate_that_runs_the_model_tests_runs_these_too(self):
        for name in CI_WORKFLOWS:
            workflow = (ROOT / name).read_text()
            if ":ui-model:desktopTest" not in workflow:
                continue
            for task in (":ui-contract:desktopTest", ":ui-foundation:desktopTest"):
                self.assertIn(task, workflow, "%s does not run %s" % (name, task))

    def test_the_desktop_gate_and_the_phone_gate_both_carry_them(self):
        # The phone gate is the Kotlin/Native workflow, which runs these tasks for every pull request
        # that touches their modules. The dispatched iOS build used to run them too — two runners for
        # one answer, and the iOS one is the hard one to get.
        for name in (".github/workflows/compose-desktop-validation.yml",
                     ".github/workflows/kotlin-native-ios-validation.yml"):
            workflow = (ROOT / name).read_text()
            self.assertIn(":ui-contract:desktopTest", workflow, name)
            self.assertIn(":ui-foundation:desktopTest", workflow, name)


if __name__ == "__main__":
    unittest.main()
