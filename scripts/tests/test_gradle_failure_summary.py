"""Exercise the JUnit failure summarizer used after a failed desktop build."""
from pathlib import Path
import importlib.util
import os
import subprocess
import sys
import tempfile
import unittest
import xml.etree.ElementTree as ET

import yaml

ROOT = Path(__file__).resolve().parents[2]
SCRIPT = ROOT / 'scripts/report-test-failures.py'
spec = importlib.util.spec_from_file_location('gradle_failures', SCRIPT)
module = importlib.util.module_from_spec(spec)
spec.loader.exec_module(module)


class GradleFailureSummaryTest(unittest.TestCase):
    def report(self, root, *, kind='failure'):
        path = root / 'desktop/build/test-results/test/TEST-example.xml'
        path.parent.mkdir(parents=True)
        suite = ET.Element('testsuite')
        case = ET.SubElement(suite, 'testcase', classname='example.VaultTest', name='roundTrip')
        ET.SubElement(case, kind, message='Expected success, got failure').text = 'stack trace'
        ET.SubElement(suite, 'system-out').text = 'CAPTURED_OUTPUT_NOT_TO_PRINT'
        ET.ElementTree(suite).write(path)
        return path

    def test_reports_failure_identity_message_and_location_without_captured_output(self):
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            self.report(root)
            text = module.summarize(root)
            for required in ('desktop: example.VaultTest.roundTrip', 'Expected success, got failure',
                             'desktop/build/test-results/test/TEST-example.xml', '1 failure/error records'):
                self.assertIn(required, text)
            self.assertNotIn('CAPTURED_OUTPUT_NOT_TO_PRINT', text)

    def test_native_reports_include_assertion_details_and_not_captured_output(self):
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            report = self.report(root)
            native = root / 'shared-domain/build/test-results/iosSimulatorArm64Test/TEST-AppleBackupLocationTest.xml'
            native.parent.mkdir(parents=True)
            report.rename(native)
            text = module.summarize(root)
            self.assertIn('shared-domain: example.VaultTest.roundTrip', text)
            self.assertIn('Expected success, got failure', text)
            self.assertIn('stack trace', text)
            self.assertNotIn('CAPTURED_OUTPUT_NOT_TO_PRINT', text)

    def test_native_tasks_log_full_assertions_without_captured_streams(self):
        build = (ROOT / 'shared-domain/build.gradle').read_text()
        logging = build.split('tasks.withType(org.gradle.api.tasks.testing.AbstractTestTask).configureEach {', 1)[1]
        for marker in ["events 'failed'", 'TestExceptionFormat.FULL', 'showExceptions = true',
                       'showCauses = true', 'showStackTraces = true', 'showStandardStreams = false']:
            self.assertIn(marker, logging)
        self.assertNotIn('ignoreFailures', logging)
        location = (ROOT / 'shared-domain/src/iosTest/kotlin/com/fairuniversal/offlineotp/domain/AppleBackupLocationTest.kt').read_text()
        self.assertIn('Local directory URL round-trip must preserve its path', location)
        self.assertIn('Minimal bookmark must resolve the original directory, not the fallback', location)
        coordinator = (ROOT / 'shared-domain/src/iosTest/kotlin/com/fairuniversal/offlineotp/domain/AppleBackupCoordinatorTest.kt').read_text()
        self.assertIn('A coordinated write must be saved', coordinator)
        self.assertIn('Coordinated local prune must succeed', coordinator)
        self.assertIn('A refused coordination must not write', coordinator)

    def test_errors_are_also_reported(self):
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            self.report(root, kind='error')
            self.assertIn('example.VaultTest.roundTrip', module.summarize(root))

    def test_missing_reports_are_not_claimed_as_a_test_pass(self):
        with tempfile.TemporaryDirectory() as directory:
            self.assertIn('before tests ran', module.summarize(Path(directory)))

    def test_malformed_report_is_identified(self):
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            self.report(root).write_text('<broken')
            self.assertIn('Could not read', module.summarize(root))

    def test_cli_writes_the_same_text_to_job_summary(self):
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            self.report(root)
            summary = root / 'summary.md'
            result = subprocess.run([sys.executable, str(SCRIPT), '--root', str(root)],
                                    env={**os.environ, 'GITHUB_STEP_SUMMARY': str(summary)},
                                    capture_output=True, text=True, check=True)
            self.assertEqual(result.stdout, summary.read_text())

    def test_workflow_keeps_original_failing_build_and_uploads_evidence(self):
        workflow = yaml.safe_load((ROOT / '.github/workflows/compose-desktop-validation.yml').read_text())
        steps = workflow['jobs']['desktop']['steps']
        build = next(s for s in steps if s.get('name') == 'Compile, test and assemble the Compose distribution')
        self.assertIn('set -euo pipefail', build['run'])
        self.assertIn(':desktop:test', build['run'])
        self.assertNotIn('continue-on-error', build)
        report = next(s for s in steps if s.get('name') == 'Summarize failed Gradle tests')
        self.assertEqual('failure()', report['if'])
        self.assertIn('python scripts/report-test-failures.py', report['run'])
        upload = next(s for s in steps if s.get('name', '').startswith('Upload validation evidence'))
        self.assertEqual('always()', upload['if'])
        self.assertIn('desktop/build/test-results/', upload['with']['path'])
