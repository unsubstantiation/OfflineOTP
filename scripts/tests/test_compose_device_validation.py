"""The manual emulator gate must not confuse compilation, missing tests or skips with UI passes."""
import importlib.util
import re
from pathlib import Path
import tempfile
import unittest
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[2]
spec = importlib.util.spec_from_file_location("compose_results", ROOT / "scripts/check_compose_device_results.py")
results = importlib.util.module_from_spec(spec)
spec.loader.exec_module(results)


class ComposeDeviceValidationTest(unittest.TestCase):
    def report(self, directory, outcome=None, omit=False):
        root = ET.Element("testsuite")
        for index, (classname, method) in enumerate(sorted(results.EXPECTED)):
            if omit and index == 0:
                continue
            node = ET.SubElement(root, "testcase", classname=classname, name=method)
            if outcome and index == 0:
                ET.SubElement(node, outcome)
        ET.ElementTree(root).write(Path(directory) / "TEST-device.xml")

    def test_only_complete_success_is_accepted(self):
        with tempfile.TemporaryDirectory() as directory:
            self.report(directory)
            self.assertEqual([], results.check(Path(directory)))
            for outcome in ("skipped", "failure", "error"):
                self.report(directory, outcome=outcome)
                self.assertTrue(results.check(Path(directory)), outcome)
            self.report(directory, omit=True)
            self.assertTrue(results.check(Path(directory)))

    def test_missing_and_malformed_reports_fail_closed(self):
        with tempfile.TemporaryDirectory() as directory:
            self.assertTrue(results.check(Path(directory)))
            Path(directory, "broken.xml").write_text("<incomplete")
            self.assertTrue(results.check(Path(directory)))

    def test_failing_cases_are_published_as_annotations(self):
        with tempfile.TemporaryDirectory() as directory:
            classname, method = sorted(results.EXPECTED)[0]
            root = ET.Element("testsuite")
            case = ET.SubElement(root, "testcase", classname=classname, name=method)
            ET.SubElement(case, "failure").text = (
                "java.lang.AssertionError: 100% expected\n\tat org.junit.Assert.fail(Assert.java:89)\n"
                "\tat com.fairuniversal.offlineotp.ComposeVaultDeviceTest.open(ComposeVaultDeviceTest.kt:7)\n")
            ET.ElementTree(root).write(Path(directory) / "TEST-device.xml")
            lines = results.annotations(Path(directory))
            self.assertEqual(1, len(lines))
            self.assertIn(f"::error title={classname.removeprefix(results.PACKAGE)}.{method}::", lines[0])
            self.assertIn("100%25 expected", lines[0])
            self.assertIn("ComposeVaultDeviceTest.kt:7", lines[0])
            self.assertNotIn("Assert.java", lines[0])
        with tempfile.TemporaryDirectory() as empty:
            self.assertIn("No instrumentation XML reports", results.annotations(Path(empty))[0])

    def test_expected_cases_match_real_test_methods(self):
        for classname, method in results.EXPECTED:
            source = ROOT / "app/src/androidTest/kotlin" / (classname.replace(".", "/") + ".kt")
            self.assertIn(f"fun {method}()", source.read_text())

    def test_manifest_covers_every_test_in_each_selected_class(self):
        workflow = (ROOT / ".github/workflows/android.yml").read_text()
        selected = re.search(r"RunnerArguments.class=([^\s]+)", workflow).group(1).split(",")
        self.assertEqual({name for name, _ in results.EXPECTED}, set(selected))
        for classname in selected:
            source = ROOT / "app/src/androidTest/kotlin" / (classname.replace(".", "/") + ".kt")
            methods = set(re.findall(r"@Test\s+fun\s+(\w+)\s*\(", source.read_text()))
            self.assertTrue(methods, classname)
            self.assertEqual(methods, {method for name, method in results.EXPECTED if name == classname})
        self.assertNotIn("settleTheApp", {method for _, method in results.EXPECTED})

    def test_gate_is_unsigned_pr_and_manual_and_runs_the_play_flavor(self):
        workflow = (ROOT / ".github/workflows/android.yml").read_text()
        # Stop at the next job, not signing-preflight: backup-validation sits between them and its
        # manual-only condition must not make this compose-job assertion pass by accident.
        job = workflow.split("  compose-validation:", 1)[1].split("  backup-validation:", 1)[0]
        self.assertIn(
            "if: github.event_name == 'pull_request' || "
            "(github.event_name == 'workflow_dispatch' && !inputs.backup-only)",
            job,
        )
        self.assertNotIn("secrets.", job)
        self.assertNotIn("environment:", job)
        self.assertNotIn("continue-on-error", job)
        self.assertNotIn("flavor: Fdroid", job)
        self.assertIn("flavor: Play", job)
        self.assertIn("api: 36", job)
        self.assertNotIn("api: 28", job)
        self.assertIn("DebugAndroidTest", job)
        self.assertIn("check_compose_device_results.py", job)
        self.assertIn("if: always()", job)
        self.assertNotIn("outputs/apk", job)

class BackupOnlyValidationTest(unittest.TestCase):
    def test_backup_subset_still_requires_every_backup_method(self):
        expected = results.expected_cases('backups')
        self.assertTrue(expected)
        self.assertEqual(expected, {case for case in results.EXPECTED if case[0].endswith('.AutomaticBackupDeviceTest')})
        self.assertIn((results.PACKAGE + 'AutomaticBackupDeviceTest', 'automaticProviderReadbackFailuresAndCancellationCannotReportSuccess'), expected)
        with tempfile.TemporaryDirectory() as directory:
            root = ET.Element('testsuite')
            for classname, method in sorted(expected):
                ET.SubElement(root, 'testcase', classname=classname, name=method)
            report = Path(directory) / 'TEST-backup.xml'
            ET.ElementTree(root).write(report)
            self.assertEqual([], results.check(Path(directory), 'backups'))
            self.assertTrue(results.check(Path(directory)))  # Full suite is never implicitly weakened.
            ET.SubElement(root[0], 'skipped')
            ET.ElementTree(root).write(report)
            self.assertTrue(results.check(Path(directory), 'backups'))
        with self.assertRaises(ValueError):
            results.expected_cases('typo')

    def test_backup_job_is_unsigned_and_uses_both_platform_extremes(self):
        text = (ROOT / '.github/workflows/android.yml').read_text()
        job = text.split('  backup-validation:', 1)[1].split('  signing-preflight:', 1)[0]
        self.assertIn("github.event_name == 'workflow_dispatch' && inputs.backup-only", job)
        self.assertNotIn('flavor: Fdroid', job)
        self.assertNotIn('api: 28', job)
        self.assertIn('flavor: Play', job)
        self.assertIn('api: 36', job)
        self.assertIn('RunnerArguments.class=com.fairuniversal.offlineotp.AutomaticBackupDeviceTest ', job)
        self.assertIn('--suite backups', job)
        self.assertNotIn('secrets.', job)
        self.assertNotIn('Release', job)
        self.assertIn("if: github.ref == 'refs/heads/master' && !inputs.backup-only", text)


if __name__ == "__main__":
    unittest.main()
