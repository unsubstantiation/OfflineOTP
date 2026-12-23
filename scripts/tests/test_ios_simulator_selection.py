"""Simulator selection is deterministic and fails closed when the runner has no iPhone."""
import json
from pathlib import Path
import subprocess
import sys
import unittest

import yaml

ROOT = Path(__file__).resolve().parents[2]
SCRIPT = ROOT / "scripts/ios/select-simulator.py"
FIRST = "11111111-1111-4111-8111-111111111111"
SECOND = "22222222-2222-4222-8222-222222222222"
THIRD = "33333333-3333-4333-8333-333333333333"


def device(identifier, name="iPhone 17", state="Shutdown", available=True):
    return {"udid": identifier, "name": name, "state": state, "isAvailable": available}


def run(data):
    return subprocess.run([sys.executable, str(SCRIPT)], input=json.dumps(data),
                          capture_output=True, text=True, cwd=ROOT)


class IosSimulatorSelectionTest(unittest.TestCase):
    def test_newest_ios_runtime_wins_before_boot_state(self):
        data = {"devices": {
            "com.apple.CoreSimulator.SimRuntime.iOS-18-5": [device(FIRST, state="Booted")],
            "com.apple.CoreSimulator.SimRuntime.iOS-26-1": [device(SECOND)],
            "com.apple.CoreSimulator.SimRuntime.iOS-26-10": [device(THIRD)],
            "com.apple.CoreSimulator.SimRuntime.tvOS-99-0": [device(FIRST)],
        }}
        result = run(data)
        self.assertEqual(0, result.returncode, result.stderr)
        self.assertEqual(THIRD, result.stdout.strip())

    def test_booted_device_wins_on_same_runtime_and_invalid_devices_are_ignored(self):
        data = {"devices": {"com.apple.CoreSimulator.SimRuntime.iOS-26-0": [
            device(FIRST), device(SECOND, state="Booted"), device(THIRD, name="iPad Pro", state="Booted"),
            device(THIRD, state="Booted", available=False), device("invalid", state="Booted"),
        ]}}
        result = run(data)
        self.assertEqual(0, result.returncode, result.stderr)
        self.assertEqual(SECOND, result.stdout.strip())

    def test_absent_or_malformed_devices_fail_without_a_destination(self):
        for data in ({}, {"devices": {}}, {"devices": {"com.apple.CoreSimulator.SimRuntime.iOS-26-0": [
                device(FIRST, name="iPad"), device(SECOND, available=False)]}}):
            result = run(data)
            self.assertNotEqual(0, result.returncode)
            self.assertEqual("", result.stdout)
            self.assertIn("Simulator selection failed", result.stderr)
        malformed = subprocess.run([sys.executable, str(SCRIPT)], input="not json",
                                   capture_output=True, text=True, cwd=ROOT)
        self.assertNotEqual(0, malformed.returncode)
        self.assertEqual("", malformed.stdout)


class IosSimulatorWorkflowTest(unittest.TestCase):
    def test_tests_run_for_prs_and_remain_opt_in_for_dispatch(self):
        workflow = yaml.safe_load((ROOT / ".github/workflows/ios.yml").read_text())
        trigger = workflow[True] if True in workflow else workflow['on']
        option = trigger['workflow_dispatch']['inputs']['run-tests']
        self.assertEqual('boolean', option['type'])
        self.assertIs(option['default'], False)
        self.assertIn('pull_request', trigger)
        jobs = workflow['jobs']
        expected = "${{ github.event_name == 'pull_request' || inputs['run-tests'] == true }}"
        for name in ('simulator-tests', 'swift-package-tests'):
            self.assertEqual(expected, jobs[name]['if'])
            self.assertNotIn('needs', jobs[name])
        self.assertNotIn('needs', jobs['build'])

    def test_simulator_job_builds_simulator_slice_runs_xctest_and_keeps_results(self):
        workflow = yaml.safe_load((ROOT / ".github/workflows/ios.yml").read_text())
        jobs = workflow['jobs']
        steps = {step.get('name'): step for step in jobs['simulator-tests']['steps'] if step.get('name')}
        self.assertIn('bash scripts/ios/build-compose-framework.sh simulator', steps['Build the simulator presentation framework']['run'])
        self.assertIn('xcodegen generate', steps['Generate test project']['run'])
        select = steps['Select an available iPhone simulator']['run']
        self.assertIn('xcrun simctl list devices available -j', select)
        self.assertIn('python3 scripts/ios/select-simulator.py', select)
        test = steps['Run app and bridge XCTest suite']['run']
        self.assertIn('set -euo pipefail', test)
        self.assertIn('-scheme OfflineOTP', test)
        self.assertIn('platform=iOS Simulator,id=${{ steps.simulator.outputs.id }}', test)
        self.assertIn('CODE_SIGNING_ALLOWED=NO test', test)
        self.assertNotIn('-only-testing', test)
        upload = steps['Upload simulator test results']
        self.assertEqual('ios/build/SimulatorTests.xcresult', upload['with']['path'])
        package_steps = jobs['swift-package-tests']['steps']
        self.assertTrue(any('swift test' in step.get('run', '') for step in package_steps))


if __name__ == "__main__":
    unittest.main()
