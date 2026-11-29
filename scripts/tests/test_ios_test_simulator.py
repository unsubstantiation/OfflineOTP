"""Simulator selection policy tests; no Apple execution claimed."""
import importlib.util
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[2]
SPEC = importlib.util.spec_from_file_location('ios_simulator', ROOT / 'scripts/ios/select-test-simulator.py')
MODULE = importlib.util.module_from_spec(SPEC)
SPEC.loader.exec_module(MODULE)


class IosTestSimulatorTest(unittest.TestCase):
    def row(self, number=1, **values):
        return dict(name='iPhone 17', udid=f'00000000-0000-0000-0000-{number:012d}',
                    isAvailable=True, state='Shutdown', **values)

    def test_selects_latest_installed_ios_runtime_numerically(self):
        payload = {'devices': {
            'com.apple.CoreSimulator.SimRuntime.iOS-9-0': [self.row(1)],
            'com.apple.CoreSimulator.SimRuntime.iOS-26-5': [self.row(2)],
            'com.apple.CoreSimulator.SimRuntime.tvOS-27-0': [self.row(3)],
        }}
        self.assertEqual(self.row(2)['udid'], MODULE.select_device(payload))

    def test_prefers_already_booted_device_within_runtime(self):
        first = self.row(1)
        second = self.row(2); second['state'] = 'Booted'
        payload = {'devices': {'com.apple.CoreSimulator.SimRuntime.iOS-26-5': [first, second]}}
        self.assertEqual(second['udid'], MODULE.select_device(payload))

    def test_missing_unavailable_and_non_iphone_devices_fail_instead_of_skipping(self):
        unavailable = self.row(); unavailable['isAvailable'] = False
        tablet = self.row(); tablet['name'] = 'iPad Pro'
        invalid = self.row(); invalid['udid'] = 'not-a-uuid'
        for rows in ([], [unavailable], [tablet], [invalid]):
            with self.subTest(rows=rows), self.assertRaisesRegex(ValueError, 'No available iPhone'):
                MODULE.select_device({'devices': {'com.apple.CoreSimulator.SimRuntime.iOS-26-5': rows}})
        with self.assertRaises(ValueError):
            MODULE.select_device({})
