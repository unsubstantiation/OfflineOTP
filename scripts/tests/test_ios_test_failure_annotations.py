"""The annotations the iOS simulator job publishes when `xcodebuild test` fails."""
import importlib.util
from pathlib import Path
import unittest

import yaml

ROOT = Path(__file__).resolve().parents[2]
SCRIPT = ROOT / "scripts/ios/report-test-failures.py"

spec = importlib.util.spec_from_file_location("report_test_failures", SCRIPT)
reporter = importlib.util.module_from_spec(spec)
spec.loader.exec_module(reporter)

LOG = [
    "note: Using new build system",
    "Test Case '-[OfflineOTPTests.VaultStoreTests testLocks]' started.",
    "/work/repo/ios/App/Tests/VaultStoreTests.swift:12: error: -[OfflineOTPTests.VaultStoreTests testLocks] : "
    "XCTAssertTrue failed",
    "Test Case '-[OfflineOTPTests.VaultStoreTests testLocks]' failed (0.010 seconds).",
    "Restarting after unexpected exit, crash, or test timeout in VaultStoreTests.testCrashes",
    "Failing tests:",
    "\tVaultStoreTests.testLocks()",
    "\tVaultStoreTests.testCrashes()",
    "",
    "** TEST FAILED **",
]


class IosTestFailureAnnotationsTest(unittest.TestCase):
    def test_every_failing_test_is_named_once_and_diagnostics_follow(self):
        messages = reporter.report(LOG, "/work/repo/")
        self.assertEqual("Failing tests (2): VaultStoreTests.testLocks, VaultStoreTests.testCrashes", messages[0])
        self.assertTrue(messages[1].startswith("ios/App/Tests/VaultStoreTests.swift:12: error: "))
        self.assertTrue(messages[2].startswith("Restarting after unexpected exit"))
        self.assertEqual(3, len(messages))

    def test_compiler_errors_are_published_within_the_ten_annotation_budget(self):
        lines = ["/work/repo/ios/App/Sources/A.swift:%d:5: error: broken %d" % (n, n) for n in range(30)]
        lines.insert(0, "/work/repo/ios/App/Sources/A.swift:1:1: warning: not a failure")
        messages = reporter.report(lines + lines, "/work/repo/")
        self.assertEqual(10, len(messages))
        self.assertEqual("ios/App/Sources/A.swift:0:5: error: broken 0", messages[0])
        self.assertFalse(any("warning" in message for message in messages))

    def test_a_log_without_diagnostics_reports_its_end(self):
        self.assertEqual(["line %d" % n for n in range(2, 12)],
                         reporter.report(["line %d" % n for n in range(12)]))

    def test_annotation_text_cannot_end_the_command_early(self):
        self.assertEqual("::error title=Xcode tests::100%25 gone%0Anext",
                         reporter.annotation("100% gone\nnext"))

    def test_the_simulator_job_keeps_the_log_and_reports_it_after_a_failure(self):
        workflow = yaml.safe_load((ROOT / ".github/workflows/ios.yml").read_text(encoding="utf-8"))
        job = workflow["jobs"]["simulator-tests"]
        self.assertTrue(job["env"]["IOS_BUILD_LOG"].endswith("/ios/build-log.txt"))
        steps = {step.get("name"): step for step in job["steps"]}
        xctest = steps["Run app and bridge XCTest suite"]["run"]
        self.assertIn("set -euo pipefail", xctest)
        self.assertIn('test 2>&1 | tee -a "$IOS_BUILD_LOG"', xctest)
        report = steps["Report the test failures as annotations"]
        self.assertEqual("${{ failure() }}", report["if"])
        self.assertIn("report-test-failures.py ios/build-log.txt", report["run"])


if __name__ == "__main__":
    unittest.main()
