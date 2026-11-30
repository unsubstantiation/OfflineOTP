"""Routing guards for common resume sequencing; not native ABI/build verification."""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[2]


class SharedAutomaticBackupResumeTest(unittest.TestCase):
    def test_common_controller_is_the_only_resume_sequence_owner(self):
        host = (ROOT / 'ios/App/Sources/ComposeVaultHost.swift').read_text()
        restore = host.split('    @objc private func restoreAutomaticBackups()', 1)[1].split('    func backupResumeContext()', 1)[0]
        self.assertIn('automaticResume.restore(port: self)', restore)
        self.assertNotIn('loadAutomaticBackupConfiguration', restore)
        self.assertNotIn('configureAutomaticBackups', restore)
        capability = host.split('    private final class AutomaticBackupResumeCapability', 1)[1].split('    func loadBackupResumeConfiguration', 1)[0]
        self.assertLess(capability.index('action = nil'), capability.index('execute?(generation)'))
        self.assertIn('func discard() { action = nil }', capability)
        load = host.split('    func loadBackupResumeConfiguration', 1)[1].split('    func reportBackupResumeFailure()', 1)[0]
        self.assertIn('generation == Int64(store.generation)', load)
        self.assertIn('self.acceptsNativeResult(request)', load)
        self.assertIn('authority == Int64(self.store.generation)', load)
        self.assertIn('remember: false', load)
        revocation = host.split('    private func revokeNativeCapabilities()', 1)[1].split('    // MARK:', 1)[0]
        self.assertIn('automaticResume.cancel()', revocation)
        submit = host.split('    private func submitAutomaticBackup(action:', 1)[1].split('    @objc private func restoreAutomaticBackups()', 1)[0]
        self.assertIn('automaticResume.cancel()', submit)
