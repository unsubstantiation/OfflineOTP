"""A re-key invalidates every wrapper that holds the previous vault key.

Android has always deleted its hardware-unlock and biometric wrappers inside the preferences
transaction that publishes new credentials ("Existing hardware/biometric wrappers contain the
previous vault key; require re-enrollment"). The desktop published new credentials and left
`hardware-unlock.b64` beside the vault, so after a password change the window still offered
"Unlock with security key" for a record that could never open the vault again.

The rule now lives where the key actually changes: `PasswordVault` calls the settings port's
`vaultKeyReplaced()` after new credentials are published, and each platform carries it out in its
own vocabulary — Android in the preferences transaction, the desktop by deleting the sibling record.
"""

import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
CORE = ROOT / "jvm-adapters/src/main/kotlin/com/fairuniversal/offlineotp/Utilities"
DESKTOP = ROOT / "desktop/src/main/kotlin/com/fairuniversal/offlineotp/desktop"
APP = ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp"


def read(path: Path) -> str:
    return path.read_text()


class RekeyInvalidatesWrappersTest(unittest.TestCase):
    def test_the_port_carries_the_rule_with_a_no_op_default(self):
        ports = read(CORE / "VaultStoragePorts.kt")
        self.assertIn("fun vaultKeyReplaced() {}", ports)
        self.assertIn("FIDO2 hardware-unlock envelope", ports)

    def test_the_shared_owner_calls_it_after_the_replacement_vault_is_promoted(self):
        vault = read(CORE / "PasswordVault.kt")
        self.assertIn("override fun publish() = settings.vaultKeyReplaced()", vault)
        self.assertIn("operations.rekey(currentPassword, newPassword, vaultStore, backupStore, publication)", vault)
        executor = read(ROOT / "shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/VaultPersistenceExecutor.kt")
        self.assertIn("if (promoted.saved && publication != null) publishSettings(publication)", executor)
        # Android commits the same invalidation with the vault's own transaction record.
        settings = read(ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Utilities/Settings.kt")
        commit = settings.split("fun commitVaultSettings(", 1)[1].split("return editor.commit()", 1)[0]
        self.assertIn("HardwareUnlockStore.clearOnVaultChange(editor)", commit)
        self.assertIn("BiometricKeyStore.clearOnVaultChange(editor)", commit)

    def test_the_desktop_adapter_deletes_the_sibling_record(self):
        settings = read(DESKTOP / "storage/DesktopSettings.kt")
        self.assertIn("override fun vaultKeyReplaced()", settings)
        self.assertIn("DesktopStorage.HARDWARE_UNLOCK_FILE", settings)
        # The file name stays stated once, in the store that reads and writes it.
        storage = read(DESKTOP / "storage/DesktopStorage.kt")
        self.assertIn("val HARDWARE_UNLOCK_FILE = DesktopHardwareUnlockStore.RECORD_FILE", storage)
        store = read(DESKTOP / "storage/DesktopHardwareUnlockStore.kt")
        self.assertEqual(1, store.count('RECORD_FILE = "'))

    def test_no_desktop_owner_repeats_the_invalidation(self):
        # VaultController and the rekey owner must not grow a second copy of the rule.
        for name in ("control/VaultController.kt", "control/DesktopPasswordChange.kt",
                     "control/DesktopPasswordChangeFlow.kt"):
            text = read(DESKTOP / name)
            self.assertNotIn("HARDWARE_UNLOCK_FILE", text, f"{name} duplicates the invalidation")
            self.assertNotIn("removeEnvelope", text, f"{name} duplicates the invalidation")

    def test_android_keeps_its_transactional_invalidation(self):
        application = read(APP / "Utilities/Settings.kt")
        transaction = application.split("open fun commitVaultSettings(", 1)[1]
        self.assertIn("HardwareUnlockStore.clearOnVaultChange(editor)", transaction)
        self.assertIn("BiometricKeyStore.clearOnVaultChange(editor)", transaction)
        self.assertIn("require re-enrollment", transaction)

    def test_the_desktop_record_is_still_refused_when_the_delete_fails(self):
        # Best effort deletion is only acceptable because a stale record cannot open the vault.
        store = read(DESKTOP / "storage/DesktopHardwareUnlockStore.kt")
        self.assertIn("if (HardwareUnlockEnvelope.request(bytes) == null) null else bytes", store)
        settings = read(DESKTOP / "storage/DesktopSettings.kt")
        self.assertIn("catch (_: java.io.IOException) {}", settings)


if __name__ == "__main__":
    unittest.main()
