"""Kotlin-only Apple validation wiring; does not execute the Apple toolchain."""
from pathlib import Path
import re
import subprocess
import unittest

ROOT = Path(__file__).resolve().parents[2]


class KotlinNativeIosWorkflowTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.text = (ROOT / '.github/workflows/kotlin-native-ios-validation.yml').read_text()

    def test_no_swift_app_build_or_packaging(self):
        for forbidden in ['xcodebuild', 'swift ', 'SwiftPM', 'xcodegen', '.ipa', 'ios.yml', 'continue-on-error']:
            self.assertNotIn(forbidden, self.text)

    def test_real_kotlin_compilation_and_execution_are_required(self):
        for required in [':ui-model:desktopTest', ':shared-domain:desktopTest',
                         ':ui-foundation:assembleOfflineOTPPresentationReleaseXCFramework',
                         ':shared-domain:iosSimulatorArm64Test --device "$IOS_TEST_DEVICE"',
                         'select-test-simulator.py', 'simctl bootstatus', 'test -f ',
                         'test "$(uname -m)" = arm64']:
            self.assertIn(required, self.text)

    def test_evidence_and_pull_request_gate(self):
        for required in ['workflow_dispatch:', 'pull_request:', 'contents: read',
                         'if: always()', 'shared-domain/build/test-results/',
                         'git rev-parse HEAD', 'simulator-tests.log']:
            self.assertIn(required, self.text)

    def test_shell_steps_fail_closed_and_parse(self):
        scripts = re.findall(r'        run: \|\n(.*?)(?=\n      -|\Z)', self.text, re.S)
        self.assertGreaterEqual(len(scripts), 5)
        for script in scripts:
            script = '\n'.join(line[10:] for line in script.splitlines())
            self.assertIn('set -euo pipefail', script)
            result = subprocess.run(['bash', '-n'], input=script, text=True, capture_output=True)
            self.assertEqual(result.returncode, 0, result.stderr)
