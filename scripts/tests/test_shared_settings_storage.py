"""Settings ownership ratchet; source checks do not establish Apple compilation or durability."""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[2]


class SharedSettingsStorageTest(unittest.TestCase):
    def test_swift_store_is_only_a_port_and_real_tests_use_app_framework(self):
        kit = (ROOT / 'ios/Sources/OfflineOTPKit/PasswordVault.swift').read_text()
        self.assertNotIn('class PropertyListSettings', kit)
        bridge = (ROOT / 'ios/App/Sources/SharedPropertyListSettings.swift').read_text()
        for marker in ['IosPropertyListSettings(path:', 'engine.merge(', 'engine.remove(']:
            self.assertIn(marker, bridge)
        self.assertNotIn('PropertyListSerialization', bridge)
        self.assertNotIn('FileManager', bridge)
        self.assertIn('PropertyListSettingsAtomicTests.swift', (ROOT / 'ios/project.yml').read_text())
        native = (ROOT / 'shared-domain/src/iosMain/kotlin/com/fairuniversal/offlineotp/domain/IosPropertyListSettings.kt').read_text()
        for marker in ['NSPropertyListSerialization', 'NSPropertyListImmutable', 'NSPropertyListXMLFormat_v1_0', 'NSRecursiveLock()', 'VerifiedSettingsStore(']:
            self.assertIn(marker, native)
        self.assertTrue((ROOT / 'shared-domain/src/iosTest/kotlin/com/fairuniversal/offlineotp/domain/ApplePropertyListSettingsTest.kt').exists())
