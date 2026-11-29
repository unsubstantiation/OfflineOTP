"""Retirement/integration ratchet; source checks are not Apple build or security evidence."""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[2]
DOMAIN = ROOT / 'shared-domain/src'


class SharedBiometricServiceTest(unittest.TestCase):
    def test_native_service_preserves_item_isolation_and_authenticated_context(self):
        text = (DOMAIN / 'iosMain/kotlin/com/fairuniversal/offlineotp/domain/IosBiometricKeyStore.kt').read_text()
        for marker in ['kSecAttrAccessibleWhenUnlockedThisDeviceOnly', 'kSecAccessControlBiometryCurrentSet',
                       'kSecAttrSynchronizable, kCFBooleanFalse', 'kSecClassGenericPassword',
                       'kSecAttrService, service', 'kSecAttrAccount, identity',
                       'kSecUseAuthenticationContext, retainedContext', 'CFBridgingRetain(context)',
                       'CFGetTypeID(value) != CFDataGetTypeID()', 'context.invalidate()',
                       'dispatch_async(dispatch_get_main_queue())', 'key?.fill(0)']:
            self.assertIn(marker, text)
        self.assertEqual(1, text.count('SecItemDelete('))
        self.assertNotIn('LAPolicyDeviceOwnerAuthentication,', text)
        remove = text.split('private fun removeChecked', 1)[1].split('fun load(', 1)[0]
        self.assertLess(remove.index('validAccount(account)'), remove.index('SecItemDelete('))

    def test_swift_only_transfers_and_destroys_and_tests_target_production(self):
        swift = (ROOT / 'ios/App/Sources/BiometricUnlock.swift').read_text()
        for marker in ['IosBiometricKeyStore()', 'engine.save(', 'engine.load(', 'engine.remove(', 'result.destroy()', 'value: 0']:
            self.assertIn(marker, swift)
        for retired in ['import Security', 'import LocalAuthentication', 'SecItem', 'LAContext(', 'SecAccessControlCreate']:
            self.assertNotIn(retired, swift)
        self.assertTrue((DOMAIN / 'commonTest/kotlin/com/fairuniversal/offlineotp/domain/BiometricKeyPolicyTest.kt').exists())
        self.assertTrue((DOMAIN / 'iosTest/kotlin/com/fairuniversal/offlineotp/domain/AppleBiometricKeyStoreTest.kt').exists())
        app = (ROOT / 'ios/App/Tests/BiometricUnlockTests.swift').read_text()
        self.assertIn('BiometricNativeBridgeTests', app)
        self.assertIn('testInvalidLoadDeliversFailureOnMainQueue', app)
        self.assertIn('testLateAndDuplicateBiometricCallbacksCannotUnlockAnotherAttemptOrSession', app)
