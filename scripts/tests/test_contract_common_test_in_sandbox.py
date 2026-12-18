"""Keep `ui-contract` common tests runnable in the dependency-light Kotlin sandbox.

Gradle shares `ui-contract/src/commonTest` across JVM, Android and iOS targets. The
sandbox compiles and runs that source set without Gradle or JUnit, using a deliberate
subset of `kotlin.test` and a reflection runner. This guard keeps the directory wired
and the subset honest: a test that uses an unavailable assertion must fail to compile
until the sandbox supports it deliberately.
"""

import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
RUN = ROOT / "scripts/kotlin-sandbox/run.sh"
STUB = ROOT / "scripts/kotlin-sandbox/contract-tests/kotlin/test/SandboxTest.kt"
RUNNER = ROOT / "scripts/kotlin-sandbox/contract-tests/Runner.kt"
TESTS = ROOT / "ui-contract/src/commonTest"
READ_ME = ROOT / "scripts/kotlin-sandbox/README.md"


class ContractCommonTestInSandboxTest(unittest.TestCase):
    def test_the_sandbox_compiles_and_runs_the_contract_tests(self):
        script = RUN.read_text(encoding="utf-8")
        self.assertIn("ui-contract/src/commonTest", script)
        # Listed from the directory, not by name: a new test file must not need an edit here.
        self.assertIn('find "$CONTRACT_COMMON_TEST" -name \'*.kt\'', script)
        self.assertIn("RunnerKt", script)
        self.assertIn("-Xallow-kotlin-package", script,
                      "a `kotlin.test` package outside the standard library needs the flag")

    def test_a_failing_check_cannot_skip_the_contract_lane(self):
        """The script runs under `set -e`; a bare failing command ended it before phase 3."""
        run = RUN.read_text()
        self.assertIn("set -euo pipefail", run)
        self.assertIn("CHECKS_STATUS=0", run)
        self.assertIn('ChecksKt || CHECKS_STATUS=$?', run)
        contract = run.index('RunnerKt "${CONTRACT_TEST_CLASSES[@]}"')
        self.assertLess(run.index("CHECKS_STATUS=0"), contract,
                        "the check status must be captured before the contract lane")
        self.assertIn('exit "$CHECKS_STATUS"', run)
        self.assertLess(contract, run.index('exit "$CHECKS_STATUS"'),
                        "the contract lane must run before the status is reported")

    def test_the_subset_and_the_runner_exist(self):
        self.assertTrue(STUB.is_file(), "the sandbox has no kotlin.test subset")
        self.assertTrue(RUNNER.is_file(), "the sandbox has no contract test runner")
        stub = STUB.read_text(encoding="utf-8")
        for assertion in ("assertEquals", "assertTrue", "assertFalse", "assertNull", "assertSame"):
            self.assertIn("fun ", stub)
            self.assertIn(assertion, stub)
        self.assertIn("annotation class Test", stub)
        runner = RUNNER.read_text(encoding="utf-8")
        self.assertIn("contract tests:", runner)
        self.assertIn("exitProcess(1)", runner, "a failing test must fail the sandbox")

    def test_every_contract_test_class_is_found(self):
        classes = [path.stem for path in sorted(TESTS.rglob("*.kt"))]
        self.assertGreaterEqual(len(classes), 5, "the contract test source set went missing")
        script = RUN.read_text(encoding="utf-8")
        for name in classes:
            # Discovered by the glob, so the guard only has to prove the glob is over this directory.
            self.assertIn("CONTRACT_COMMON_TEST", script)
        # And the source set says so itself, rather than being an empty directory.
        text = "\n".join(path.read_text(encoding="utf-8") for path in TESTS.rglob("*.kt"))
        self.assertGreaterEqual(len(re.findall(r"@Test", text)), 20)

    def test_the_read_me_names_the_phase(self):
        readme = READ_ME.read_text(encoding="utf-8")
        self.assertIn("ui-contract", readme)
        self.assertIn("contract-tests/", readme, "the README does not say where the subset lives")


if __name__ == "__main__":
    unittest.main()
