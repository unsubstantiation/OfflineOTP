"""Simulator selection policy tests; no Apple execution claimed."""
import importlib.util
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[2]
SPEC = importlib.util.spec_from_file_location('ios_simulator', ROOT / 'scripts/ios/select-test-simulator.py')
MODULE = importlib.util.module_from_spec(SPEC)
SPEC.loader.exec_module(MODULE)

DESTINATION_SPEC = importlib.util.spec_from_file_location(
    'ios_destination', ROOT / 'scripts/ios/select-xcode-destination.py')
DESTINATIONS = importlib.util.module_from_spec(DESTINATION_SPEC)
DESTINATION_SPEC.loader.exec_module(DESTINATIONS)

# What `xcodebuild -showdestinations` prints for one scheme on a current image: a device build, two
# simulators, a simulator xcodebuild refuses, a Mac, and the two placeholders.
SHOW_DESTINATIONS = """Available destinations for the "OfflineOTP" scheme:
\t{ platform:iOS, id:dvtdevice-DVTiPhonePlaceholder-3206B2E6E6056D7A00000000, name:Any iOS Device }
\t{ platform:iOS Simulator, arch:arm64, id:2E1F4B3A-8C11-4F0E-9B2A-0E4C1C8D7A11, OS:26.0, name:iPhone 17 Pro }
\t{ platform:iOS Simulator, arch:arm64, id:9C7B2B4E-1D6A-4F3B-8F5E-1A2B3C4D5E6F, OS:26.1, name:iPhone 17 }
\t{ platform:iOS Simulator, arch:arm64, id:5A6B7C8D-9E0F-4A1B-8C2D-3E4F5A6B7C8D, OS:18.0, name:iPhone 16, error:Unable to boot }
\t{ platform:macOS, arch:arm64, id:00000000-0000-0000-0000-000000000000, name:My Mac }
\t{ platform:iOS Simulator, id:dvtdevice-DVTiOSDeviceSimulatorPlaceholder-1, name:Any iOS Simulator Device }
Ineligible destinations for the "OfflineOTP" scheme:
"""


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


class XcodeDestinationTest(unittest.TestCase):
    NEWEST = '9C7B2B4E-1D6A-4F3B-8F5E-1A2B3C4D5E6F'
    BOOTED_EARLIER = '2E1F4B3A-8C11-4F0E-9B2A-0E4C1C8D7A11'

    def test_uses_the_device_the_domain_tests_ran_on_when_xcodebuild_lists_it(self):
        self.assertEqual(self.BOOTED_EARLIER, DESTINATIONS.select(SHOW_DESTINATIONS, self.BOOTED_EARLIER))
        # The UDID `simctl` printed is upper case; the comparison is not case-sensitive and the id is
        # echoed back exactly as xcodebuild wrote it.
        self.assertEqual(self.BOOTED_EARLIER,
                         DESTINATIONS.select(SHOW_DESTINATIONS, self.BOOTED_EARLIER.lower()))

    def test_falls_back_to_the_newest_simulator_xcodebuild_offers(self):
        self.assertEqual(self.NEWEST, DESTINATIONS.select(SHOW_DESTINATIONS))
        # A device simctl picked but xcodebuild does not offer — the exit-70 failure this guards.
        self.assertEqual(self.NEWEST, DESTINATIONS.select(SHOW_DESTINATIONS, '00000000-0000-0000-0000-0000000000FF'))

    def test_placeholders_errors_and_non_simulator_platforms_are_never_chosen(self):
        chosen = {fields['id'] for fields in DESTINATIONS.destinations(SHOW_DESTINATIONS)}
        self.assertEqual({self.NEWEST, self.BOOTED_EARLIER}, chosen)
        with self.assertRaisesRegex(ValueError, 'no iOS Simulator destination'):
            DESTINATIONS.select('Ineligible destinations for the "OfflineOTP" scheme:\n')
        with self.assertRaises(ValueError):
            DESTINATIONS.select('')
