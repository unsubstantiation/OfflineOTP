"""First-run restore ordering is common; native bytes/keys/commits remain capabilities."""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[2]
CONTRACT = ROOT / 'ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable'


class SharedFirstRunExecutorTest(unittest.TestCase):
    def test_common_executor_owns_order_admission_and_payload_release(self):
        owner = (CONTRACT / 'FirstRunRestoreExecution.kt').read_text()
        steps = ('port.decode()', 'workflow.decoded(', 'workflow.confirm(', 'workflow.beginInstall(', 'port.install()', 'workflow.installed(')
        positions = [owner.index(step) for step in steps]
        self.assertEqual(sorted(positions), positions)
        self.assertIn('executing || consumed', owner)
        self.assertIn('port.generation() == generation', owner)
        self.assertIn('port.destinationEmpty()', owner)
        self.assertIn('port.releaseDecoded()', owner)
        for native in ('import android.', 'import java.', 'ByteArray', 'SecretKey', 'EncryptedBackup'):
            self.assertNotIn(native, owner)

    def test_every_first_run_installer_delegates_to_the_common_executor(self):
        android = (ROOT / 'app/src/main/kotlin/com/fairuniversal/offlineotp/Tasks/FinishIntroTask.kt').read_text()
        desktop = (ROOT / 'desktop-compose/src/main/kotlin/com/fairuniversal/offlineotp/desktop/compose/ComposeMain.kt').read_text()
        apple = (ROOT / 'ios/App/Sources/VaultStore.swift').read_text()
        self.assertIn('FirstRunRestoreExecution().execute(', android)
        self.assertIn('FirstRunRestoreExecution().execute(', desktop)
        self.assertIn('FirstRunRestoreExecution().execute(port: port)', apple)
        self.assertIn('SharedFirstRunRestorePort(generation:', apple)
        self.assertIn('override fun releaseDecoded()', android)
        self.assertIn('override fun releaseDecoded()', desktop)
        self.assertIn('release: { restored = [] }', apple)
        self.assertNotIn('restore.beginInstall(', android)
        first = apple.split('public func restoreNewVault(', 1)[1].split('private func create(', 1)[0]
        self.assertNotIn('workflow.beginInstall(', first)
        self.assertIn('guard Int64(self.generation) == expected', first)
        self.assertIn('if hasVault { message = PortableNewVaultRestoreInput.shared.recoveryMessage() }', first)
        self.assertIn('!VaultSession.isCurrent(taskGeneration()) || !DatabaseHelper.canInitialize(settingsContext)', android)
        self.assertIn('check(restoreActive.get() && !controller.isInitialized())', desktop)

    def test_native_creation_uses_the_same_shared_setup_gate(self):
        apple = (ROOT / 'ios/App/Sources/VaultStore.swift').read_text()
        create = apple.split('private func create(password:', 1)[1].split('public func lock()', 1)[0]
        self.assertIn('SetupCredentialPolicy.shared.validationError(', create)
        self.assertNotIn('password.count', create)
        restore = (CONTRACT / 'PortableNewVaultRestoreController.kt').read_text()
        self.assertIn('SetupCredentialPolicy.validationError(newPassword, confirmation, strings)', restore)


if __name__ == '__main__':
    unittest.main()
